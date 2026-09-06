#include "core/embedding_engine.h"
#include "core/engine_config.h"
#include "core/jni/embedding_registry.h"
#include "core/jni/engine_registry.h"
#include "core/jni/jni_callbacks.h"
#include "core/llm_engine.h"

#include <algorithm>
#include <cstdint>
#include <jni.h>
#include <memory>
#include <string>
#include <vector>

namespace {
JavaVM* g_java_vm = nullptr;
} // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    g_java_vm = vm;
    return JNI_VERSION_1_6;
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_loadBackendNative(
    JNIEnv* env, jobject, jstring path, jint backend_id, jboolean enable_draft_prefill,
    jstring system_session_cache_path, jstring tools_json, jstring projector_path, jobject load_state_callback) {

    if (!env || !path) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }
    if (backend_id != 0) {
        return static_cast<jint>(backend_status::ERROR_UNSUPPORTED_BACKEND);
    }
    if (!g_java_vm && env->GetJavaVM(&g_java_vm) != JNI_OK) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }

    const char* c_path = env->GetStringUTFChars(path, nullptr);
    if (!c_path) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }
    std::string model_path = c_path;
    env->ReleaseStringUTFChars(path, c_path);

    std::string system_cache;
    if (system_session_cache_path) {
        const char* c_cache = env->GetStringUTFChars(system_session_cache_path, nullptr);
        if (c_cache) {
            system_cache = c_cache;
            env->ReleaseStringUTFChars(system_session_cache_path, c_cache);
        }
    }

    std::string tools;
    if (tools_json) {
        const char* c_tools = env->GetStringUTFChars(tools_json, nullptr);
        if (c_tools) {
            tools = c_tools;
            env->ReleaseStringUTFChars(tools_json, c_tools);
        }
    }

    std::string projector;
    if (projector_path) {
        const char* c_projector = env->GetStringUTFChars(projector_path, nullptr);
        if (c_projector) {
            projector = c_projector;
            env->ReleaseStringUTFChars(projector_path, c_projector);
        }
    }

    auto notifier = jni::load_state_notifier::make(env, g_java_vm, load_state_callback);

    engine_config cfg = default_engine_config(model_path, enable_draft_prefill == JNI_TRUE, system_cache, projector);
    cfg.ctx_config.tools_json = tools;
    // tools and image tokens both need more room than the default context
    if (!tools.empty()) {
        cfg.ctx_config.n_ctx = std::max(cfg.ctx_config.n_ctx, 2048);
    }
    if (!projector.empty()) {
        cfg.ctx_config.n_ctx = std::max(cfg.ctx_config.n_ctx, 4096);
    }

    if (notifier)
        notifier->notify(engine_state::LOADING, backend_status::OK);

    auto engine = engine_registry::set(std::make_shared<llm_engine>(cfg));
    const backend_status status = engine->load_model();

    if (notifier) {
        notifier->notify(status == backend_status::OK ? engine_state::READY : engine_state::ERROR, status);
    }

    return static_cast<jint>(status);
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_generateResponseNative(
    JNIEnv* env, jobject, jstring j_prompt, jbyteArray j_image_bytes, jobject callback) {

    if (!env || !j_prompt || !callback) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }

    auto engine = engine_registry::get();
    if (!engine) {
        return static_cast<jint>(backend_status::ERROR_NOT_INITIALIZED);
    }

    const char* prompt = env->GetStringUTFChars(j_prompt, nullptr);
    if (!prompt) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }
    std::string std_prompt(prompt);
    env->ReleaseStringUTFChars(j_prompt, prompt);

    std::vector<uint8_t> image_bytes;
    if (j_image_bytes) {
        const jsize len = env->GetArrayLength(j_image_bytes);
        if (len > 0) {
            image_bytes.resize(static_cast<size_t>(len));
            env->GetByteArrayRegion(j_image_bytes, 0, len, reinterpret_cast<jbyte*>(image_bytes.data()));
        }
    }

    stream_sink sink;
    sink.content = jni::make_token_callback(env, callback);
    if (!sink.content) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }
    if (auto cb = jni::make_reasoning_callback(env, callback)) {
        sink.reasoning = std::move(cb);
    }
    if (auto cb = jni::make_tool_call_callback(env, callback)) {
        sink.tool_call = std::move(cb);
    }

    const backend_status status = engine->chat(std_prompt, sink, image_bytes);
    if (env->ExceptionCheck())
        env->ExceptionClear();
    return static_cast<jint>(status);
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_submitToolResultNative(
    JNIEnv* env, jobject, jstring j_tool_name, jstring j_tool_call_id, jstring j_result, jobject callback) {

    if (!env || !j_tool_name || !j_result || !callback) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }

    auto engine = engine_registry::get();
    if (!engine) {
        return static_cast<jint>(backend_status::ERROR_NOT_INITIALIZED);
    }

    const auto to_std = [&](jstring s) -> std::string {
        if (!s) {
            return {};
        }
        const char* c = env->GetStringUTFChars(s, nullptr);
        if (!c) {
            if (env->ExceptionCheck())
                env->ExceptionClear();
            return {};
        }
        std::string out(c);
        env->ReleaseStringUTFChars(s, c);
        return out;
    };

    const std::string tool_name = to_std(j_tool_name);
    const std::string tool_call_id = to_std(j_tool_call_id);
    const std::string result = to_std(j_result);

    stream_sink sink;
    sink.content = jni::make_token_callback(env, callback);
    if (!sink.content) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }
    if (auto cb = jni::make_reasoning_callback(env, callback)) {
        sink.reasoning = std::move(cb);
    }
    if (auto cb = jni::make_tool_call_callback(env, callback)) {
        sink.tool_call = std::move(cb);
    }

    const backend_status status = engine->submit_tool_result({tool_name, tool_call_id, result}, sink);
    if (env->ExceptionCheck())
        env->ExceptionClear();
    return static_cast<jint>(status);
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_prefillDraftNative(
    JNIEnv* env, jobject, jstring j_draft_text) {

    if (!env) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }

    auto engine = engine_registry::get();
    if (!engine) {
        return static_cast<jint>(backend_status::ERROR_NOT_INITIALIZED);
    }

    std::string draft;
    if (j_draft_text) {
        const char* c_draft = env->GetStringUTFChars(j_draft_text, nullptr);
        if (c_draft) {
            draft = c_draft;
            env->ReleaseStringUTFChars(j_draft_text, c_draft);
        } else if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
    }

    return static_cast<jint>(engine->prefill_draft(draft));
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_cancelNative(JNIEnv*, jobject) {
    auto engine = engine_registry::get();
    if (!engine) {
        return static_cast<jint>(backend_status::ERROR_NOT_INITIALIZED);
    }
    engine->request_cancel();
    return static_cast<jint>(backend_status::OK);
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_unloadNative(JNIEnv*, jobject) {
    engine_registry::reset(); // returned shared_ptr destructs outside the registry lock
    return static_cast<jint>(backend_status::OK);
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_saveSessionNative(JNIEnv* env,
                                                                                                    jobject,
                                                                                                    jstring j_path) {

    if (!env || !j_path) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }

    auto engine = engine_registry::get();
    if (!engine) {
        return static_cast<jint>(backend_status::ERROR_NOT_INITIALIZED);
    }

    const char* c_path = env->GetStringUTFChars(j_path, nullptr);
    if (!c_path) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }
    std::string path(c_path);
    env->ReleaseStringUTFChars(j_path, c_path);

    return static_cast<jint>(engine->save_snapshot(path));
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniInferenceEngine_loadSessionNative(JNIEnv* env,
                                                                                                    jobject,
                                                                                                    jstring j_path) {

    if (!env || !j_path) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }

    auto engine = engine_registry::get();
    if (!engine) {
        return static_cast<jint>(backend_status::ERROR_NOT_INITIALIZED);
    }

    const char* c_path = env->GetStringUTFChars(j_path, nullptr);
    if (!c_path) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }
    std::string path(c_path);
    env->ReleaseStringUTFChars(j_path, c_path);

    return static_cast<jint>(engine->load_snapshot(path));
}

