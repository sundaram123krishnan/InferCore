cmake_minimum_required(VERSION 3.22.1)

project("infercore")

set(CMAKE_C_STANDARD 11)

set(GGML_NNAPI ON CACHE BOOL "Enable NNAPI" FORCE)

set(LLAMA_DIR ${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp)

set(LLAMA_BUILD_COMMON ON CACHE BOOL "Build common lib" FORCE)

set(BUILD_SHARED_LIBS OFF CACHE BOOL "Build static" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_MTMD ON CACHE BOOL "Build the mtmd multimodal library" FORCE)
set(MTMD_VIDEO OFF CACHE BOOL "Disable video support in mtmd (no ffmpeg on-device)" FORCE)

add_subdirectory(${LLAMA_DIR} llama_build)

set(TEMPLATE_DIR ${CMAKE_CURRENT_SOURCE_DIR}/templates)
file(READ ${TEMPLATE_DIR}/function_gemma_tool_calling.jinja FUNCTION_GEMMA_TEMPLATE)
file(READ ${TEMPLATE_DIR}/qwen35_chat.jinja QWEN35_TEMPLATE)
configure_file(
        ${TEMPLATE_DIR}/embedded_templates.h.in
        ${CMAKE_CURRENT_BINARY_DIR}/generated/embedded_templates.h
        @ONLY
)

add_library(infercore SHARED
        native-lib.cpp
        core/llm_engine.cpp
        core/embedding_engine.cpp
        core/jni/embedding_registry.cpp
        core/chat_templates.cpp
        core/tools.cpp
        core/stream_router.cpp
        core/decode_profile.cpp
        core/threadpools.cpp
        core/kv_cache.cpp
        core/engine_config.cpp
        core/model_family.cpp
        core/utils/token_utils.cpp
        core/utils/string_utils.cpp
        core/utils/file_utils.cpp
        core/utils/engine_state_utils.cpp
        core/android_cpu_affinity.cpp
        core/jni/engine_registry.cpp
        core/jni/jni_callbacks.cpp
)

target_compile_features(infercore PRIVATE cxx_std_26)

target_include_directories(infercore PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}
        ${CMAKE_CURRENT_BINARY_DIR}/generated
        ${LLAMA_DIR}/include
        ${LLAMA_DIR}/common
        ${LLAMA_DIR}/vendor
        ${LLAMA_DIR}
        ${LLAMA_DIR}/tools/mtmd
)

target_link_libraries(infercore
        PRIVATE
        llama
        llama-common
        mtmd
        ggml
        android
        log
        neuralnetworks
)
