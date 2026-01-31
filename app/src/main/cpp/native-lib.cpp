#include <jni.h>
#include <string>
#include "core/llm_engine.h"

static LlmEngine* g_llm_engine = nullptr;

extern "C" {

JNIEXPORT jint JNICALL
Java_com_example_infercore_inference_InferenceEngine_loadBackendNative(
        JNIEnv* env, jobject, jstring path, jint backendId) {

    if (!env || !path) {
        return (jint) BackendStatus::ERROR_UNKNOWN;
    }

    if (!g_llm_engine) {
        g_llm_engine = new LlmEngine();
        if (!g_llm_engine) {
            return (jint) BackendStatus::ERROR_UNKNOWN;
        }
    }

    const char* c_path = env->GetStringUTFChars(path, nullptr);
    if (!c_path) {
        return (jint) BackendStatus::ERROR_UNKNOWN;
    }

    BackendStatus status = BackendStatus::ERROR_UNKNOWN;

    if (backendId == 0) {
        LlmModelConfig mc;
        mc.model_path = c_path;

        LlmCtxConfig cc;
        status = g_llm_engine->LoadModel(mc, cc);
    }

    env->ReleaseStringUTFChars(path, c_path);
    return (jint) status;
}

JNIEXPORT void JNICALL
Java_com_example_infercore_inference_InferenceEngine_generateResponseNative(
        JNIEnv* env, jobject, jstring jPrompt, jobject callback) {

    if (!env || !jPrompt || !callback) {
        return;
    }

    if (!g_llm_engine || !g_llm_engine->IsLoaded()) {
        return;
    }

    const char* prompt = env->GetStringUTFChars(jPrompt, nullptr);
    if (!prompt) {
        return;
    }

    std::string std_prompt(prompt);

    jclass cbClass = env->GetObjectClass(callback);
    if (!cbClass) {
        env->ReleaseStringUTFChars(jPrompt, prompt);
        return;
    }

    jmethodID onTokenMethod =
            env->GetMethodID(cbClass, "onToken", "(Ljava/lang/String;)V");
    if (!onTokenMethod) {
        env->DeleteLocalRef(cbClass);
        env->ReleaseStringUTFChars(jPrompt, prompt);
        return;
    }

    jobject globalCallback = env->NewGlobalRef(callback);
    if (!globalCallback) {
        env->DeleteLocalRef(cbClass);
        env->ReleaseStringUTFChars(jPrompt, prompt);
        return;
    }

    JavaVM* jvm = nullptr;
    env->GetJavaVM(&jvm);
    if (!jvm) {
        env->DeleteGlobalRef(globalCallback);
        env->DeleteLocalRef(cbClass);
        env->ReleaseStringUTFChars(jPrompt, prompt);
        return;
    }

    auto callback_wrapper =
            [jvm, globalCallback, onTokenMethod](const std::string& text) {
                JNIEnv* thread_env = nullptr;
                bool attached = false;

                if (jvm->GetEnv((void**)&thread_env, JNI_VERSION_1_6) == JNI_EDETACHED) {
                    if (jvm->AttachCurrentThread(&thread_env, nullptr) != 0) {
                        return;
                    }
                    attached = true;
                }

                if (!thread_env) return;

                jstring jText = thread_env->NewStringUTF(text.c_str());
                if (jText) {
                    thread_env->CallVoidMethod(globalCallback, onTokenMethod, jText);
                    thread_env->DeleteLocalRef(jText);
                    thread_env->ExceptionClear();
                }

                if (attached) {
                    jvm->DetachCurrentThread();
                }
            };

    g_llm_engine->Chat(std_prompt, callback_wrapper);

    env->DeleteGlobalRef(globalCallback);
    env->DeleteLocalRef(cbClass);
    env->ReleaseStringUTFChars(jPrompt, prompt);
}

JNIEXPORT void JNICALL
Java_com_example_infercore_inference_InferenceEngine_unloadNative(
        JNIEnv*, jobject) {

    if (g_llm_engine) {
        g_llm_engine->UnloadModel();
        delete g_llm_engine;
        g_llm_engine = nullptr;
    }
}

}
