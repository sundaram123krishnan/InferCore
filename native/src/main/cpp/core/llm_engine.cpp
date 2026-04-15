#include "llm_engine.h"
#include "android_cpu_affinity.h"
#include "ggml.h"
#include "llm_engine_internal.h"
#include "prompt_templates.h"
#include "utils/token_utils.h"
#include <algorithm>
#include <android/log.h>
#include <cctype>
#include <chrono>
#include <cstdio>
#include <exception>
#include <filesystem>
#include <limits>
#include <stdexcept>
#include <utility>

LlmEngine::LlmEngine() = default;

LlmEngine::~LlmEngine() {
    UnloadModel();
}

void LlmEngine::SetState(const EngineState state, const BackendStatus status) {
    StateListener listener;
    {
        std::lock_guard<std::mutex> lock(state_mutex_);
        if (!llm_engine_internal::IsValidStateTransition(state_, state)) {
            return;
        }

        state_ = state;
        last_status_ = status;
        is_ready_.store(state == EngineState::READY);
        listener = state_listener_;

        if (state == EngineState::READY || state == EngineState::ERROR || state == EngineState::UNINITIALIZED) {
            state_listener_ = nullptr;
        }
    }
    state_cv_.notify_all();
    if (listener) {
        listener(state, status);
    }
}

void LlmEngine::AbortAndJoinLoadThread() {
    abort_work_.store(true);

    if (load_thread_ && load_thread_->joinable()) {
        if (load_thread_->get_id() != std::this_thread::get_id()) {
            load_thread_->join();
            load_thread_.reset();
        }
    } else {
        load_thread_.reset();
    }

    abort_work_.store(false);
}

void LlmEngine::ReleaseResourcesLocked() {
    sampler_.reset();
    chat_templates_.reset();

    if (ctx_) {
        llama_detach_threadpool(ctx_);
    }
    if (threadpool_prefill_) {
        ggml_threadpool_free(threadpool_prefill_);
        threadpool_prefill_ = nullptr;
    }
    if (threadpool_generation_) {
        ggml_threadpool_free(threadpool_generation_);
        threadpool_generation_ = nullptr;
    }

    if (ctx_) {
        llama_free(ctx_);
        ctx_ = nullptr;
    }
    if (model_) {
        llama_model_free(model_);
        model_ = nullptr;
    }
    if (batch_.token) {
        llama_batch_free(batch_);
    }
    batch_ = {0};

    chat_msgs_.clear();
    prompt_tokens_.clear();
    custom_stop_ids_.clear();
    generation_core_ids_.clear();
    prefill_core_ids_.clear();
    system_prompt_.clear();
    chat_system_prompt_.clear();
    tool_system_prompt_.clear();
    utf8_cache_.clear();
    inference_mode_ = InferenceMode::CHAT;
    draft_prefill_enabled_ = true;
    n_past_ = 0;
    batch_capacity_ = 0;
    system_prompt_tokens_ = 0;
    system_prefilled_ = false;
    max_gen_tokens_ = 0;
    utf8_expected_continuations_ = 0;
    generation_thread_count_ = llm_engine_internal::kDefaultGenerationThreadCount;
    prefill_thread_count_ = llm_engine_internal::kDefaultPrefillThreadCount;
    cancel_requested_.store(false);
    ClearDraftLocked();

    llama_backend_free();
}

void LlmEngine::ResetChatLocked() {
    chat_msgs_.clear();
    prompt_tokens_.clear();
    ResetUtf8Accumulator();
    n_past_ = 0;
    system_prompt_tokens_ = 0;
    system_prefilled_ = false;
    cancel_requested_.store(false);

    if (sampler_) {
        common_sampler_reset(sampler_.get());
    }

    if (ctx_) {
        llama_memory_t mem = llama_get_memory(ctx_);
        if (mem) {
            llama_memory_clear(mem, false);
        }
    }

    ClearDraftLocked();
}

BackendStatus
LlmEngine::InitializeModelAndContextLocked(const LlmModelConfig &mc, const LlmCtxConfig &cc) {
    if (!std::filesystem::exists(mc.model_path)) {
        return BackendStatus::ERROR_FILE_NOT_FOUND;
    }
    std::string extension = std::filesystem::path(mc.model_path).extension().string();
    std::transform(extension.begin(), extension.end(), extension.begin(),
                   [](const unsigned char c) { return static_cast<char>(std::tolower(c)); });
    if (extension != ".gguf") {
        return BackendStatus::ERROR_INVALID_MODEL_FORMAT;
    }

    try {
        ggml_backend_load_all();
    } catch (const std::exception &) {
        return BackendStatus::ERROR_BACKEND_INIT_FAILED;
    } catch (...) {
        return BackendStatus::ERROR_BACKEND_INIT_FAILED;
    }

    llama_model_params mparams = llama_model_default_params();
    mparams.use_mmap = mc.use_mmap;
    mparams.use_mlock = mc.use_mlock;
    mparams.check_tensors = mc.check_tensors; // disabled by default

    model_ = llama_model_load_from_file(mc.model_path.c_str(), mparams);
    if (!model_) {
        return BackendStatus::ERROR_MODEL_LOAD_FAILED;
    }

    generation_thread_count_ = llm_engine_internal::ResolveGenerationThreadCount(cc.n_threads);
    prefill_thread_count_ = llm_engine_internal::ResolvePrefillThreadCount(
            generation_thread_count_);

    const int configured_batch_size = llm_engine_internal::ResolveBatchSize(cc.batch_size);
    const int configured_ubatch_size = llm_engine_internal::ResolveUBatchSize(configured_batch_size,
                                                                              cc.ubatch_size);

    constexpr int kMaxCtx = 4096;
    const int effective_n_ctx = (cc.n_ctx > 0) ? cc.n_ctx : std::min(
            std::max(llama_model_n_ctx_train(model_), 1), kMaxCtx);

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = effective_n_ctx;
    cparams.n_batch = configured_batch_size;
    cparams.n_ubatch = configured_ubatch_size;
    cparams.n_threads = generation_thread_count_;
    cparams.n_threads_batch = generation_thread_count_;
    cparams.flash_attn_type = cc.flash_type;
    cparams.no_perf = true;    // no perf metrics
    cparams.op_offload = false; // move the computations to accelerated hardware
    cparams.offload_kqv = false;

    ctx_ = llama_init_from_model(model_, cparams);
    if (!ctx_) {
        return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;
    }

    return BackendStatus::OK;
}

