cmake_minimum_required(VERSION 3.22.1)

project("infercore")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_C_STANDARD 11)

include_directories(${CMAKE_CURRENT_SOURCE_DIR}/vulkan-headers/include)

set(GGML_VULKAN ON CACHE BOOL "Enable Vulkan" FORCE)
set(GGML_NNAPI ON CACHE BOOL "Enable NNAPI" FORCE)
set(LLAMA_DIR ${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp)

set(LLAMA_BUILD_COMMON ON CACHE BOOL "Build common lib" FORCE)

set(BUILD_SHARED_LIBS OFF CACHE BOOL "Build static" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)

add_subdirectory(${LLAMA_DIR} llama_build)

set(SD_DIR ${CMAKE_CURRENT_SOURCE_DIR}/stable-diffusion.cpp)
set(SD_VULKAN ON CACHE BOOL "Enable SD Vulkan" FORCE)
set(SD_BUILD_SHARED_LIBS OFF CACHE BOOL "Build static" FORCE)
set(SD_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(SD_BUILD_TESTS OFF CACHE BOOL "" FORCE)

add_subdirectory(${SD_DIR} sd_build)

add_library(infercore SHARED
        native-lib.cpp
        core/llm_engine.cpp
        core/llm_engine_internal.cpp
        core/token_utils.cpp
        core/android_cpu_affinity.cpp
        core/prompt_templates.cpp
        core/sd_engine.cpp
        core/prompt_templates.cpp
)

target_include_directories(infercore PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}
        ${LLAMA_DIR}/include
        ${LLAMA_DIR}/common
        ${LLAMA_DIR}
        ${SD_DIR}
        ${CMAKE_CURRENT_SOURCE_DIR}/vulkan-headers/include
)

target_link_libraries(infercore
        PRIVATE
        llama
        common
        stable-diffusion
        ggml
        android
        log
        neuralnetworks
)
