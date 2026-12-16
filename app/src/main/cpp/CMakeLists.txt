cmake_minimum_required(VERSION 3.22.1)
project(bitchord_analysis LANGUAGES C CXX)

get_filename_component(BITCHORD_NATIVE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../../../../native" ABSOLUTE)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

add_library(bitchord_analysis SHARED
    ${BITCHORD_NATIVE_DIR}/analyzer/audio_analysis.cpp
    ${BITCHORD_NATIVE_DIR}/analyzer/tempo_analysis.cpp
    ${BITCHORD_NATIVE_DIR}/analyzer/resampler.cpp
    ${BITCHORD_NATIVE_DIR}/analyzer/mel_spectrogram.cpp
    ${BITCHORD_NATIVE_DIR}/analyzer/vocal_spectrogram.cpp
    jni/analysis_jni.cpp
    jni/mel_jni.cpp
    jni/vocal_jni.cpp
)

target_include_directories(bitchord_analysis PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${BITCHORD_NATIVE_DIR}
)
target_compile_options(bitchord_analysis PRIVATE -O3 -fvisibility=hidden)
target_link_options(bitchord_analysis PRIVATE "-Wl,-z,max-page-size=16384")
find_library(log-lib log)
target_link_libraries(bitchord_analysis ${log-lib})

# Optional partitioned FIR convolution for the user-selected impulse response.
# Kept in a small separate library so it loads only when the setting is used.
add_library(bitchord_convolution SHARED jni/convolution_jni.cpp)
target_compile_options(bitchord_convolution PRIVATE -O3 -fvisibility=hidden -Wall -Wextra)
target_link_libraries(bitchord_convolution PRIVATE ${log-lib})
target_link_options(bitchord_convolution PRIVATE "-Wl,-z,max-page-size=16384")

# The three BitChord bit-perfect transports are reused here: Android 14's
# USB mixer, Oboe/AAudio exclusive output for built-in DACs, and the direct
# USB Audio Class driver. Keep both native dependencies pinned to upstream's
# verified releases so a normal build remains reproducible.
include(FetchContent)

# PLaMo 3 Translate's GGUF chat template requires llama.cpp b11960 or newer.
# Keep the model runtime out of the APK weights; only the optional CPU inference
# engine is compiled here. The exact upstream archive is checksum-pinned so a
# tag or transport change cannot silently change native code.
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)
set(GGML_OPENCL OFF CACHE BOOL "" FORCE)
set(LLAMA_OPENSSL OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_APP OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_UI OFF CACHE BOOL "" FORCE)
# Allow CI/developers to point at a previously verified source archive without
# baking a workstation path into the project. Normal builds use the pinned URL.
if(DEFINED ENV{MUSICBEAT_LLAMA_CPP_SOURCE_DIR} AND
   EXISTS "$ENV{MUSICBEAT_LLAMA_CPP_SOURCE_DIR}/CMakeLists.txt")
    set(FETCHCONTENT_SOURCE_DIR_LLAMA_CPP
        "$ENV{MUSICBEAT_LLAMA_CPP_SOURCE_DIR}" CACHE PATH "" FORCE)
endif()
FetchContent_Declare(llama_cpp
    URL https://github.com/ggml-org/llama.cpp/archive/refs/tags/b11960.tar.gz
    URL_HASH SHA256=2b37ffa871595f90b94164f6c510ad9a34bd7f94da21557cc9878587e163af37)
FetchContent_MakeAvailable(llama_cpp)

add_library(bitchord_plamo SHARED jni/plamo_jni.cpp)
target_compile_options(bitchord_plamo PRIVATE -O2 -fvisibility=hidden)
target_link_libraries(bitchord_plamo PRIVATE llama ${log-lib})
target_link_options(bitchord_plamo PRIVATE "-Wl,-z,max-page-size=16384")

set(OBOE_DISABLE_CONVERSION ON CACHE BOOL "" FORCE)
FetchContent_Declare(oboe
    URL https://github.com/google/oboe/archive/refs/tags/1.11.0.tar.gz
    URL_HASH SHA256=0ccf2110640a2b4489f1c93a404f2978656b434d8c5dc9cb6258f9cc95c79b15)
FetchContent_MakeAvailable(oboe)

add_library(bitchord_exclusive SHARED bitperfect/exclusive_output.cpp)
target_compile_options(bitchord_exclusive PRIVATE -O2 -Wall -Wextra -fvisibility=hidden)
target_link_libraries(bitchord_exclusive PRIVATE oboe ${log-lib})
target_link_options(bitchord_exclusive PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,--gc-sections"
    "-Wl,--version-script,${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")
