# :chat native bridge — llama.cpp (MIT) compiled from source, linked statically into
# libcompanion_llama.so. Fully on-device: nothing here performs network I/O at runtime.
cmake_minimum_required(VERSION 3.22.1)
project(companion_llama LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# ---- llama.cpp source ------------------------------------------------------
# Pinned release tag. Bump deliberately: the C API changes between tags.
set(LLAMA_CPP_TAG "b11887")
set(LLAMA_CPP_SHA256 "4642d708747f0be2e6af630f016f564618882b58fb92f80585c717a084af4225")
# Offline / submodule builds: -DLLAMA_CPP_SOURCE_DIR=/path/to/llama.cpp (same tag).
set(LLAMA_CPP_SOURCE_DIR "" CACHE PATH "Use a local llama.cpp checkout instead of downloading the pinned tarball")

# Only the core library: no tools, server, tests, common, curl/openssl.
set(LLAMA_BUILD_COMMON   OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS    OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS    OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER   OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_APP      OFF CACHE BOOL "" FORCE)
set(LLAMA_OPENSSL        OFF CACHE BOOL "" FORCE)
set(LLAMA_ALL_WARNINGS   OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS    OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE          OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE       OFF CACHE BOOL "" FORCE)
set(GGML_CPU_KLEIDIAI    OFF CACHE BOOL "" FORCE) # perf follow-up: ON fetches KleidiAI kernels

if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(GGML_OPENMP ON CACHE BOOL "" FORCE)
    # dotprod roughly doubles Q4 matmul speed. Every 64-bit Cortex-A55/A75-or-newer phone
    # (~2018+) has it. For a single APK that also covers older ARMv8.0 cores, switch to
    # GGML_BACKEND_DL + GGML_CPU_ALL_VARIANTS (runtime dispatch, much longer build).
    set(GGML_CPU_ARM_ARCH "armv8.2-a+dotprod" CACHE STRING "" FORCE)
else()
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
endif()

if(LLAMA_CPP_SOURCE_DIR)
    add_subdirectory(${LLAMA_CPP_SOURCE_DIR} llama-build)
else()
    include(FetchContent)
    FetchContent_Declare(llama_cpp
        URL "https://github.com/ggml-org/llama.cpp/archive/refs/tags/${LLAMA_CPP_TAG}.tar.gz"
        URL_HASH SHA256=${LLAMA_CPP_SHA256})
    FetchContent_MakeAvailable(llama_cpp)
endif()

# ---- JNI bridge ------------------------------------------------------------
add_library(companion_llama SHARED llama_bridge.cpp)
# No liblog: the bridge writes no logs (R14).
target_link_libraries(companion_llama PRIVATE llama ggml android)
target_compile_options(companion_llama PRIVATE -O3 -fvisibility=hidden)
# 16 KB page-size compatibility (required for new Play submissions targeting Android 15+).
target_link_options(companion_llama PRIVATE "-Wl,-z,max-page-size=16384")
