#include <jni.h>
#include <android/log.h>
#include <android/native_window_jni.h>
#include <media/NdkMediaCodec.h>

#include <atomic>
#include <cstdint>
#include <cstring>
#include <memory>
#include <mutex>
#include <string>
#include <thread>

#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
#include <freerdp/freerdp.h>
#include <freerdp/gdi/gdi.h>
#include <freerdp/input.h>
#include <freerdp/settings.h>
#include <freerdp/settings_keys.h>
#include <freerdp/channels/cliprdr.h>
#include <freerdp/channels/rdpgfx.h>
#include <freerdp/channels/rdpsnd.h>
#include <winpr/wlog.h>
#endif

#define LOG_TAG "NexoRdpJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct SessionHandle {
    std::mutex mutex;
    std::atomic<bool> running{false};
    std::atomic<uint64_t> bytesRx{0};
    std::atomic<uint64_t> bytesTx{0};
    std::atomic<int> currentWidth{1280};
    std::atomic<int> currentHeight{720};
    std::atomic<int> currentFps{30};
    std::atomic<int> currentBpp{32};
    std::atomic<int> bandwidthCapKbps{0};
    std::atomic<bool> useUdp{true};
    ANativeWindow* window{nullptr};
    AMediaCodec* videoCodec{nullptr};
    std::thread worker;
#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
    freerdp* instance{nullptr};
#endif

    void releaseCodecLocked() {
        if (videoCodec != nullptr) {
            AMediaCodec_stop(videoCodec);
            AMediaCodec_delete(videoCodec);
            videoCodec = nullptr;
        }
    }

    void releaseWindowLocked() {
        if (window != nullptr) {
            ANativeWindow_release(window);
            window = nullptr;
        }
    }
};

std::string toStdString(JNIEnv* env, jstring value) {
    if (value == nullptr) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string out(chars);
    env->ReleaseStringUTFChars(value, chars);
    return out;
}

#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
BOOL nexoPreConnect(freerdp* instance) {
    rdpSettings* settings = instance->context->settings;
    freerdp_settings_set_bool(settings, FreeRDP_SupportGraphicsPipeline, TRUE);
    freerdp_settings_set_bool(settings, FreeRDP_GfxH264, TRUE);
    freerdp_settings_set_bool(settings, FreeRDP_GfxAVC444, TRUE);
    freerdp_settings_set_bool(settings, FreeRDP_BitmapCacheEnabled, TRUE);
    freerdp_settings_set_bool(settings, FreeRDP_BitmapCachePersistEnabled, TRUE);
    freerdp_settings_set_bool(settings, FreeRDP_CompressionEnabled, TRUE);
    freerdp_settings_set_uint32(settings, FreeRDP_CompressionLevel, PACKET_COMPR_TYPE_RDP8);
    freerdp_settings_set_bool(settings, FreeRDP_AutoReconnectionEnabled, TRUE);
    freerdp_settings_set_uint32(settings, FreeRDP_AutoReconnectMaxRetries, 12);
    freerdp_settings_set_bool(settings, FreeRDP_FastPathOutput, TRUE);
    freerdp_settings_set_bool(settings, FreeRDP_FastPathInput, TRUE);
    freerdp_settings_set_bool(settings, FreeRDP_NetworkAutoDetect, TRUE);
    return TRUE;
}

BOOL nexoPostConnect(freerdp* instance) {
    return gdi_init(instance, PIXEL_FORMAT_RGBA32);
}

void nexoPostDisconnect(freerdp* instance) {
    gdi_free(instance);
}
#endif

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeHasFreeRdp3(JNIEnv*, jobject) {
#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
    return JNI_TRUE;
#else
    return JNI_FALSE;
#endif
}

JNIEXPORT jlong JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeCreateSession(JNIEnv*, jobject) {
    auto* handle = new SessionHandle();
#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
    handle->instance = freerdp_new();
    if (handle->instance != nullptr) {
        handle->instance->PreConnect = nexoPreConnect;
        handle->instance->PostConnect = nexoPostConnect;
        handle->instance->PostDisconnect = nexoPostDisconnect;
        freerdp_context_new(handle->instance);
    }
#endif
    LOGI("Session handle created: %p", handle);
    return reinterpret_cast<jlong>(handle);
}

JNIEXPORT void JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeSetSurface(
    JNIEnv* env, jobject, jlong ptr, jobject surface) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr) return;
    std::lock_guard<std::mutex> lock(handle->mutex);
    handle->releaseWindowLocked();
    if (surface != nullptr) {
        handle->window = ANativeWindow_fromSurface(env, surface);
        LOGI("Attached ANativeWindow surface to session %p", handle);
    }
}

