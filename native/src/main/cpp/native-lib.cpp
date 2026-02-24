#include <jni.h>
#include <string>
#include <memory>
#include <mutex>
#include <functional>
#include "core/llm_engine.h"

namespace {
    std::mutex g_engine_mutex;
    std::unique_ptr<LlmEngine> g_llm_engine;
}

extern "C" {

JNIEXPORT jint JNICALL
Java_com_example_infercore_nativebridge_JniInferenceEngine_loadBackendNative(JNIEnv *env, jobject,
                                                                             jstring path,
                                                                             jint backendId,
                                                                             jboolean toolCallingMode) {

    if (!env || !path) {
        return (jint) BackendStatus::ERROR_UNKNOWN;
    }

    std::lock_guard<std::mutex> lock(g_engine_mutex);

    if (!g_llm_engine) {
        g_llm_engine = std::make_unique<LlmEngine>();
    }

    const char *c_path = env->GetStringUTFChars(path, nullptr);
    if (!c_path) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return (jint) BackendStatus::ERROR_UNKNOWN;
    }

    BackendStatus status = BackendStatus::ERROR_UNKNOWN;

    if (backendId == 0) {
        LlmModelConfig mc;
        mc.model_path = c_path;

        LlmCtxConfig cc;
        cc.inference_mode = toolCallingMode ? InferenceMode::TOOL_CALLING : InferenceMode::CHAT;
        status = g_llm_engine->LoadModel(mc, cc);
    } else {
        status = BackendStatus::ERROR_UNSUPPORTED_BACKEND;
    }

    env->ReleaseStringUTFChars(path, c_path);
    return (jint) status;
}

JNIEXPORT jint JNICALL
Java_com_example_infercore_nativebridge_JniInferenceEngine_generateResponseNative(JNIEnv *env,
                                                                                  jobject,
                                                                                  jstring jPrompt,
                                                                                  jobject callback) {

    if (!env || !jPrompt || !callback) return (jint) BackendStatus::ERROR_UNKNOWN;

    std::unique_lock<std::mutex> lock(g_engine_mutex);
    if (!g_llm_engine || !g_llm_engine->IsLoaded()) {
        return (jint) BackendStatus::ERROR_NOT_INITIALIZED;
    }

    const char *prompt = env->GetStringUTFChars(jPrompt, nullptr);
    if (!prompt) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return (jint) BackendStatus::ERROR_UNKNOWN;
    }
    std::string std_prompt(prompt);
    env->ReleaseStringUTFChars(jPrompt, prompt);

    jclass cbClass = env->GetObjectClass(callback);
    if (!cbClass) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return (jint) BackendStatus::ERROR_UNKNOWN;
    }

    jmethodID onTokenMethod = env->GetMethodID(cbClass, "onToken", "(Ljava/lang/String;)V");
    env->DeleteLocalRef(cbClass);

    if (!onTokenMethod) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return (jint) BackendStatus::ERROR_UNKNOWN;
    }

    std::function<void(const std::string &)> callback_wrapper =
            [env, callback, onTokenMethod](const std::string &text) {
                jstring jText = env->NewStringUTF(text.c_str());
                if (jText) {
                    env->CallVoidMethod(callback, onTokenMethod, jText);
                    env->DeleteLocalRef(jText);
                    if (env->ExceptionCheck()) {
                        env->ExceptionClear();
                    }
                } else if (env->ExceptionCheck()) {
                    env->ExceptionClear();
                }
            };

    BackendStatus status = g_llm_engine->Chat(std_prompt, callback_wrapper);

    return (jint) status;
}

JNIEXPORT jint JNICALL
Java_com_example_infercore_nativebridge_JniInferenceEngine_cancelNative(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    if (g_llm_engine) {
        g_llm_engine->RequestCancel();
        return (jint) BackendStatus::OK;
    }
    return (jint) BackendStatus::ERROR_NOT_INITIALIZED;
}

JNIEXPORT jint JNICALL
Java_com_example_infercore_nativebridge_JniInferenceEngine_unloadNative(JNIEnv *, jobject) {

    std::lock_guard<std::mutex> lock(g_engine_mutex);
    if (g_llm_engine) {
        g_llm_engine->UnloadModel();
        g_llm_engine.reset();
    }
    return (jint) BackendStatus::OK;
}

}
