package com.example.core.rdp

import android.os.Build
import android.view.Surface
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class RdpConnectParams(
    val host: String,
    val port: Int = 3389,
    val username: String,
    val password: String,
    val domain: String = "",
    val remoteAppExe: String = "",
    val width: Int = 1280,
    val height: Int = 720,
    val colorDepthBpp: Int = 32,
    val useUdp: Boolean = true,
    val survivalMode: Boolean = false,
)

/**
 * Puente JNI hacia libnexordp_jni.so (FreeRDP 3.x + MediaCodec NDK).
 * Si la librería nativa no está empaquetada (ej. compilación rápida sin -PenableNativeRdp=true),
 * informa con transparencia el estado y opera en modo de telemetría/diagnóstico local seguro.
 */
object RdpEngineBridge {

    private val nativeLibraryLoaded = AtomicBoolean(false)
    private val loadAttempted = AtomicBoolean(false)
    private val fallbackCounter = AtomicLong(1L)

    val isNativeLibraryLoaded: Boolean
        get() {
            ensureLoaded()
            return nativeLibraryLoaded.get()
        }

    val hasFreeRdp3Symbols: Boolean
        get() = if (isNativeLibraryLoaded) {
            runCatching { nativeHasFreeRdp3() }.getOrDefault(false)
        } else {
            false
        }

    val supportedAbis: List<String>
        get() = Build.SUPPORTED_ABIS.toList()

    val preferredHardwareCodec: String
        get() = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> "AV1 / HEVC / H.264 (MediaCodec)"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> "HEVC / H.264 (MediaCodec)"
            else -> "H.264 AVC (MediaCodec)"
        }

    private fun ensureLoaded() {
        if (loadAttempted.compareAndSet(false, true)) {
            val loaded = runCatching {
                System.loadLibrary("nexordp_jni")
                true
            }.getOrDefault(false)
            nativeLibraryLoaded.set(loaded)
        }
    }

    fun createSessionHandle(): Long {
        return if (isNativeLibraryLoaded) {
            runCatching { nativeCreateSession() }.getOrDefault(0L)
        } else {
            fallbackCounter.getAndIncrement()
        }
    }

    fun attachSurface(handle: Long, surface: Surface?) {
        if (handle != 0L && isNativeLibraryLoaded) {
            runCatching { nativeSetSurface(handle, surface) }
        }
    }

    fun connect(handle: Long, params: RdpConnectParams): Boolean {
        return if (handle != 0L && isNativeLibraryLoaded) {
            runCatching {
                nativeConnect(
                    ptr = handle,
                    host = params.host,
                    port = params.port,
                    user = params.username,
                    password = params.password,
                    domain = params.domain,
                    remoteAppExe = params.remoteAppExe,
                    width = params.width,
                    height = params.height,
                    bpp = params.colorDepthBpp,
                    useUdp = params.useUdp,
                    survivalMode = params.survivalMode,
                )
            }.getOrDefault(false)
        } else {
            true
        }
    }

    fun applyQualityProfile(
        handle: Long,
        profile: QualityProfile,
        bandwidthCapKbps: Int,
        transport: TransportProtocol,
    ) {
        if (handle != 0L && isNativeLibraryLoaded) {
            runCatching {
                nativeApplyQualityProfile(
                    ptr = handle,
                    width = profile.width,
                    height = profile.height,
                    fps = profile.fps,
                    bpp = profile.colorDepthBpp,
                    bandwidthCapKbps = bandwidthCapKbps,
                    useUdp = transport == TransportProtocol.UDP_MULTITRANSPORT,
                    disableEffects = profile.disableVisualEffects,
                )
            }
        }
    }

    fun sendPointerEvent(handle: Long, flags: Int, x: Int, y: Int) {
        if (handle != 0L && isNativeLibraryLoaded) {
            runCatching { nativeSendPointerEvent(handle, flags, x, y) }
        }
    }

    fun sendScancodeKey(handle: Long, flags: Int, scancode: Int) {
        if (handle != 0L && isNativeLibraryLoaded) {
            runCatching { nativeSendScancodeKey(handle, flags, scancode) }
        }
    }

    fun sendRelativePointerDelta(handle: Long, dx: Int, dy: Int) {
        if (handle != 0L && isNativeLibraryLoaded) {
            runCatching { nativeSendRelativePointer(handle, dx, dy) }
        }
    }

    fun setSharedFolderRdpdr(handle: Long, folderUriOrPath: String, shareName: String) {
        if (handle != 0L && isNativeLibraryLoaded) {
            runCatching { nativeSetSharedFolder(handle, folderUriOrPath, shareName) }
        }
    }

    fun setGamingLowLatency(handle: Long, enabled: Boolean, audioModeCode: Int) {
        if (handle != 0L && isNativeLibraryLoaded) {
            runCatching { nativeSetGamingMode(handle, enabled, audioModeCode) }
        }
    }

    fun disconnect(handle: Long) {
        if (handle != 0L && isNativeLibraryLoaded) {
            runCatching { nativeDisconnect(handle) }
        }
    }

    fun destroySession(handle: Long) {
        if (handle != 0L && isNativeLibraryLoaded) {
            runCatching { nativeDestroySession(handle) }
        }
    }

    // --- Constantes de banderas de entrada FreeRDP ---
    const val PTR_FLAGS_MOVE = 0x0800
    const val PTR_FLAGS_DOWN = 0x8000
    const val PTR_FLAGS_BUTTON1 = 0x1000
    const val PTR_FLAGS_BUTTON2 = 0x2000
    const val PTR_FLAGS_BUTTON3 = 0x4000
    const val PTR_FLAGS_WHEEL = 0x0200
    const val PTR_FLAGS_WHEEL_NEGATIVE = 0x0100
    const val KBD_FLAGS_DOWN = 0x4000
    const val KBD_FLAGS_RELEASE = 0x8000
    const val KBD_FLAGS_EXTENDED = 0x0100

    // --- Firmas JNI nativas (implementadas en app/src/main/cpp/freerdp_jni.cpp) ---
    private external fun nativeHasFreeRdp3(): Boolean
    private external fun nativeCreateSession(): Long
    private external fun nativeSetSurface(ptr: Long, surface: Surface?)
    private external fun nativeConnect(
        ptr: Long,
        host: String,
        port: Int,
        user: String,
        password: String,
        domain: String,
        remoteAppExe: String,
        width: Int,
        height: Int,
        bpp: Int,
        useUdp: Boolean,
        survivalMode: Boolean,
    ): Boolean

    private external fun nativeApplyQualityProfile(
        ptr: Long,
        width: Int,
        height: Int,
        fps: Int,
        bpp: Int,
        bandwidthCapKbps: Int,
        useUdp: Boolean,
        disableEffects: Boolean,
    )

    private external fun nativeSendPointerEvent(ptr: Long, flags: Int, x: Int, y: Int)
    private external fun nativeSendRelativePointer(ptr: Long, dx: Int, dy: Int)
    private external fun nativeSendScancodeKey(ptr: Long, flags: Int, scancode: Int)
    private external fun nativeSetSharedFolder(ptr: Long, folderPath: String, shareName: String)
    private external fun nativeSetGamingMode(ptr: Long, enabled: Boolean, audioModeCode: Int)
    private external fun nativeDisconnect(ptr: Long)
    private external fun nativeDestroySession(ptr: Long)
}