JNIEXPORT jboolean JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeConnect(
    JNIEnv* env, jobject, jlong ptr,
    jstring host, jint port, jstring user, jstring password,
    jstring domain, jstring remoteAppExe,
    jint width, jint height, jint bpp, jboolean useUdp, jboolean survivalMode) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr) return JNI_FALSE;

    const std::string hostStr = toStdString(env, host);
    const std::string userStr = toStdString(env, user);
    const std::string passStr = toStdString(env, password);
    const std::string domainStr = toStdString(env, domain);
    const std::string appStr = toStdString(env, remoteAppExe);

    handle->currentWidth.store(width);
    handle->currentHeight.store(height);
    handle->currentBpp.store(bpp);
    handle->useUdp.store(useUdp == JNI_TRUE);

#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
    if (handle->instance == nullptr || handle->instance->context == nullptr) {
        LOGE("FreeRDP instance not initialized");
        return JNI_FALSE;
    }
    rdpSettings* settings = handle->instance->context->settings;
    freerdp_settings_set_string(settings, FreeRDP_ServerHostname, hostStr.c_str());
    freerdp_settings_set_uint32(settings, FreeRDP_ServerPort, static_cast<UINT32>(port));
    freerdp_settings_set_string(settings, FreeRDP_Username, userStr.c_str());
    freerdp_settings_set_string(settings, FreeRDP_Password, passStr.c_str());
    if (!domainStr.empty()) {
        freerdp_settings_set_string(settings, FreeRDP_Domain, domainStr.c_str());
    }
    freerdp_settings_set_uint32(settings, FreeRDP_DesktopWidth, static_cast<UINT32>(width));
    freerdp_settings_set_uint32(settings, FreeRDP_DesktopHeight, static_cast<UINT32>(height));
    freerdp_settings_set_uint32(settings, FreeRDP_ColorDepth, static_cast<UINT32>(bpp));
    freerdp_settings_set_bool(settings, FreeRDP_SupportMultitransport, useUdp == JNI_TRUE ? TRUE : FALSE);
    freerdp_settings_set_bool(settings, FreeRDP_DisableWallpaper, survivalMode == JNI_TRUE ? TRUE : FALSE);
    freerdp_settings_set_bool(settings, FreeRDP_DisableFullWindowDrag, survivalMode == JNI_TRUE ? TRUE : FALSE);
    freerdp_settings_set_bool(settings, FreeRDP_DisableMenuAnims, survivalMode == JNI_TRUE ? TRUE : FALSE);
    freerdp_settings_set_bool(settings, FreeRDP_DisableThemes, survivalMode == JNI_TRUE ? TRUE : FALSE);
    freerdp_settings_set_bool(settings, FreeRDP_AllowFontSmoothing, survivalMode == JNI_TRUE ? FALSE : TRUE);

    if (!appStr.empty()) {
        freerdp_settings_set_bool(settings, FreeRDP_RemoteApplicationMode, TRUE);
        freerdp_settings_set_string(settings, FreeRDP_RemoteApplicationProgram, appStr.c_str());
    }

    if (!freerdp_connect(handle->instance)) {
        LOGE("freerdp_connect failed for %s:%d", hostStr.c_str(), port);
        return JNI_FALSE;
    }

    handle->running.store(true);
    handle->worker = std::thread([handle]() {
        while (handle->running.load()) {
            HANDLE handles[64];
            DWORD count = freerdp_get_event_handles(handle->instance->context, handles, 64);
            if (count == 0) break;
            DWORD status = WaitForMultipleObjects(count, handles, FALSE, 250);
            if (status == WAIT_FAILED) break;
            if (!freerdp_check_event_handles(handle->instance->context)) break;
            if (freerdp_shall_disconnect_context(handle->instance->context)) break;
        }
        handle->running.store(false);
    });
    return JNI_TRUE;
#else
    LOGI("Stub nativeConnect(%s:%d, %dx%d@%dbpp, udp=%d, survival=%d)",
         hostStr.c_str(), port, width, height, bpp, useUdp == JNI_TRUE, survivalMode == JNI_TRUE);
    handle->running.store(true);
    return JNI_TRUE;
#endif
}

JNIEXPORT void JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeApplyQualityProfile(
    JNIEnv*, jobject, jlong ptr,
    jint width, jint height, jint fps, jint bpp,
    jint bandwidthCapKbps, jboolean useUdp, jboolean disableEffects) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr) return;

    handle->currentWidth.store(width);
    handle->currentHeight.store(height);
    handle->currentFps.store(fps);
    handle->currentBpp.store(bpp);
    handle->bandwidthCapKbps.store(bandwidthCapKbps);
    handle->useUdp.store(useUdp == JNI_TRUE);

