#ifndef INFERCORE_JNI_CALLBACKS_H
#define INFERCORE_JNI_CALLBACKS_H

#include "../backend_status.h"
#include "../llm_engine.h"

#include <atomic>
#include <functional>
#include <jni.h>
#include <memory>
#include <string>

namespace jni {

class load_state_notifier {
  public:
    static std::shared_ptr<load_state_notifier> make(JNIEnv* env, JavaVM* vm, jobject local_callback);

    ~load_state_notifier();

    load_state_notifier(const load_state_notifier&) = delete;

    load_state_notifier& operator=(const load_state_notifier&) = delete;

    void notify(engine_state state, backend_status status);

  private:
    load_state_notifier(JavaVM* vm, jobject global_callback, jmethodID method) noexcept;

    void release();

    JavaVM* vm_ = nullptr;
    jobject callback_global_ = nullptr;
    jmethodID on_state_method_ = nullptr;
    std::atomic<bool> released_{false};
};

std::function<void(const std::string&)> make_token_callback(JNIEnv* env, jobject callback);

std::function<void(const std::string&)> make_reasoning_callback(JNIEnv* env, jobject callback);

std::function<void(const tool_call_native&)> make_tool_call_callback(JNIEnv* env, jobject callback);

} // namespace jni

#endif // INFERCORE_JNI_CALLBACKS_H
