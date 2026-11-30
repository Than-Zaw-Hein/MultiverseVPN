#include <jni.h>
#include "_cgo_export.h"

JNIEXPORT jint JNICALL Java_com_multiversevpn_app_OutlineTunnel_configure(
        JNIEnv *env, jclass type, jbyteArray encoded, jint fd) {
    jsize size = (*env)->GetArrayLength(env, encoded);
    jbyte *data = (*env)->GetByteArrayElements(env, encoded, NULL);
    if (!data) return 3;
    jint result = fd < 0 ? validateOutline((char *)data, size)
                         : startOutline((char *)data, size, fd);
    (*env)->ReleaseByteArrayElements(env, encoded, data, JNI_ABORT);
    return result;
}

JNIEXPORT void JNICALL Java_com_multiversevpn_app_OutlineTunnel_stop(
        JNIEnv *env, jclass type) {
    stopOutline();
}

JNIEXPORT jboolean JNICALL Java_com_multiversevpn_app_OutlineTunnel_isRunning(
        JNIEnv *env, jclass type) {
    return outlineRunning() ? JNI_TRUE : JNI_FALSE;
}