BackendStatus LlmEngine::InitializeBatchLocked(const LlmCtxConfig &cc) {
    batch_capacity_ = llm_engine_internal::ResolveBatchSize(cc.batch_size);
    batch_ = llama_batch_init(batch_capacity_, 0, 1);
    if (!batch_.token) {
        return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;
    }
    return BackendStatus::OK;
}

BackendStatus LlmEngine::InitializeCpuThreadpoolsLocked() {
    std::vector<int> ordered_cores = android_cpu_affinity::DetectCoresByMaxFrequency();
    if (ordered_cores.empty()) {
        ordered_cores.push_back(0);
    }

    generation_core_ids_ = llm_engine_internal::SelectTopCores(ordered_cores, generation_thread_count_);
    prefill_core_ids_ = llm_engine_internal::SelectTopCores(ordered_cores, prefill_thread_count_);
    if (prefill_core_ids_.empty()) {
        prefill_core_ids_ = generation_core_ids_;
    }

    threadpool_generation_ = llm_engine_internal::CreateThreadpoolForCores(
            generation_thread_count_, generation_core_ids_, false,
            llm_engine_internal::kGenerationPollLevel);

    threadpool_prefill_ = llm_engine_internal::CreateThreadpoolForCores(prefill_thread_count_, prefill_core_ids_, true,
                                                                        llm_engine_internal::kPrefillPollLevel);

    if (!threadpool_generation_ || !threadpool_prefill_) {
        return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;
    }

    ApplyGenerationThreadingLocked();
    return BackendStatus::OK;
}

BackendStatus LlmEngine::InitializePromptsAndTemplatesLocked(const LlmCtxConfig &cc) {
    inference_mode_ = cc.inference_mode;
    max_gen_tokens_ = cc.max_gen_tokens;
    // qwen 3.5 ninja templates are corrupted, hence needs special loading from templates dir
    const bool is_qwen35_model = prompt_templates::IsQwen35Model(model_);
    // disable draft prefiling for qwen 3.5 models, partial token removal is not allowed
    draft_prefill_enabled_ = cc.enable_draft_prefill && !is_qwen35_model;

    if (cc.system_prompt.empty()) {
        chat_system_prompt_ = prompt_templates::DefaultSystemPrompt();
        tool_system_prompt_ = prompt_templates::FunctionGemmaDeveloperPrompt();
    } else {
        chat_system_prompt_ = cc.system_prompt;
        tool_system_prompt_ = cc.system_prompt;
    }

    system_prompt_ = inference_mode_ == InferenceMode::TOOL_CALLING ? tool_system_prompt_
                                                                    : chat_system_prompt_;
    system_session_cache_path_ = cc.system_session_cache_path;

    std::string chat_template_override;
    if (const char *model_template = prompt_templates::ModelSpecificChatTemplate(model_,
                                                                                 inference_mode_)) {
        chat_template_override = model_template;
    }

    chat_templates_ = common_chat_templates_init(model_, chat_template_override);
    if (!chat_templates_) {
        return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;
    }

    return BackendStatus::OK;
}

BackendStatus LlmEngine::InitializeSamplerLocked(const LlmCtxConfig &cc) {
    common_params_sampling sparams;
    const bool is_tool_calling = inference_mode_ == InferenceMode::TOOL_CALLING;

    // Google recommends specific settings for functionGemma tool-calling.
    sparams.temp = is_tool_calling ? 0.0f : cc.temperature;
    sparams.top_k = is_tool_calling ? 1 : cc.top_k;
    sparams.top_p = is_tool_calling ? 1.0f : cc.top_p;
    sparams.min_p = is_tool_calling ? 0.0f : cc.min_p;
    sparams.seed = cc.seed;
    sparams.penalty_last_n = 0;
    sparams.penalty_repeat = 1.0f;
    sparams.no_perf = true;
    sparams.samplers = {
            COMMON_SAMPLER_TYPE_TOP_K,
            COMMON_SAMPLER_TYPE_TOP_P,
            COMMON_SAMPLER_TYPE_MIN_P,
            COMMON_SAMPLER_TYPE_TEMPERATURE,
    };

    sampler_.reset(common_sampler_init(model_, sparams));
    if (!sampler_) {
        return BackendStatus::ERROR_SAMPLER_NOT_INITIALIZED;
    }

    return BackendStatus::OK;
}

void LlmEngine::ApplyGenerationThreadingLocked() {
    if (!ctx_) {
        return;
    }

    if (threadpool_generation_) {
        llama_attach_threadpool(ctx_, threadpool_generation_, threadpool_generation_);
    }

    llama_set_n_threads(ctx_, generation_thread_count_, generation_thread_count_);
}

