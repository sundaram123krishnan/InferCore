#include "core/llm_engine.h"
#include <atomic>
#include <functional>
#include <jni.h>
#include <memory>
#include <mutex>
#include <string>

namespace {
    std::mutex g_engine_mutex;
    std::shared_ptr<LlmEngine> g_llm_engine;
    JavaVM *g_java_vm = nullptr;

    [[nodiscard]] bool IsTerminalEngineState(const EngineState state) {
        return state == EngineState::READY || state == EngineState::ERROR ||
               state == EngineState::UNINITIALIZED;
    }

    class JniLoadStateNotifier {
    public:
        JniLoadStateNotifier(JavaVM *vm, jobject callback_global, const jmethodID on_state_method) :
                vm_(vm), callback_global_(callback_global), on_state_method_(on_state_method) {}

        ~JniLoadStateNotifier() { Release(); }

        void Notify(const EngineState state, const BackendStatus status) {
            if (!vm_ || !callback_global_ || !on_state_method_ || released_.load()) {
                return;
            }

            JNIEnv *env = nullptr;
            bool attached = false;
            if (vm_->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_6) != JNI_OK) {
                if (vm_->AttachCurrentThread(&env, nullptr) != JNI_OK) {
                    return;
                }
                attached = true;
            }

            env->CallVoidMethod(callback_global_, on_state_method_, static_cast<jint>(state),
                                static_cast<jint>(status));
            if (env->ExceptionCheck()) {
                env->ExceptionClear();
            }

            if (IsTerminalEngineState(state)) {
                Release(env);
            }

            if (attached) {
                vm_->DetachCurrentThread();
            }
        }

    private:
        void Release(JNIEnv *env = nullptr) {
            if (released_.exchange(true) || !callback_global_) {
                return;
            }

            bool attached = false;
            JNIEnv *release_env = env;
            if (!release_env) {
                if (!vm_) {
                    callback_global_ = nullptr;
                    return;
                }
                if (vm_->GetEnv(reinterpret_cast<void **>(&release_env), JNI_VERSION_1_6) !=
                    JNI_OK) {
                    if (vm_->AttachCurrentThread(&release_env, nullptr) != JNI_OK) {
                        callback_global_ = nullptr;
                        return;
                    }
                    attached = true;
                }
            }

            release_env->DeleteGlobalRef(callback_global_);
            callback_global_ = nullptr;

            if (attached) {
                vm_->DetachCurrentThread();
            }
        }

        JavaVM *vm_ = nullptr;
        jobject callback_global_ = nullptr;
        jmethodID on_state_method_ = nullptr;
        std::atomic<bool> released_{false};
    };
} // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *) {
    g_java_vm = vm;
    return JNI_VERSION_1_6;
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_loadBackendNative(
        JNIEnv *env, jobject, jstring path, jint backendId, jboolean toolCallingMode,
        jboolean enableDraftPrefill, jstring systemSessionCachePath, jobject loadStateCallback) {

    if (!env || !path) {
        return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
    }

    if (!g_java_vm && env->GetJavaVM(&g_java_vm) != JNI_OK) {
        return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
    }

    std::shared_ptr<LlmEngine> engine;
    {
        std::lock_guard<std::mutex> lock(g_engine_mutex);
        if (!g_llm_engine) {
            g_llm_engine = std::make_shared<LlmEngine>();
        }
        engine = g_llm_engine;
    }

    const char *c_path = env->GetStringUTFChars(path, nullptr);
    if (!c_path) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
    }

    std::shared_ptr<JniLoadStateNotifier> notifier;
    if (loadStateCallback) {
        jclass cbClass = env->GetObjectClass(loadStateCallback);
        if (!cbClass) {
            if (env->ExceptionCheck()) {
                env->ExceptionClear();
            }
            env->ReleaseStringUTFChars(path, c_path);
            return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
        }

        jmethodID onStateMethod = env->GetMethodID(cbClass, "onStateChanged", "(II)V");
        env->DeleteLocalRef(cbClass);

        if (!onStateMethod) {
            if (env->ExceptionCheck()) {
                env->ExceptionClear();
            }
            env->ReleaseStringUTFChars(path, c_path);
            return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
        }

        jobject callbackGlobalRef = env->NewGlobalRef(loadStateCallback);
        if (!callbackGlobalRef) {
            env->ReleaseStringUTFChars(path, c_path);
            return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
        }

        notifier = std::make_shared<JniLoadStateNotifier>(g_java_vm, callbackGlobalRef,
                                                          onStateMethod);
    }

    BackendStatus status = BackendStatus::ERROR_UNKNOWN;

    if (backendId == 0) {
        LlmModelConfig mc;
        mc.model_path = c_path;

        LlmCtxConfig cc;
        cc.inference_mode = toolCallingMode ? InferenceMode::TOOL_CALLING : InferenceMode::CHAT;
        cc.enable_draft_prefill = enableDraftPrefill == JNI_TRUE;
        if (systemSessionCachePath) {
            const char *c_cache = env->GetStringUTFChars(systemSessionCachePath, nullptr);
            if (c_cache) {
                cc.system_session_cache_path = c_cache;
                env->ReleaseStringUTFChars(systemSessionCachePath, c_cache);
            }
        }

        LlmEngine::StateListener listener;
        if (notifier) {
            listener = [notifier](const EngineState state, const BackendStatus callback_status) {
                notifier->Notify(state, callback_status);
            };
        }

        status = engine->LoadModelAsync(mc, cc, listener);
    } else {
        status = BackendStatus::ERROR_UNSUPPORTED_BACKEND;
    }

    env->ReleaseStringUTFChars(path, c_path);

    if (notifier && status != BackendStatus::OK) {
        notifier->Notify(EngineState::ERROR, status);
    }

    return static_cast<jint>(status);
}

