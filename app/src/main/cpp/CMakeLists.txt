cmake_minimum_required(VERSION 3.22.1)
project(lightkb_tinyasr C)

# libtinyasr.a تُبنى بـ CI (Rust) وتوضع هنا قبل بناء Gradle — انظر ملف الـ workflow.
# بدونها يفشل البناء بصوت عالٍ بدل ما يطلع APK ناقص.
if(NOT EXISTS "${CMAKE_CURRENT_SOURCE_DIR}/libtinyasr.a")
    message(FATAL_ERROR "libtinyasr.a missing: build TinyASR in CI first (see build-with-tinyasr.yml)")
endif()

add_library(tinyasr STATIC IMPORTED)
set_target_properties(tinyasr PROPERTIES IMPORTED_LOCATION
    "${CMAKE_CURRENT_SOURCE_DIR}/libtinyasr.a")

add_library(lightkb_asr SHARED tinyasr_jni.c)
target_include_directories(lightkb_asr PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}")
target_link_libraries(lightkb_asr tinyasr log m dl)