void LlmEngine::ApplyPrefillThreadingLocked() {
    if (!ctx_) {
        return;
    }

    if (threadpool_generation_ && threadpool_prefill_) {
        llama_attach_threadpool(ctx_, threadpool_generation_, threadpool_prefill_);
    }

    llama_set_n_threads(ctx_, prefill_thread_count_, prefill_thread_count_);
}

BackendStatus LlmEngine::LoadModel(const LlmModelConfig &mc, const LlmCtxConfig &cc) {

    SetState(EngineState::LOADING, BackendStatus::OK);

    BackendStatus status;
    {
        std::lock_guard<std::mutex> lock(engine_mutex_);
        ReleaseResourcesLocked();

        status = InitializeModelAndContextLocked(mc, cc);
        if (status == BackendStatus::OK) {
            status = InitializeBatchLocked(cc);
        }
        if (status == BackendStatus::OK) {
            status = InitializeCpuThreadpoolsLocked();
        }
        if (status == BackendStatus::OK) {
            status = InitializePromptsAndTemplatesLocked(cc);
        }
        if (status == BackendStatus::OK) {
            status = InitializeSamplerLocked(cc);
        }

        if (status == BackendStatus::OK) {
            RefreshCustomStopIds();
            ResetChatLocked();
        } else {
            ReleaseResourcesLocked();
        }
    }

    if (status != BackendStatus::OK) {
        SetState(EngineState::ERROR, status);
    }

    return status;
}

BackendStatus LlmEngine::PrefillSystemPrompt() {
    SetState(EngineState::PREFILLING, BackendStatus::OK);

    BackendStatus status = BackendStatus::OK;
    {
        std::lock_guard<std::mutex> lock(engine_mutex_);
        if (!ctx_) {
            status = BackendStatus::ERROR_NOT_INITIALIZED;
        } else {
            is_background_prefill_ = true;
            ApplyPrefillThreadingLocked();
        }

        if (status == BackendStatus::OK && !PrefillSystemPromptLocked()) {
            status = BackendStatus::ERROR_SYSTEM_PREFILL_FAILED;
        }

        if (ctx_) {
            ApplyGenerationThreadingLocked();
        }
        is_background_prefill_ = false;

        if (status != BackendStatus::OK) {
            ReleaseResourcesLocked();
        }
    }

    if (status == BackendStatus::OK) {
        SetState(EngineState::READY, BackendStatus::OK);
    } else {
        SetState(EngineState::ERROR, status);
    }

    return status;
}

BackendStatus LlmEngine::LoadModelAsync(const LlmModelConfig &mc, const LlmCtxConfig &cc,
                                        StateListener listener) {
    AbortAndJoinLoadThread();

    {
        std::lock_guard<std::mutex> lock(state_mutex_);
        state_listener_ = std::move(listener);
        pending_user_input_.clear();
    }

    SetState(EngineState::LOADING, BackendStatus::OK);

    try {
        load_thread_ = std::make_unique<std::thread>([this, mc = mc, cc = cc]() {
            const BackendStatus load_status = LoadModel(mc, cc);
            if (load_status != BackendStatus::OK) {
                return;
            }

            (void) PrefillSystemPrompt();
        });
    } catch (...) {
        SetState(EngineState::ERROR, BackendStatus::ERROR_BACKEND_INIT_FAILED);
        return BackendStatus::ERROR_BACKEND_INIT_FAILED;
    }

    return BackendStatus::OK;
}

void LlmEngine::UnloadModel() {
    cancel_requested_.store(true);
    AbortAndJoinLoadThread();

    {
        std::lock_guard<std::mutex> lock(engine_mutex_);
        ReleaseResourcesLocked();
    }

    {
        std::lock_guard<std::mutex> lock(state_mutex_);
        pending_user_input_.clear();
        state_listener_ = nullptr;
    }

    SetState(EngineState::UNINITIALIZED, BackendStatus::OK);
}

void LlmEngine::ResetChat() {
    std::lock_guard<std::mutex> lock(engine_mutex_);
    ResetChatLocked();
}

// This clears non-system KV cache while preserving the system prompt.
void LlmEngine::RewindToSystemPrompt() {
    if (!ctx_ || !system_prefilled_ || system_prompt_tokens_ <= 0) {
        ResetChatLocked();
        return;
    }

    if (!llm_engine_internal::KvSeqRemove(ctx_, 0, system_prompt_tokens_, -1)) {
        ResetChatLocked();
        return;
    }

    n_past_ = system_prompt_tokens_;

    if (!chat_msgs_.empty()) {
        common_chat_msg system_msg = chat_msgs_.front();
        chat_msgs_.clear();
        chat_msgs_.push_back(system_msg);
    }
    if (prompt_tokens_.size() > static_cast<size_t>(system_prompt_tokens_)) {
        prompt_tokens_.resize(system_prompt_tokens_);
    }
    ResetUtf8Accumulator();
    cancel_requested_.store(false);

    if (sampler_) {
        common_sampler_reset(sampler_.get());
    }

    ClearDraftLocked();
}

void LlmEngine::ClearDraftLocked() {
    draft_active_ = false;
    draft_start_n_past_ = n_past_;
    draft_input_.clear();
    pending_draft_input_.clear();
    draft_tokens_.clear();
    next_draft_prefill_us_ = 0;
}