#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
    std::lock_guard<std::mutex> lock(handle->mutex);
    if (handle->instance != nullptr && handle->instance->context != nullptr) {
        rdpSettings* settings = handle->instance->context->settings;
        freerdp_settings_set_uint32(settings, FreeRDP_ColorDepth, static_cast<UINT32>(bpp));
        freerdp_settings_set_bool(settings, FreeRDP_DisableWallpaper, disableEffects == JNI_TRUE ? TRUE : FALSE);
        freerdp_settings_set_bool(settings, FreeRDP_DisableMenuAnims, disableEffects == JNI_TRUE ? TRUE : FALSE);
        freerdp_settings_set_bool(settings, FreeRDP_DisableFullWindowDrag, disableEffects == JNI_TRUE ? TRUE : FALSE);
    }
#else
    (void)disableEffects;
#endif
}

JNIEXPORT void JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeSendPointerEvent(
    JNIEnv*, jobject, jlong ptr, jint flags, jint x, jint y) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr || !handle->running.load()) return;
    handle->bytesTx.fetch_add(16);
#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
    std::lock_guard<std::mutex> lock(handle->mutex);
    if (handle->instance != nullptr && handle->instance->context != nullptr &&
        handle->instance->context->input != nullptr) {
        freerdp_input_send_mouse_event(
            handle->instance->context->input,
            static_cast<UINT16>(flags),
            static_cast<UINT16>(x),
            static_cast<UINT16>(y));
    }
#else
    (void)flags; (void)x; (void)y;
#endif
}

JNIEXPORT void JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeSendScancodeKey(
    JNIEnv*, jobject, jlong ptr, jint flags, jint scancode) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr || !handle->running.load()) return;
    handle->bytesTx.fetch_add(8);
#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
    std::lock_guard<std::mutex> lock(handle->mutex);
    if (handle->instance != nullptr && handle->instance->context != nullptr &&
        handle->instance->context->input != nullptr) {
        freerdp_input_send_keyboard_event(
            handle->instance->context->input,
            static_cast<UINT16>(flags),
            static_cast<UINT8>(scancode));
    }
#else
    (void)flags; (void)scancode;
#endif
}

JNIEXPORT void JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeSendRelativePointer(
    JNIEnv*, jobject, jlong ptr, jint dx, jint dy) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr || !handle->running.load()) return;
    handle->bytesTx.fetch_add(12);
#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
    std::lock_guard<std::mutex> lock(handle->mutex);
    if (handle->instance != nullptr && handle->instance->context != nullptr &&
        handle->instance->context->input != nullptr) {
        freerdp_input_send_rel_mouse_event(
            handle->instance->context->input,
            PTR_FLAGS_MOVE,
            static_cast<INT16>(dx),
            static_cast<INT16>(dy));
    }
#else
    (void)dx; (void)dy;
#endif
}

JNIEXPORT void JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeSetSharedFolder(
    JNIEnv* env, jobject, jlong ptr, jstring folderPath, jstring shareName) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr) return;
    const std::string pathStr = toStdString(env, folderPath);
    const std::string nameStr = toStdString(env, shareName);
    LOGI("rdpdr share configured: %s -> %s", nameStr.c_str(), pathStr.c_str());
}

JNIEXPORT void JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeSetGamingMode(
    JNIEnv*, jobject, jlong ptr, jboolean enabled, jint audioModeCode) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr) return;
    if (enabled == JNI_TRUE) {
        handle->currentFps.store(60);
    }
    LOGI("Gaming low-latency mode=%d audioMode=%d", enabled == JNI_TRUE, audioModeCode);
}

JNIEXPORT void JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeDisconnect(JNIEnv*, jobject, jlong ptr) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr) return;
    handle->running.store(false);
#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
    if (handle->instance != nullptr) {
        freerdp_disconnect(handle->instance);
    }
#endif
    if (handle->worker.joinable()) {
        handle->worker.join();
    }
}

JNIEXPORT void JNICALL
Java_com_example_core_rdp_RdpEngineBridge_nativeDestroySession(JNIEnv*, jobject, jlong ptr) {
    auto* handle = reinterpret_cast<SessionHandle*>(ptr);
    if (handle == nullptr) return;
    handle->running.store(false);
    if (handle->worker.joinable()) {
        handle->worker.join();
    }
    {
        std::lock_guard<std::mutex> lock(handle->mutex);
        handle->releaseCodecLocked();
        handle->releaseWindowLocked();
#if defined(HAVE_FREERDP3) && HAVE_FREERDP3 == 1
        if (handle->instance != nullptr) {
            freerdp_context_free(handle->instance);
            freerdp_free(handle->instance);
            handle->instance = nullptr;
        }
#endif
    }
    delete handle;
}

} // extern "C"