// ── Embedding engine (JniEmbeddingEngine) ────────────────────────────────────
// A second resident engine for on-device retrieval. Independent of the chat
// engine above: separate registry, separate llama_context.

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniEmbeddingEngine_loadEmbeddingModelNative(
    JNIEnv* env, jobject, jstring j_path, jint output_dim, jint n_threads) {

    if (!env || !j_path) {
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }
    const char* c_path = env->GetStringUTFChars(j_path, nullptr);
    if (!c_path) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return static_cast<jint>(backend_status::ERROR_UNKNOWN);
    }
    embedding_engine::config cfg;
    cfg.model_path = c_path;
    env->ReleaseStringUTFChars(j_path, c_path);
    if (output_dim > 0) {
        cfg.output_dim = output_dim;
    }
    if (n_threads > 0) {
        cfg.n_threads = n_threads;
    }

    auto engine = embedding_registry::set(std::make_shared<embedding_engine>(cfg));
    return static_cast<jint>(engine->load_model());
}

JNIEXPORT jfloatArray JNICALL Java_com_example_infercore_nativebridge_JniEmbeddingEngine_embedNative(
    JNIEnv* env, jobject, jobjectArray j_texts, jstring j_prefix) {

    if (!env) {
        return nullptr;
    }
    jfloatArray empty = env->NewFloatArray(0);
    if (!j_texts) {
        return empty;
    }
    auto engine = embedding_registry::get();
    if (!engine) {
        return empty;
    }

    std::string prefix;
    if (j_prefix) {
        const char* c_prefix = env->GetStringUTFChars(j_prefix, nullptr);
        if (c_prefix) {
            prefix = c_prefix;
            env->ReleaseStringUTFChars(j_prefix, c_prefix);
        }
    }

    const jsize count = env->GetArrayLength(j_texts);
    std::vector<std::string> texts;
    texts.reserve(static_cast<size_t>(count));
    for (jsize i = 0; i < count; ++i) {
        auto j_text = static_cast<jstring>(env->GetObjectArrayElement(j_texts, i));
        if (j_text) {
            const char* c_text = env->GetStringUTFChars(j_text, nullptr);
            texts.emplace_back(c_text ? c_text : "");
            if (c_text)
                env->ReleaseStringUTFChars(j_text, c_text);
            env->DeleteLocalRef(j_text);
        } else {
            texts.emplace_back();
        }
    }

    std::vector<float> vectors;
    const backend_status status = engine->embed(texts, prefix, vectors);
    if (status != backend_status::OK) {
        return empty;
    }

    jfloatArray result = env->NewFloatArray(static_cast<jsize>(vectors.size()));
    if (!result) {
        return empty;
    }
    env->SetFloatArrayRegion(result, 0, static_cast<jsize>(vectors.size()), vectors.data());
    return result;
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniEmbeddingEngine_embeddingDimensionNative(JNIEnv*,
                                                                                                           jobject) {
    auto engine = embedding_registry::get();
    return engine ? static_cast<jint>(engine->dim()) : 0;
}

JNIEXPORT jboolean JNICALL Java_com_example_infercore_nativebridge_JniEmbeddingEngine_isEmbeddingReadyNative(JNIEnv*,
                                                                                                             jobject) {
    auto engine = embedding_registry::get();
    return (engine && engine->ready()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL Java_com_example_infercore_nativebridge_JniEmbeddingEngine_unloadEmbeddingModelNative(JNIEnv*,
                                                                                                             jobject) {
    embedding_registry::reset(); // returned shared_ptr destructs outside the registry lock
    return static_cast<jint>(backend_status::OK);
}

} // extern "C"