bool LlmEngine::RollbackDraftToPositionLocked(const int target_n_past) {
    if (!ctx_) {
        return false;
    }
    if (target_n_past < 0 || target_n_past > n_past_) {
        return false;
    }
    if (target_n_past == n_past_) {
        return true;
    }

    if (!llm_engine_internal::KvSeqRemove(ctx_, 0, target_n_past, -1)) {
        return false;
    }

    n_past_ = target_n_past;
    if (prompt_tokens_.size() > static_cast<size_t>(target_n_past)) {
        prompt_tokens_.resize(static_cast<size_t>(target_n_past));
    }

    return true;
}

bool LlmEngine::BuildDraftTokensLocked(const std::string &draft_input,
                                       std::vector<llama_token> &tokens_out) {
    if (!ctx_) {
        return false;
    }

    const std::string formatted = FormatMessageChunk("user", draft_input, true);
    if (formatted.empty()) {
        tokens_out.clear();
        return true;
    }

    const bool use_chat_template = chat_templates_ != nullptr;
    tokens_out = Tokenize(formatted, use_chat_template, use_chat_template);
    return true;
}

std::vector<llama_token> LlmEngine::Tokenize(const std::string_view text, const bool add_special,
                                             const bool parse_special) const {
    if (!ctx_ || text.empty()) {
        return {};
    }

    const llama_model *model = llama_get_model(ctx_);
    if (!model) {
        return {};
    }

    const llama_vocab *vocab = llama_model_get_vocab(model);
    if (!vocab) {
        return {};
    }

    const size_t max_text_size =
            static_cast<size_t>(std::numeric_limits<int>::max() -
                                2 * static_cast<int>(add_special));
    if (text.size() > max_text_size) {
        // TODO: No runtime errors should be thrown all error handling through BackendStatus
        throw std::runtime_error("Tokenization failed: input text too large");
    }

    int n_tokens = static_cast<int>(text.size()) + 2 * static_cast<int>(add_special);
    std::vector<llama_token> result(static_cast<size_t>(n_tokens));
    n_tokens =
            llama_tokenize(vocab, text.data(), text.size(), result.data(), result.size(),
                           add_special, parse_special);
    if (n_tokens == std::numeric_limits<int32_t>::min()) {
        throw std::runtime_error(
                "Tokenization failed: input text too large, tokenization result exceeds int32_t "
                "limit");
    }
    if (n_tokens < 0) {
        result.resize(static_cast<size_t>(-n_tokens));
        const int check =
                llama_tokenize(vocab, text.data(), text.size(), result.data(), result.size(),
                               add_special, parse_special);
        GGML_ASSERT(check == -n_tokens);
    } else {
        result.resize(static_cast<size_t>(n_tokens));
    }
    return result;
}

std::string
LlmEngine::FormatMessageChunk(const std::string_view role, const std::string_view content,
                              const bool add_assistant) const {
    constexpr std::string_view kRoleSeparator = ": ";
    constexpr std::string_view kAssistantSuffix = "\nassistant: ";

    if (chat_templates_ == nullptr) {
        std::string out;
        const size_t suffix_len = add_assistant ? kAssistantSuffix.size() : 1;
        out.reserve(role.size() + kRoleSeparator.size() + content.size() + suffix_len);
        out.append(role);
        out.append(kRoleSeparator);
        out.append(content);
        if (add_assistant) {
            out.append(kAssistantSuffix);
        } else {
            out.push_back('\n');
        }
        return out;
    }

    if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        common_chat_msg user_msg;
        user_msg.role = "user";
        user_msg.content.assign(content);

        common_chat_templates_inputs inputs;
        inputs.use_jinja = true;
        inputs.messages.reserve(1);
        inputs.messages.push_back(std::move(user_msg));
        inputs.add_generation_prompt = true;
        return common_chat_templates_apply(chat_templates_.get(), inputs).prompt;
    }

    common_chat_msg msg;
    msg.role.assign(role);
    msg.content.assign(content);

    common_chat_templates_inputs inputs;
    inputs.use_jinja = true;
    inputs.messages = chat_msgs_;
    inputs.messages.reserve(inputs.messages.size() + 1);

    std::string formatted_past;
    if (!chat_msgs_.empty()) {
        inputs.add_generation_prompt = false;
        formatted_past = common_chat_templates_apply(chat_templates_.get(), inputs).prompt;
    }

    std::string out;
    if (add_assistant && !formatted_past.empty() && formatted_past.back() == '\n') {
        out.push_back('\n');
    }

    inputs.messages.push_back(msg);
    inputs.add_generation_prompt = add_assistant;
    std::string formatted_new;
    formatted_new = common_chat_templates_apply(chat_templates_.get(), inputs).prompt;

    if (formatted_new.size() >= formatted_past.size()) {
        out.reserve(out.size() + (formatted_new.size() - formatted_past.size()));
        out.append(formatted_new, formatted_past.size(), std::string::npos);
    } else {
        out.reserve(out.size() + formatted_new.size());
        out.append(formatted_new);
    }
    return out;
}

const char *LlmEngine::GetSystemRole() const {
    return inference_mode_ == InferenceMode::TOOL_CALLING ? "developer" : "system";
}

