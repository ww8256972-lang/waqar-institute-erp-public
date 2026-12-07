#ifndef STUB_JNI_H
#define STUB_JNI_H

/* Minimal JNI type stubs for host compilation of C++20 adversarial tests.
   These are NOT real JNI headers — they only provide the types and members
   needed for static compilation (clang -fsyntax-only) on a Linux host. */

typedef unsigned char   jboolean;
typedef unsigned short  jchar;
typedef short           jshort;
typedef int             jint;
typedef int             jsize;
typedef signed char     jbyte;
typedef long            jlong;
typedef float           jfloat;
typedef double          jdouble;
typedef void*           jobject;

typedef jobject         jclass;
typedef jobject         jstring;
typedef jobject         jthrowable;
typedef jobject         jweak;
typedef jobject         jfloatArray;
typedef jobject         jintArray;
typedef jobject         jlongArray;
typedef jobject         jbooleanArray;
typedef jobject         jbyteArray;
typedef jobject         jcharArray;
typedef jobject         jdoubleArray;
typedef jobject         jobjectArray;
typedef jobject         jarray;
typedef jobject         jfieldID;
typedef jobject         jmethodID;

typedef struct JNIEnv   JNIEnv;
typedef struct JavaVM   JavaVM;

#define JNI_FALSE 0
#define JNI_TRUE 1
#define JNI_VERSION_1_6 0x00010006
#define JNI_OK 0
#define JNI_ERR (-1)

#ifdef __cplusplus
struct JavaVM {
    jint GetEnv(void**, jint);
};

struct JNINativeMethod {
    const char* name;
    const char* signature;
    void*       fnPtr;
};

struct JNIEnv {
    jint        GetVersion();
    jclass      FindClass(const char*);
    jfieldID    GetFieldID(jclass, const char*, const char*);
    jmethodID   GetMethodID(jclass, const char*, const char*);
    jfieldID    GetStaticFieldID(jclass, const char*, const char*);
    jobject     GetStaticObjectField(jclass, jfieldID);
    jint        GetIntField(jobject, jfieldID);
    jobject     GetObjectClass(jobject);
    jboolean    CallBooleanMethod(jobject, jmethodID, ...);
    jobject     CallObjectMethod(jobject, jmethodID, ...);
    jint        RegisterNatives(jclass, const JNINativeMethod*, jint);
    jsize       GetArrayLength(jarray);
    jbyte*      GetByteArrayElements(jbyteArray, jboolean*);
    void        ReleaseByteArrayElements(jbyteArray, jbyte*, jint);
    void        GetByteArrayRegion(jbyteArray, jint, jint, jbyte*);
    void        SetByteArrayRegion(jbyteArray, jint, jint, const jbyte*);
    jfloat      GetFloatArrayRegion(jfloatArray, jint, jint, jfloat*);
    void        SetFloatArrayRegion(jfloatArray, jint, jint, const jfloat*);
    jbyteArray  NewByteArray(jint);
    jfloatArray NewFloatArray(jint);
    jstring     NewString(const jchar*, jint);
    jstring     NewStringUTF(const char*);
    const char* GetStringUTFChars(jstring, jboolean*);
    void        ReleaseStringUTFChars(jstring, const char*);
    jboolean    ExceptionCheck();
    void        ExceptionClear();
    void        DeleteLocalRef(jobject);
};

#define JNIEXPORT
#define JNICALL
#endif

#endif /* STUB_JNI_H */
