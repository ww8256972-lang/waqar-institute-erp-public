#ifndef STUB_ANDROID_LOG_H
#define STUB_ANDROID_LOG_H

/* Minimal stub for <android/log.h> — host compilation of C++20 adversarial tests.
   Only provides the symbols referenced by test code; no real Android logging. */

#ifdef __cplusplus
extern "C" {
#endif

enum android_LogPriority {
    ANDROID_LOG_UNKNOWN = 0,
    ANDROID_LOG_DEFAULT = 1,
    ANDROID_LOG_VERBOSE = 2,
    ANDROID_LOG_DEBUG = 3,
    ANDROID_LOG_INFO = 4,
    ANDROID_LOG_WARN = 5,
    ANDROID_LOG_ERROR = 6,
    ANDROID_LOG_FATAL = 7,
    ANDROID_LOG_SILENT = 7,
};

static inline int __android_log_print(int prio, const char* tag, const char* fmt, ...) {
    (void)prio; (void)tag; (void)fmt;
    return 0;
}

#ifdef __cplusplus
}
#endif

#endif /* STUB_ANDROID_LOG_H */