set_property(TARGET bitchord_exclusive APPEND PROPERTY LINK_DEPENDS
    "${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")

FetchContent_Declare(libusb
    URL https://github.com/libusb/libusb/releases/download/v1.0.27/libusb-1.0.27.tar.bz2
    URL_HASH SHA256=ffaa41d741a8a3bee244ac8e54a72ea05bf2879663c098c82fc5757853441575)
FetchContent_MakeAvailable(libusb)
add_library(bitchord_libusb STATIC
    ${libusb_SOURCE_DIR}/libusb/core.c
    ${libusb_SOURCE_DIR}/libusb/descriptor.c
    ${libusb_SOURCE_DIR}/libusb/hotplug.c
    ${libusb_SOURCE_DIR}/libusb/io.c
    ${libusb_SOURCE_DIR}/libusb/sync.c
    ${libusb_SOURCE_DIR}/libusb/strerror.c
    ${libusb_SOURCE_DIR}/libusb/os/linux_usbfs.c
    ${libusb_SOURCE_DIR}/libusb/os/events_posix.c
    ${libusb_SOURCE_DIR}/libusb/os/threads_posix.c
    ${libusb_SOURCE_DIR}/libusb/os/linux_netlink.c)
target_include_directories(bitchord_libusb
    PRIVATE ${libusb_SOURCE_DIR}/android ${libusb_SOURCE_DIR}/libusb/os
    PUBLIC ${libusb_SOURCE_DIR}/libusb)
target_compile_options(bitchord_libusb PRIVATE -O2 -fvisibility=hidden -pthread -w)
set_target_properties(bitchord_libusb PROPERTIES POSITION_INDEPENDENT_CODE ON)

add_library(bitchord_usb SHARED bitperfect/usb_transport.cpp)
target_compile_options(bitchord_usb PRIVATE -O2 -Wall -Wextra -fvisibility=hidden)
target_link_libraries(bitchord_usb PRIVATE bitchord_libusb ${log-lib})
target_link_options(bitchord_usb PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,--gc-sections"
    "-Wl,--version-script,${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")
set_property(TARGET bitchord_usb APPEND PROPERTY LINK_DEPENDS
    "${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")

# DSEE HX's HEQ/DSX C kernel is isolated from the existing audio targets. It is
# called only by its opt-in Media3 processor; the vendor path contains the
# pinned, Android-portable source snapshot and local interoperability wrapper.
set(DSEE_VENDOR_DIR "${CMAKE_CURRENT_SOURCE_DIR}/dsee/vendor")
if(ANDROID_ABI STREQUAL "arm64-v8a" OR ANDROID_ABI STREQUAL "x86_64")
    file(GLOB_RECURSE DSEE_C_SOURCES CONFIGURE_DEPENDS
        "${DSEE_VENDOR_DIR}/kern/*.c"
        "${DSEE_VENDOR_DIR}/config/*.c")
    add_library(bitchord_dsee SHARED jni/dsee_jni.cpp ${DSEE_C_SOURCES})
    target_include_directories(bitchord_dsee PRIVATE
        "${DSEE_VENDOR_DIR}/kern/include"
        "${DSEE_VENDOR_DIR}/kern/common"
        "${DSEE_VENDOR_DIR}/kern/common/ext80"
        "${DSEE_VENDOR_DIR}/kern/open/codebook"
        "${DSEE_VENDOR_DIR}/kern/dsx"
        "${DSEE_VENDOR_DIR}/kern/dsx/band"
        "${DSEE_VENDOR_DIR}/kern/dsx/upsample"
        "${DSEE_VENDOR_DIR}/config/include"
        "${DSEE_VENDOR_DIR}/config/probe")
    set_source_files_properties(${DSEE_C_SOURCES} PROPERTIES COMPILE_OPTIONS "-w;-ffp-contract=off")
    target_compile_options(bitchord_dsee PRIVATE -O3 -fvisibility=hidden -ffp-contract=off)
    target_compile_definitions(bitchord_dsee PRIVATE DSEE_BUILDING=1)
    target_link_options(bitchord_dsee PRIVATE "-Wl,-z,max-page-size=16384" "-Wl,--gc-sections")
    find_library(m-lib m)
    target_link_libraries(bitchord_dsee PRIVATE ${m-lib})
else()
    # The reverse-engineered Ext80 emulation relies on compiler __int128,
    # unsupported by 32-bit Android targets. Omit only the optional DSEE
    # library there; Java's lazy load keeps all ordinary playback unaffected.
    message(STATUS "DSEE HX native kernel omitted for ${ANDROID_ABI} (no __int128 support)")
endif()