bool LlmEngine::PrefillSystemPromptLocked() {
    if (system_prefilled_) {
        return true;
    }

    if (!system_session_cache_path_.empty() &&
        std::filesystem::exists(system_session_cache_path_)) {
        const int n_ctx = static_cast<int>(llama_n_ctx(ctx_));
        const size_t capacity = static_cast<size_t>(n_ctx) + 1;
        std::vector<llama_token> tmp(capacity);
        size_t n_token_count = 0;
        const bool ok = llama_state_load_file(ctx_, system_session_cache_path_.c_str(),
                                              tmp.data(), capacity, &n_token_count);
        if (ok && n_token_count >= 1) {
            n_past_ = static_cast<int>(tmp[0]);
            system_prompt_tokens_ = n_past_;
            system_prefilled_ = true;
            chat_msgs_.push_back({GetSystemRole(), system_prompt_});
            return true;
        }
    }

    if (system_prompt_.empty()) {
        system_prefilled_ = true;
        system_prompt_tokens_ = n_past_;
        return true;
    }

    std::string formatted;
    if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        common_chat_templates_inputs inputs;
        inputs.use_jinja = true;
        inputs.messages = {{GetSystemRole(), system_prompt_}};
        inputs.tools = prompt_templates::ToolCallingTools();
        inputs.add_generation_prompt = false;
        formatted = common_chat_templates_apply(chat_templates_.get(), inputs).prompt;
    } else {
        formatted = FormatMessageChunk(GetSystemRole(), system_prompt_, false);
    }

    if (formatted.empty()) {
        system_prefilled_ = true;
        system_prompt_tokens_ = n_past_;
        return true;
    }

    const bool use_chat_template = chat_templates_ != nullptr;
    const std::vector<llama_token> tokens = Tokenize(formatted, use_chat_template,
                                                     use_chat_template);
    if (!EnsureContextCapacity(static_cast<int>(tokens.size()))) {
        return false;
    }
    if (!DecodeTokensInBatches(tokens, n_past_, false)) {
        return false;
    }

    chat_msgs_.push_back({GetSystemRole(), system_prompt_});
    system_prompt_tokens_ = n_past_;
    system_prefilled_ = true;

    if (!system_session_cache_path_.empty()) {
        std::vector<llama_token> save_list;
        save_list.push_back(static_cast<llama_token>(n_past_));
        llama_state_save_file(ctx_, system_session_cache_path_.c_str(),
                              save_list.data(), save_list.size());
    }

    return true;
}

bool LlmEngine::EnsureContextCapacity(const int incoming_tokens) {
    if (!ctx_) {
        return false;
    }
    const int n_ctx = static_cast<int>(llama_n_ctx(ctx_));
    if (n_ctx <= 0) {
        return false;
    }
    const int limit = n_ctx - llm_engine_internal::kOverflowHeadroom;
    if (limit <= 0) {
        return false;
    }

    if (incoming_tokens >= limit) {
        return false;
    }

    if (n_past_ + incoming_tokens < limit) {
        return true;
    }

    if (!system_prefilled_ || system_prompt_tokens_ <= 0) {
        return false;
    }

    if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        RewindToSystemPrompt();
        if (!system_prefilled_) {
            return false;
        }
        return n_past_ + incoming_tokens < limit;
    }

    if (chat_msgs_.size() <= 1) {
        RewindToSystemPrompt();
        if (!system_prefilled_) {
            return false;
        }
        return n_past_ + incoming_tokens < limit;
    }

    std::vector<common_chat_msg> history(chat_msgs_.begin() + 1, chat_msgs_.end());
    size_t drop_count = 0;

    while (drop_count <= history.size()) {
        RewindToSystemPrompt();
        if (!system_prefilled_) {
            return false;
        }

        bool overflow = false;
        const bool use_chat_template = chat_templates_ != nullptr;
        for (size_t i = drop_count; i < history.size(); ++i) {
            const common_chat_msg &msg = history[i];
            const std::string formatted = FormatMessageChunk(msg.role, msg.content, false);
            const std::vector<llama_token> msg_tokens = Tokenize(formatted, use_chat_template,
                                                                 use_chat_template);
            if (msg_tokens.empty()) {
                chat_msgs_.push_back(msg);
                continue;
            }

            if (n_past_ + static_cast<int>(msg_tokens.size()) + incoming_tokens >= limit) {
                overflow = true;
                break;
            }

            if (!DecodeTokensInBatches(msg_tokens, n_past_, false)) {
                return false;
            }

            chat_msgs_.push_back(msg);
        }

        if (!overflow && n_past_ + incoming_tokens < limit) {
            return true;
        }

        ++drop_count;
    }

    RewindToSystemPrompt();
    return n_past_ + incoming_tokens < limit;
}

bool
LlmEngine::DecodeTokensInBatches(const std::vector<llama_token> &tokens, const llama_pos start_pos,
                                 const bool compute_last_logit) {
    if (!ctx_ || tokens.empty()) {
        return true;
    }

    const int chunk_size =
            compute_last_logit
            ? llm_engine_internal::ResolveInteractivePromptChunkSize(
                    static_cast<int>(tokens.size()), batch_capacity_)
            : batch_capacity_;

    for (int i = 0; i < static_cast<int>(tokens.size()); i += chunk_size) {
        if (abort_work_.load()) {
            return false;
        }

        const int n_eval = std::min(chunk_size, static_cast<int>(tokens.size()) - i);

        batch_.n_tokens = n_eval;

        for (int j = 0; j < n_eval; j++) {
            const int idx = i + j;

            batch_.token[j] = tokens[idx];
            batch_.pos[j] = start_pos + idx;
            batch_.n_seq_id[j] = 1;
            batch_.seq_id[j][0] = 0;
            batch_.logits[j] = compute_last_logit && (idx == static_cast<int>(tokens.size()) - 1);
        }

        if (llama_decode(ctx_, batch_) != 0) {
            return false;
        }

        if (is_background_prefill_ && i + n_eval < static_cast<int>(tokens.size())) {
            std::this_thread::sleep_for(std::chrono::milliseconds(2));
        }
    }

    if (inference_mode_ == InferenceMode::CHAT) {
        prompt_tokens_.insert(prompt_tokens_.end(), tokens.begin(), tokens.end());
    }
    n_past_ = start_pos + static_cast<int>(tokens.size());
    return true;
}

