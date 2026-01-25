#include <jni.h>
#include "core/llm_engine.h"

static LlmEngine *g_engine = nullptr;

extern "C" JNIEXPORT jint JNICALL
Java_com_example_infercore_inference_InferenceEngine_loadBackendNative(JNIEnv *env, jobject thiz,
                                                                       jstring path,
                                                                       jint backend_id) {

    if (!g_engine) g_engine = new LlmEngine();

    const char *c_path = env->GetStringUTFChars(path, nullptr);
    LlmModelConfig m_config;
    m_config.model_path = std::string(c_path);

    LlmCtxConfig c_config;

    BackendStatus status = g_engine->LoadModel(m_config, c_config);

    env->ReleaseStringUTFChars(path, c_path);
    return (jint) status;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_infercore_inference_InferenceEngine_generateResponseNative(JNIEnv *env,
                                                                            jobject thiz,
                                                                            jstring prompt,
                                                                            jobject callback) {

    if (!g_engine || !g_engine->IsLoaded()) return;

    const char *c_prompt = env->GetStringUTFChars(prompt, nullptr);
    std::string std_prompt(c_prompt);
    env->ReleaseStringUTFChars(prompt, c_prompt);

    jclass cbClass = env->GetObjectClass(callback);
    jmethodID methodId = env->GetMethodID(cbClass, "onToken", "(Ljava/lang/String;)V");

    LlmCtxConfig config;

    g_engine->Generate(std_prompt, config, [&](const std::string &token) {
        jstring jtoken = env->NewStringUTF(token.c_str());
        env->CallVoidMethod(callback, methodId, jtoken);
        env->DeleteLocalRef(jtoken);
    });
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_example_infercore_inference_InferenceEngine_formatChatTemplateNative(JNIEnv *env,
                                                                              jobject thiz,
                                                                              jobjectArray roles,
                                                                              jobjectArray contents) {

    if (!g_engine || !g_engine->IsLoaded()) return env->NewStringUTF("");

    int size = env->GetArrayLength(roles);
    std::vector<std::pair<std::string, std::string>> messages;

    for (int i = 0; i < size; ++i) {
        auto jRole = (jstring) env->GetObjectArrayElement(roles, i);
        auto jContent = (jstring) env->GetObjectArrayElement(contents, i);

        const char *cRole = env->GetStringUTFChars(jRole, nullptr);
        const char *cContent = env->GetStringUTFChars(jContent, nullptr);

        messages.push_back({std::string(cRole), std::string(cContent)});

        env->ReleaseStringUTFChars(jRole, cRole);
        env->ReleaseStringUTFChars(jContent, cContent);
        env->DeleteLocalRef(jRole);
        env->DeleteLocalRef(jContent);
    }

    std::string formatted = g_engine->ApplyChatTemplate(messages);

    return env->NewStringUTF(formatted.c_str());
}