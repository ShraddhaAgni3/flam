#include <jni.h>
#include <android/log.h>
#include <opencv2/opencv.hpp>
using namespace cv;
#define LOG_TAG "EdgeDetectorNative"
#define ALOG(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_example_edgedetector_MainActivity_processFrameNative(JNIEnv *env, jobject thiz,
                                                              jbyteArray inputNV21_, jint width, jint height, jint edgeMode) {
    jbyte *nv21 = env->GetByteArrayElements(inputNV21_, NULL);
    if (nv21 == NULL) return NULL;
    Mat yuv(height + height/2, width, CV_8UC1, (unsigned char*)nv21);
    Mat bgr; cvtColor(yuv, bgr, COLOR_YUV2BGR_NV21);
    Mat rgba; cvtColor(bgr, rgba, COLOR_BGR2RGBA);
    if (edgeMode == 1) {
        Mat gray, edges; cvtColor(bgr, gray, COLOR_BGR2GRAY);
        Canny(gray, edges, 80, 160);
        Mat edgesRGBA; cvtColor(edges, edgesRGBA, COLOR_GRAY2RGBA);
        rgba = edgesRGBA;
    }
    int outSize = rgba.total() * rgba.elemSize();
    jbyteArray out = env->NewByteArray(outSize);
    env->SetByteArrayRegion(out, 0, outSize, reinterpret_cast<jbyte*>(rgba.data));
    env->ReleaseByteArrayElements(inputNV21_, nv21, 0);
    return out;
}
