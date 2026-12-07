#ifndef STUB_JNI_H
#define STUB_JNI_H

/* Minimal JNI type stubs for host compilation of C++20 adversarial tests.
   These are NOT real JNI headers — they only provide the types needed for
   static compilation of test files on a Linux host (no Android NDK present). */

#ifdef __cplusplus
extern "C" {
#endif

typedef unsigned char      jboolean;
typedef unsigned short     jchar;
typedef short              jshort;
typedef int                jint;
typedef long               jlong;
typedef float              jfloat;
typedef double             jdouble;
typedef void               jvoid;

typedef jint               jsize;

typedef struct JNIEnv      JNIEnv;
typedef struct JavaVM      JavaVM;

typedef jobject            jclass;
typedef jobject            jobject;
typedef jobject            jstring;
typedef jobject            jthrowable;
typedef jobject            jweak;

#ifdef __cplusplus
}
#endif

#endif /* STUB_JNI_H */
