#include <jni.h>
#include <string>
#include "core/backend_status.h"
#include "core/llm_engine.h"
#include "core/sd_engine.h"

static LlmEngine g_llm_engine;
static SdEngine g_sd_engine;

enum BackendType {
    BACKEND_LLAMA = 0,
    BACKEND_SD = 1
};

extern "C" {

JNIEXPORT jint Java_com_example_infercore_inference_InferenceEngine_loadBackendNative(JNIEnv *env, jobject, jstring jPath, jint backendId) {

    const char *path = env->GetStringUTFChars(jPath, nullptr);

    if (backendId == BACKEND_LLAMA) {
        g_sd_engine.UnloadModel();

        LlmModelConfig model_config;
        LlmCtxConfig ctx_config;
        model_config.model_path = path;

        BackendStatus status = g_llm_engine.LoadModel(model_config, ctx_config);
        return (jint)status;

    } else if (backendId == BACKEND_SD) {
        g_llm_engine.UnloadModel();

        SdConfig config;
        config.model_path = path;

        BackendStatus status = g_sd_engine.LoadModel(config);
        return (jint)status;
    }

    env->ReleaseStringUTFChars(jPath, path);
    return (jint)BackendStatus::OK;
}

}