// Host-only stand-in for the NDK's <android/log.h> so chat/src/main/cpp/llama_bridge.cpp builds unchanged as a
// Linux JNI library for scripts/model-safety-host.sh. Never used in the APK.
#pragma once
#include <cstdarg>
#include <cstdio>

enum { ANDROID_LOG_INFO = 4, ANDROID_LOG_WARN = 5, ANDROID_LOG_ERROR = 6 };

inline int __android_log_print(int prio, const char *tag, const char *fmt, ...) {
    if (prio < ANDROID_LOG_WARN) return 0;
    va_list ap;
    va_start(ap, fmt);
    std::fprintf(stderr, "%s: ", tag);
    int n = std::vfprintf(stderr, fmt, ap);
    va_end(ap);
    return n;
}