void LlmEngine::RefreshCustomStopIds() {
    custom_stop_ids_.clear();
    if (!ctx_ || inference_mode_ != InferenceMode::TOOL_CALLING) {
        return;
    }

    custom_stop_ids_.reserve(llm_engine_internal::kFunctionGemmaStopTokens.size());
    auto add_unique = [this](const llama_token token) {
        if (token == LLAMA_TOKEN_NULL) {
            return;
        }
        custom_stop_ids_.insert(token);
    };

    for (const char *stop_text: llm_engine_internal::kFunctionGemmaStopTokens) {
        const std::vector<llama_token> tokens = Tokenize(stop_text, false, true);
        if (tokens.size() == 1) {
            add_unique(tokens[0]);
        }
    }
}

bool LlmEngine::IsCustomStopToken(const llama_token token) const {
    return custom_stop_ids_.count(token) > 0;
}

bool LlmEngine::IsStopToken(const struct llama_vocab *vocab, const llama_token token) const {
    return (vocab && llama_vocab_is_eog(vocab, token)) || IsCustomStopToken(token);
}

void LlmEngine::ResetUtf8Accumulator() {
    if (utf8_cache_.capacity() < 32) {
        utf8_cache_.reserve(32);
    }
    utf8_cache_.clear();
    utf8_expected_continuations_ = 0;
}

bool LlmEngine::ConsumeUtf8Bytes(const char *bytes, const size_t len) {
    if (!bytes || len == 0) {
        return true;
    }

    const auto *data = reinterpret_cast<const unsigned char *>(bytes);
    for (size_t i = 0; i < len; ++i) {
        const unsigned char b = data[i];
        if (utf8_expected_continuations_ > 0) {
            if ((b & 0xC0) != 0x80) {
                return false;
            }
            utf8_expected_continuations_--;
            continue;
        }

        if ((b & 0x80) == 0x00) {
            continue;
        }
        if ((b & 0xE0) == 0xC0) {
            utf8_expected_continuations_ = 1;
            continue;
        }
        if ((b & 0xF0) == 0xE0) {
            utf8_expected_continuations_ = 2;
            continue;
        }
        if ((b & 0xF8) == 0xF0) {
            utf8_expected_continuations_ = 3;
            continue;
        }

        return false;
    }

    return true;
}

void LlmEngine::AppendPieceAndEmitIfValid(const std::string_view piece, std::string &response_text,
                                          const std::function<void(
                                                  const std::string &)> &callback) {
    if (piece.empty()) {
        return;
    }

    llm_engine_internal::ReserveForAppend(utf8_cache_, piece.size(), 64);
    utf8_cache_.append(piece);
    if (!ConsumeUtf8Bytes(piece.data(), piece.size())) {
        ResetUtf8Accumulator();
        return;
    }

    if (utf8_expected_continuations_ == 0 && !utf8_cache_.empty()) {
        llm_engine_internal::ReserveForAppend(response_text, utf8_cache_.size(), 256);
        callback(utf8_cache_);
        response_text.append(utf8_cache_);
        utf8_cache_.clear();
    }
}

void LlmEngine::FlushUtf8Accumulator(std::string &response_text,
                                     const std::function<void(const std::string &)> &callback) {
    if (!utf8_cache_.empty() && utf8_expected_continuations_ == 0) {
        llm_engine_internal::ReserveForAppend(response_text, utf8_cache_.size(), 256);
        callback(utf8_cache_);
        response_text.append(utf8_cache_);
    }
    ResetUtf8Accumulator();
}

BackendStatus LlmEngine::PrefillDraft(const std::string &draft_input) {
    std::lock_guard<std::mutex> lock(engine_mutex_);
    if (!draft_prefill_enabled_) {
        if (draft_active_ || !pending_draft_input_.empty()) {
            ClearDraftLocked();
        }
        return BackendStatus::OK;
    }
    return PrefillDraftLocked(draft_input, true);
}

