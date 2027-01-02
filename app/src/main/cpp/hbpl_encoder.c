#include <jni.h>
#include <stdint.h>
#include <stdlib.h>

#include "hbpl_core.h"

#define TARGET_WIDTH 9921
#define TARGET_HEIGHT 7016

static void throw_runtime(JNIEnv *env, const char *message) {
    jclass exception = (*env)->FindClass(env, "java/lang/RuntimeException");
    if (exception != NULL) {
        (*env)->ThrowNew(env, exception, message);
    }
}

JNIEXPORT jbyteArray JNICALL
Java_com_benni_dellprint_NativeEncoder_encodePage(JNIEnv *env, jclass type, jintArray pixels,
                                                   jint width, jint height, jboolean color,
                                                   jint page_index) {
    (void) type;
    if (pixels == NULL || width <= 0 || height <= 0) {
        throw_runtime(env, "Ungültiges Bild");
        return NULL;
    }
    int64_t expected = (int64_t) width * (int64_t) height;
    if (expected > 0x7fffffff || (*env)->GetArrayLength(env, pixels) != (jsize) expected) {
        throw_runtime(env, "Bildgröße stimmt nicht");
        return NULL;
    }
    jint *data = (*env)->GetIntArrayElements(env, pixels, NULL);
    if (data == NULL) {
        return NULL;
    }
    unsigned char *output = NULL;
    size_t output_size = 0;
    int result = hbpl_encode_page((const uint32_t *) data, width, height, width,
            TARGET_WIDTH, TARGET_HEIGHT, color ? 1 : 0, page_index, &output, &output_size);
    (*env)->ReleaseIntArrayElements(env, pixels, data, JNI_ABORT);
    if (result != 0) {
        free(output);
        throw_runtime(env, "HBPL-Kodierung fehlgeschlagen");
        return NULL;
    }
    if (output_size > 0x7fffffff) {
        free(output);
        throw_runtime(env, "Druckseite ist zu groß");
        return NULL;
    }
    jbyteArray result_array = (*env)->NewByteArray(env, (jsize) output_size);
    if (result_array != NULL && output_size > 0) {
        (*env)->SetByteArrayRegion(env, result_array, 0, (jsize) output_size,
                (const jbyte *) output);
    }
    free(output);
    return result_array;
}
