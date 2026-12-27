cmake_minimum_required(VERSION 3.22.1)
project(nexordp_jni LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Ruta al prefijo precompilado de FreeRDP 3.x + WinPR + OpenSSL para el ABI actual
set(FREERDP_ROOT "" CACHE PATH "Path to prebuilt FreeRDP 3.x install prefix")
set(FREERDP_ABI_DIR "${FREERDP_ROOT}/${ANDROID_ABI}")

find_library(LOG_LIB log)
find_library(ANDROID_LIB android)
find_library(MEDIANDK_LIB mediandk)

add_library(nexordp_jni SHARED
    freerdp_jni.cpp
)

if(FREERDP_ROOT AND EXISTS "${FREERDP_ABI_DIR}/include/freerdp3/freerdp/freerdp.h")
    message(STATUS "NexoRDP: Linking FreeRDP 3.x for ABI ${ANDROID_ABI} from ${FREERDP_ABI_DIR}")
    target_compile_definitions(nexordp_jni PRIVATE HAVE_FREERDP3=1)

    target_include_directories(nexordp_jni PRIVATE
        "${FREERDP_ABI_DIR}/include"
        "${FREERDP_ABI_DIR}/include/freerdp3"
        "${FREERDP_ABI_DIR}/include/winpr3"
    )

    add_library(freerdp3 SHARED IMPORTED)
    set_target_properties(freerdp3 PROPERTIES
        IMPORTED_LOCATION "${FREERDP_ABI_DIR}/lib/libfreerdp3.so"
    )

    add_library(freerdp-client3 SHARED IMPORTED)
    set_target_properties(freerdp-client3 PROPERTIES
        IMPORTED_LOCATION "${FREERDP_ABI_DIR}/lib/libfreerdp-client3.so"
    )

    add_library(winpr3 SHARED IMPORTED)
    set_target_properties(winpr3 PROPERTIES
        IMPORTED_LOCATION "${FREERDP_ABI_DIR}/lib/libwinpr3.so"
    )

    target_link_libraries(nexordp_jni PRIVATE
        freerdp-client3
        freerdp3
        winpr3
        ${ANDROID_LIB}
        ${MEDIANDK_LIB}
        ${LOG_LIB}
    )
else()
    message(WARNING "NexoRDP: FreeRDP 3.x headers not found at ${FREERDP_ABI_DIR}. Building ABI bridge stub.")
    target_compile_definitions(nexordp_jni PRIVATE HAVE_FREERDP3=0)
    target_link_libraries(nexordp_jni PRIVATE
        ${ANDROID_LIB}
        ${MEDIANDK_LIB}
        ${LOG_LIB}
    )
endif()

# Alineamiento de páginas de 16 KB obligatorio para Android 15+ (Play Store)
target_link_options(nexordp_jni PRIVATE "-Wl,-z,max-page-size=16384")