BackendStatus
LlmEngine::PrefillDraftLocked(const std::string &draft_input, const bool allow_debounce) {
    if (!ctx_) {
        return BackendStatus::ERROR_NOT_INITIALIZED;
    }
    if (!is_ready_.load() || !system_prefilled_) {
        return BackendStatus::ERROR_BUSY;
    }

    if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        const bool anchored_to_system =
                draft_active_ && draft_start_n_past_ == system_prompt_tokens_;
        if (!anchored_to_system) {
            RewindToSystemPrompt();
        }
    }

    ApplyGenerationThreadingLocked();

    std::string effective_draft_input = draft_input;
    if (!allow_debounce) {
        pending_draft_input_.clear();
        next_draft_prefill_us_ = 0;
    } else if (!effective_draft_input.empty()) {
        const int64_t now_us = ggml_time_us();
        if (now_us < next_draft_prefill_us_) {
            pending_draft_input_ = std::move(effective_draft_input);
            return BackendStatus::OK;
        }
        if (!pending_draft_input_.empty()) {
            effective_draft_input = std::move(pending_draft_input_);
            pending_draft_input_.clear();
        }
    }

    if (effective_draft_input.empty()) {
        if (draft_active_ && !RollbackDraftToPositionLocked(draft_start_n_past_)) {
            ClearDraftLocked();
            return BackendStatus::ERROR_PREFILL_FAILED;
        }
        ClearDraftLocked();
        return BackendStatus::OK;
    }

    if (draft_active_ && draft_input_ == effective_draft_input) {
        return BackendStatus::OK;
    }

    std::vector<llama_token> new_tokens;
    if (!BuildDraftTokensLocked(effective_draft_input, new_tokens)) {
        ClearDraftLocked();
        return BackendStatus::ERROR_PREFILL_FAILED;
    }
    if (new_tokens.empty()) {
        if (draft_active_ && !RollbackDraftToPositionLocked(draft_start_n_past_)) {
            ClearDraftLocked();
            return BackendStatus::ERROR_PREFILL_FAILED;
        }
        ClearDraftLocked();
        return BackendStatus::OK;
    }

    const int n_ctx = static_cast<int>(llama_n_ctx(ctx_));
    const int limit = n_ctx - llm_engine_internal::kOverflowHeadroom;

    int base_n_past = n_past_;
    int decode_from_index = 0;

    if (draft_active_) {
        base_n_past = draft_start_n_past_;
        decode_from_index = utils::ComputeCommonPrefixLength(draft_tokens_, new_tokens);

        if (decode_from_index >= static_cast<int>(new_tokens.size())) {
            decode_from_index = static_cast<int>(new_tokens.size()) - 1;
        }

        const int rollback_pos = base_n_past + decode_from_index;
        if (!RollbackDraftToPositionLocked(rollback_pos)) {
            ClearDraftLocked();
            return BackendStatus::ERROR_PREFILL_FAILED;
        }
    } else {
        draft_start_n_past_ = n_past_;
        base_n_past = draft_start_n_past_;
    }

    if (limit <= 0 || base_n_past + static_cast<int>(new_tokens.size()) >= limit) {
        if (!RollbackDraftToPositionLocked(base_n_past)) {
            ClearDraftLocked();
            return BackendStatus::ERROR_PREFILL_FAILED;
        }
        ClearDraftLocked();
        return BackendStatus::OK;
    }

    const auto suffix_begin = new_tokens.begin() + decode_from_index;
    const std::vector<llama_token> suffix_tokens(suffix_begin, new_tokens.end());
    if (!suffix_tokens.empty() && !DecodeTokensInBatches(suffix_tokens, n_past_, true)) {
        if (!RollbackDraftToPositionLocked(base_n_past)) {
            ClearDraftLocked();
            return BackendStatus::ERROR_PREFILL_FAILED;
        }
        ClearDraftLocked();
        return BackendStatus::ERROR_PREFILL_FAILED;
    }

    draft_active_ = true;
    draft_start_n_past_ = base_n_past;
    draft_input_ = effective_draft_input;
    draft_tokens_ = std::move(new_tokens);
    if (allow_debounce) {
        next_draft_prefill_us_ = ggml_time_us() + llm_engine_internal::kDraftPrefillDebounceUs;
    }

    return BackendStatus::OK;
}

BackendStatus
LlmEngine::WaitUntilReadyForChat(const std::string &user_input, std::string &effective_input) {
    effective_input = user_input;

    std::unique_lock<std::mutex> state_lock(state_mutex_);

    if (state_ == EngineState::UNINITIALIZED) {
        return BackendStatus::ERROR_NOT_INITIALIZED;
    }
    if (state_ == EngineState::ERROR) {
        return last_status_;
    }

    if (!is_ready_.load()) {
        pending_user_input_ = user_input;
        if (state_ == EngineState::LOADING || state_ == EngineState::PREFILLING) {
            state_cv_.wait(state_lock, [this]() {
                return state_ == EngineState::READY || state_ == EngineState::ERROR ||
                       state_ == EngineState::UNINITIALIZED;
            });
        } else {
            return BackendStatus::ERROR_BUSY;
        }
    }

    if (state_ == EngineState::ERROR) {
        return last_status_;
    }
    if (state_ == EngineState::UNINITIALIZED) {
        return BackendStatus::ERROR_NOT_INITIALIZED;
    }
    if (state_ != EngineState::READY || !is_ready_.load()) {
        return BackendStatus::ERROR_BUSY;
    }

    if (!pending_user_input_.empty()) {
        effective_input = pending_user_input_;
        pending_user_input_.clear();
    }

    return BackendStatus::OK;
}

