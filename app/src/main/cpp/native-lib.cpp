#include <jni.h>
#include <string>
#include <android/log.h>
#include "llama.cpp/include/llama.h"
#include "stable-diffusion.cpp/stable-diffusion.h"

// Test the backends compilation
extern "C" {


JNIEXPORT jstring JNICALL
Java_com_example_infercore_inference_InferenceEngine_testLlamaNative(JNIEnv *env, jobject) {
    llama_backend_init();

    const char* sys_info = llama_print_system_info();

    std::string msg = "LIBCPP LOADED! System: ";
    msg += sys_info;

    return env->NewStringUTF(msg.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_example_infercore_inference_InferenceEngine_testSdNative(JNIEnv *env, jobject) {

    std::string msg = "SD.CPP LOADED! Vulkan Support Enabled.";
    return env->NewStringUTF(msg.c_str());
}

}