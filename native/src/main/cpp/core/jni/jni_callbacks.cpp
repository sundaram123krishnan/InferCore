#include "jni_callbacks.h"

namespace jni {

namespace {

bool acquire_env(JavaVM* vm, JNIEnv*& env, bool& attached) noexcept {
    env = nullptr;
    attached = false;
    if (!vm)
        return false;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) == JNI_OK) {
        return env != nullptr;
    }
    if (vm->AttachCurrentThread(&env, nullptr) != JNI_OK) {
        return false;
    }
    attached = true;
    return true;
}

} // namespace

std::shared_ptr<load_state_notifier> load_state_notifier::make(JNIEnv* env, JavaVM* vm, jobject local_callback) {
    if (!env || !vm || !local_callback)
        return nullptr;

    jclass cb_class = env->GetObjectClass(local_callback);
    if (!cb_class) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return nullptr;
    }

    const jmethodID on_state_method = env->GetMethodID(cb_class, "onStateChanged", "(II)V");
    env->DeleteLocalRef(cb_class);

    if (!on_state_method) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return nullptr;
    }

    jobject global_ref = env->NewGlobalRef(local_callback);
    if (!global_ref) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return nullptr;
    }

    return std::shared_ptr<load_state_notifier>(new load_state_notifier(vm, global_ref, on_state_method));
}

load_state_notifier::load_state_notifier(JavaVM* vm, jobject global_callback, jmethodID method) noexcept :
    vm_(vm), callback_global_(global_callback), on_state_method_(method) {}

load_state_notifier::~load_state_notifier() {
    release();
}

void load_state_notifier::notify(engine_state state, backend_status status) {
    if (!vm_ || !callback_global_ || released_.load())
        return;

    JNIEnv* env = nullptr;
    bool attached = false;
    if (!acquire_env(vm_, env, attached))
        return;

    env->CallVoidMethod(callback_global_, on_state_method_, static_cast<jint>(state), static_cast<jint>(status));
    if (env->ExceptionCheck())
        env->ExceptionClear();

    if (attached)
        vm_->DetachCurrentThread();
}

void load_state_notifier::release() {
    if (released_.exchange(true) || !callback_global_)
        return;

    JNIEnv* env = nullptr;
    bool attached = false;
    if (acquire_env(vm_, env, attached) && env) {
        env->DeleteGlobalRef(callback_global_);
    }
    callback_global_ = nullptr;
    if (attached)
        vm_->DetachCurrentThread();
}

std::function<void(const std::string&)> make_token_callback(JNIEnv* env, jobject callback) {
    if (!env || !callback)
        return {};

    jclass cb_class = env->GetObjectClass(callback);
    if (!cb_class) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return {};
    }

    const jmethodID on_token_method = env->GetMethodID(cb_class, "onToken", "(Ljava/lang/String;)V");
    env->DeleteLocalRef(cb_class);

    if (!on_token_method) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return {};
    }

    return [env, callback, on_token_method](const std::string& text) {
        jstring j_text = env->NewStringUTF(text.c_str());
        if (!j_text) {
            if (env->ExceptionCheck())
                env->ExceptionClear();
            return;
        }
        env->CallVoidMethod(callback, on_token_method, j_text);
        env->DeleteLocalRef(j_text);
        if (env->ExceptionCheck())
            env->ExceptionClear();
    };
}

std::function<void(const std::string&)> make_reasoning_callback(JNIEnv* env, jobject callback) {
    if (!env || !callback)
        return {};

    jclass cb_class = env->GetObjectClass(callback);
    if (!cb_class) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return {};
    }

    const jmethodID on_reasoning_method = env->GetMethodID(cb_class, "onReasoning", "(Ljava/lang/String;)V");
    env->DeleteLocalRef(cb_class);

    if (!on_reasoning_method) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return {};
    }

    return [env, callback, on_reasoning_method](const std::string& text) {
        jstring j_text = env->NewStringUTF(text.c_str());
        if (!j_text) {
            if (env->ExceptionCheck())
                env->ExceptionClear();
            return;
        }
        env->CallVoidMethod(callback, on_reasoning_method, j_text);
        env->DeleteLocalRef(j_text);
        if (env->ExceptionCheck())
            env->ExceptionClear();
    };
}

std::function<void(const tool_call_native&)> make_tool_call_callback(JNIEnv* env, jobject callback) {
    if (!env || !callback)
        return {};

    jclass cb_class = env->GetObjectClass(callback);
    if (!cb_class) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return {};
    }

    const jmethodID on_tool_call_method =
        env->GetMethodID(cb_class, "onToolCall", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V");
    env->DeleteLocalRef(cb_class);

    if (!on_tool_call_method) {
        if (env->ExceptionCheck())
            env->ExceptionClear();
        return {};
    }

    return [env, callback, on_tool_call_method](const tool_call_native& call) {
        jstring j_name = env->NewStringUTF(call.name.c_str());
        jstring j_args = env->NewStringUTF(call.arguments_json.c_str());
        jstring j_id = env->NewStringUTF(call.id.c_str());
        if (j_name && j_args && j_id) {
            env->CallVoidMethod(callback, on_tool_call_method, j_name, j_args, j_id);
        }
        if (j_name)
            env->DeleteLocalRef(j_name);
        if (j_args)
            env->DeleteLocalRef(j_args);
        if (j_id)
            env->DeleteLocalRef(j_id);
        if (env->ExceptionCheck())
            env->ExceptionClear();
    };
}

} // namespace jni