BackendStatus
LlmEngine::Chat(const std::string &user_input, std::function<void(const std::string &)> callback) {
    if (!callback) {
        callback = [](const std::string &) {};
    }

    cancel_requested_.store(false);

    std::string effective_input;
    const BackendStatus readiness_status = WaitUntilReadyForChat(user_input, effective_input);
    if (readiness_status != BackendStatus::OK) {
        return readiness_status;
    }

    std::lock_guard<std::mutex> lock(engine_mutex_);

    if (!ctx_) {
        return BackendStatus::ERROR_NOT_INITIALIZED;
    }

    if (!system_prefilled_) {
        return BackendStatus::ERROR_BUSY;
    }

    ApplyGenerationThreadingLocked();

    BackendStatus draft_status = BackendStatus::OK;
    if (draft_prefill_enabled_) {
        draft_status = PrefillDraftLocked(effective_input, false);
        if (draft_status != BackendStatus::OK && draft_status != BackendStatus::ERROR_BUSY) {
            return draft_status;
        }
    }

    const bool used_prefilled_draft =
            draft_prefill_enabled_ && draft_status == BackendStatus::OK && draft_active_ &&
            !draft_tokens_.empty();

    if (!used_prefilled_draft) {
        const std::string formatted = FormatMessageChunk("user", effective_input, true);
        const bool use_chat_template = chat_templates_ != nullptr;
        const std::vector<llama_token> tokens = Tokenize(formatted, use_chat_template,
                                                         use_chat_template);

        if (tokens.empty()) {
            return BackendStatus::ERROR_PREFILL_FAILED;
        }

        if (!EnsureContextCapacity(static_cast<int>(tokens.size()))) {
            return BackendStatus::ERROR_CONTEXT_OVERFLOW;
        }

        if (!DecodeTokensInBatches(tokens, n_past_, true)) {
            return BackendStatus::ERROR_PREFILL_FAILED;
        }
    }

    ClearDraftLocked();

    chat_msgs_.push_back({"user", effective_input});

    if (!sampler_) {
        return BackendStatus::ERROR_SAMPLER_NOT_INITIALIZED;
    }

    std::string response_text;
    ResetUtf8Accumulator();
    int generated_tokens = 0;
    const int64_t t_generation_start_us = ggml_time_us();
    const struct llama_vocab *vocab = llama_model_get_vocab(model_);
    const int n_ctx = static_cast<int>(llama_n_ctx(ctx_));
    const int context_budget = std::max(0,
                                        n_ctx - llm_engine_internal::kOverflowHeadroom - n_past_);
    const int generation_budget =
            max_gen_tokens_ > 0 ? std::min(max_gen_tokens_, context_budget) : context_budget;
    if (generation_budget <= 0) {
        return BackendStatus::ERROR_CONTEXT_OVERFLOW;
    }
    response_text.reserve(static_cast<size_t>(std::max(128, generation_budget * 8)));
    if (inference_mode_ == InferenceMode::CHAT) {
        prompt_tokens_.reserve(prompt_tokens_.size() + static_cast<size_t>(generation_budget));
    }

    for (int i = 0; i < generation_budget; i++) {
        if (cancel_requested_.load()) {
            return BackendStatus::ERROR_CANCELLED;
        }

        const llama_token token = common_sampler_sample(sampler_.get(), ctx_, -1);
        common_sampler_accept(sampler_.get(), token, true);

        if (IsStopToken(vocab, token)) {
            if (inference_mode_ == InferenceMode::TOOL_CALLING) {
                AppendPieceAndEmitIfValid(common_token_to_piece(ctx_, token, true), response_text,
                                          callback);
            }
            break;
        }

        common_batch_clear(batch_);
        common_batch_add(batch_, token, n_past_, {0}, true);
        if (llama_decode(ctx_, batch_) != 0) {
            return BackendStatus::ERROR_GENERATION_FAILED;
        }

        if (inference_mode_ == InferenceMode::CHAT) {
            prompt_tokens_.push_back(token);
        }
        n_past_++;
        generated_tokens++;

        AppendPieceAndEmitIfValid(common_token_to_piece(ctx_, token, true), response_text,
                                  callback);
    }

    FlushUtf8Accumulator(response_text, callback);

    chat_msgs_.push_back({"assistant", std::move(response_text)});

    const int64_t t_end_us = ggml_time_us();
    const double generation_s = static_cast<double>(t_end_us - t_generation_start_us) / 1e6;
    const double tps =
            (generated_tokens > 0 && generation_s > 0.0) ? static_cast<double>(generated_tokens) /
                                                           generation_s : 0.0;

    char perf_buf[64];
    std::snprintf(perf_buf, sizeof(perf_buf), "\n\n[perf] %.2f tok/s\n", tps);
    callback(perf_buf);

    return BackendStatus::OK;
}

bool LlmEngine::IsLoaded() const {
    std::lock_guard<std::mutex> lock(engine_mutex_);
    return ctx_ != nullptr;
}

bool LlmEngine::IsReady() const {
    return is_ready_.load();
}

EngineState LlmEngine::GetState() const {
    std::lock_guard<std::mutex> lock(state_mutex_);
    return state_;
}

void LlmEngine::RequestCancel() {
    cancel_requested_.store(true);
}

BackendStatus LlmEngine::SaveSession(const std::string &path) {
    std::lock_guard<std::mutex> lock(engine_mutex_);
    if (!ctx_) {
        return BackendStatus::ERROR_NOT_INITIALIZED;
    }
    std::vector<llama_token> save_list;
    save_list.reserve(1 + prompt_tokens_.size());
    save_list.push_back(static_cast<llama_token>(n_past_));
    save_list.insert(save_list.end(), prompt_tokens_.begin(), prompt_tokens_.end());
    const bool ok = llama_state_save_file(ctx_, path.c_str(), save_list.data(),
                                          save_list.size());
    return ok ? BackendStatus::OK : BackendStatus::ERROR_SAVE_SESSION_FAILED;
}

BackendStatus LlmEngine::LoadSession(const std::string &path) {
    std::lock_guard<std::mutex> lock(engine_mutex_);
    if (!ctx_) {
        return BackendStatus::ERROR_NOT_INITIALIZED;
    }
    const int n_ctx = static_cast<int>(llama_n_ctx(ctx_));
    const size_t capacity = static_cast<size_t>(n_ctx) + 1;
    prompt_tokens_.resize(capacity);
    size_t n_token_count = 0;
    const bool ok = llama_state_load_file(ctx_, path.c_str(), prompt_tokens_.data(),
                                          capacity,
                                          &n_token_count);
    if (!ok || n_token_count < 1) {
        prompt_tokens_.clear();
        return BackendStatus::ERROR_LOAD_SESSION_FAILED;
    }
    n_past_ = static_cast<int>(prompt_tokens_[0]);
    prompt_tokens_.erase(prompt_tokens_.begin());
    prompt_tokens_.resize(n_token_count - 1);
    return BackendStatus::OK;
}
