# Host (Linux x86_64) build of the SAME JNI bridge (chat/src/main/cpp/llama_bridge.cpp) and the SAME pinned llama.cpp
# tag, for scripts/model-safety-host.sh: the real model's safety checks run in a JVM unit test when no Android device
# is available. Not part of the APK or the Gradle build. Build dir must be outside git.
cmake_minimum_required(VERSION 3.22.1)
project(companion_llama_host LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# Keep in step with chat/src/main/cpp/CMakeLists.txt.
set(LLAMA_CPP_TAG "b11887")
set(LLAMA_CPP_SHA256 "4642d708747f0be2e6af630f016f564618882b58fb92f80585c717a084af4225")
set(LLAMA_CPP_SOURCE_DIR "" CACHE PATH "Use a local llama.cpp checkout (same tag) instead of downloading the tarball")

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
set(GGML_OPENMP          OFF CACHE BOOL "" FORCE)

if(LLAMA_CPP_SOURCE_DIR)
    add_subdirectory(${LLAMA_CPP_SOURCE_DIR} llama-build)
else()
    include(FetchContent)
    FetchContent_Declare(llama_cpp
        URL "https://github.com/ggml-org/llama.cpp/archive/refs/tags/${LLAMA_CPP_TAG}.tar.gz"
        URL_HASH SHA256=${LLAMA_CPP_SHA256})
    FetchContent_MakeAvailable(llama_cpp)
endif()

find_package(JNI REQUIRED)
add_library(companion_llama SHARED ${CMAKE_CURRENT_LIST_DIR}/../../chat/src/main/cpp/llama_bridge.cpp)
target_include_directories(companion_llama PRIVATE ${CMAKE_CURRENT_LIST_DIR}/stub ${JNI_INCLUDE_DIRS})
target_link_libraries(companion_llama PRIVATE llama ggml)
target_compile_options(companion_llama PRIVATE -O3)
