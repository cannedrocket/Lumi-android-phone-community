# =============================================================================
# FFmpeg JNI bridge for the Android client.
# =============================================================================
# Links the bundled prebuilt FFmpeg shared libraries and exposes JNI entry
# points used by the Kotlin FFmpeg player.
# =============================================================================

cmake_minimum_required(VERSION 3.22.1)
project("lumi_ffmpeg" LANGUAGES C)

# Bundled FFmpeg headers.
set(FFMPEG_INCLUDE_DIR ${CMAKE_SOURCE_DIR}/ffmpeg-include)

# Bundled prebuilt FFmpeg shared libraries (jniLibs/<ABI>/).
set(FFMPEG_LIB_DIR ${CMAKE_SOURCE_DIR}/../jniLibs/${ANDROID_ABI})

# --- Imported prebuilt FFmpeg shared libraries ---

add_library(avutil SHARED IMPORTED)
set_target_properties(avutil PROPERTIES
    IMPORTED_LOCATION ${FFMPEG_LIB_DIR}/libavutil.so
)

add_library(avcodec SHARED IMPORTED)
set_target_properties(avcodec PROPERTIES
    IMPORTED_LOCATION ${FFMPEG_LIB_DIR}/libavcodec.so
)

add_library(avformat SHARED IMPORTED)
set_target_properties(avformat PROPERTIES
    IMPORTED_LOCATION ${FFMPEG_LIB_DIR}/libavformat.so
)

add_library(swresample SHARED IMPORTED)
set_target_properties(swresample PROPERTIES
    IMPORTED_LOCATION ${FFMPEG_LIB_DIR}/libswresample.so
)

add_library(swscale SHARED IMPORTED)
set_target_properties(swscale PROPERTIES
    IMPORTED_LOCATION ${FFMPEG_LIB_DIR}/libswscale.so
)

add_library(avfilter SHARED IMPORTED)
set_target_properties(avfilter PROPERTIES
    IMPORTED_LOCATION ${FFMPEG_LIB_DIR}/libavfilter.so
)

# --- JNI bridge library ---

add_library(lumi_ffmpeg SHARED
    ffmpeg_jni.c
)

target_include_directories(lumi_ffmpeg PRIVATE
    ${FFMPEG_INCLUDE_DIR}
)

target_link_libraries(lumi_ffmpeg
    avformat
    avcodec
    avfilter
    swresample
    swscale
    avutil
    android
    log
    mediandk   # Android MediaCodec NDK.
)