JNIEXPORT jint JNICALL
Java_com_example_infercore_nativebridge_JniInferenceEngine_generateResponseNative(
        JNIEnv *env, jobject, jstring jPrompt, jobject callback) {

    if (!env || !jPrompt || !callback) {
        return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
    }

    std::shared_ptr<LlmEngine> engine;
    {
        std::lock_guard<std::mutex> lock(g_engine_mutex);
        engine = g_llm_engine;
    }
    if (!engine) {
        return static_cast<jint>(BackendStatus::ERROR_NOT_INITIALIZED);
    }

    const char *prompt = env->GetStringUTFChars(jPrompt, nullptr);
    if (!prompt) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
    }

    std::string std_prompt(prompt);
    env->ReleaseStringUTFChars(jPrompt, prompt);

    jclass cbClass = env->GetObjectClass(callback);
    if (!cbClass) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
    }

    jmethodID onTokenMethod = env->GetMethodID(cbClass, "onToken", "(Ljava/lang/String;)V");
    env->DeleteLocalRef(cbClass);

    if (!onTokenMethod) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
    }

    std::function<void(const std::string &)> callback_wrapper = [env, callback, onTokenMethod](
            const std::string &text) {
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

    BackendStatus status = engine->Chat(std_prompt, callback_wrapper);

    return static_cast<jint>(status);
}

JNIEXPORT jint JNICALL
Java_com_example_infercore_nativebridge_JniInferenceEngine_prefillDraftNative(
        JNIEnv *env, jobject, jstring jDraftText) {
    if (!env || !jDraftText) {
        return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
    }

    std::shared_ptr<LlmEngine> engine;
    {
        std::lock_guard<std::mutex> lock(g_engine_mutex);
        engine = g_llm_engine;
    }
    if (!engine) {
        return static_cast<jint>(BackendStatus::ERROR_NOT_INITIALIZED);
    }

    const char *draft_text = env->GetStringUTFChars(jDraftText, nullptr);
    if (!draft_text) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return static_cast<jint>(BackendStatus::ERROR_UNKNOWN);
    }

    const std::string draft_input(draft_text);
    env->ReleaseStringUTFChars(jDraftText, draft_text);

    const BackendStatus status = engine->PrefillDraft(draft_input);
    return static_cast<jint>(status);
}

JNIEXPORT jint JNICALL
Java_com_example_infercore_nativebridge_JniInferenceEngine_cancelNative(JNIEnv *, jobject) {
    std::shared_ptr<LlmEngine> engine;
    {
        std::lock_guard<std::mutex> lock(g_engine_mutex);
        engine = g_llm_engine;
    }
    if (engine) {
        engine->RequestCancel();
        return static_cast<jint>(BackendStatus::OK);
    }
    return static_cast<jint>(BackendStatus::ERROR_NOT_INITIALIZED);
}

JNIEXPORT jint JNICALL
Java_com_example_infercore_nativebridge_JniInferenceEngine_unloadNative(JNIEnv *, jobject) {
    std::shared_ptr<LlmEngine> engine_to_unload;
    {
        std::lock_guard<std::mutex> lock(g_engine_mutex);
        engine_to_unload = g_llm_engine;
        g_llm_engine.reset();
    }
    if (engine_to_unload) {
        engine_to_unload->UnloadModel();
    }
    return static_cast<jint>(BackendStatus::OK);
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_saveSessionNative(
        JNIEnv *env, jobject, jstring jPath) {
    if (!env || !jPath) {
        return static_cast<jint>(BackendStatus::ERROR_SAVE_SESSION_FAILED);
    }
    std::shared_ptr<LlmEngine> engine;
    {
        std::lock_guard<std::mutex> lock(g_engine_mutex);
        engine = g_llm_engine;
    }
    if (!engine) {
        return static_cast<jint>(BackendStatus::ERROR_NOT_INITIALIZED);
    }
    const char *path = env->GetStringUTFChars(jPath, nullptr);
    if (!path) {
        return static_cast<jint>(BackendStatus::ERROR_SAVE_SESSION_FAILED);
    }
    const BackendStatus status = engine->SaveSession(path);
    env->ReleaseStringUTFChars(jPath, path);
    return static_cast<jint>(status);
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_loadSessionNative(
        JNIEnv *env, jobject, jstring jPath) {
    if (!env || !jPath) {
        return static_cast<jint>(BackendStatus::ERROR_LOAD_SESSION_FAILED);
    }
    std::shared_ptr<LlmEngine> engine;
    {
        std::lock_guard<std::mutex> lock(g_engine_mutex);
        engine = g_llm_engine;
    }
    if (!engine) {
        return static_cast<jint>(BackendStatus::ERROR_NOT_INITIALIZED);
    }
    const char *path = env->GetStringUTFChars(jPath, nullptr);
    if (!path) {
        return static_cast<jint>(BackendStatus::ERROR_LOAD_SESSION_FAILED);
    }
    const BackendStatus status = engine->LoadSession(path);
    env->ReleaseStringUTFChars(jPath, path);
    return static_cast<jint>(status);
}

}
