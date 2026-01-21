#include <jni.h>
#include <string>

#include "core/llm_engine.h"
#include "core/sd_engine.h"

static LlmEngine g_llm_engine;
static SdEngine g_sd_engine;

enum BackendType {
    BACKEND_LLAMA = 0,
    BACKEND_SD = 1
};

extern "C" {

JNIEXPORT jboolean Java_com_example_infercore_inference_InferenceEngine_loadBackendNative(JNIEnv *env, jobject, jstring jPath, jint backendId) {

    const char *path = env->GetStringUTFChars(jPath, nullptr);
    bool success = false;

    if (backendId == BACKEND_LLAMA) {
        g_sd_engine.UnloadModel();

        LlmModelConfig model_config;
        LlmCtxConfig ctx_config;
        model_config.model_path = path;

        success = g_llm_engine.LoadModel(model_config, ctx_config);

    } else if (backendId == BACKEND_SD) {
        g_llm_engine.UnloadModel();

        SdConfig config;
        config.model_path = path;

        success = g_sd_engine.LoadModel(config);
    }

    env->ReleaseStringUTFChars(jPath, path);
    return success ? JNI_TRUE : JNI_FALSE;
}

}