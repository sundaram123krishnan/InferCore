cmake_minimum_required(VERSION 3.22.1)

project("infercore")

set(LLAMA_DIR ${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp)

set(GGML_VULKAN ON CACHE BOOL "Enable Vulkan" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "Build static" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)

include_directories(${CMAKE_CURRENT_SOURCE_DIR}/vulkan-headers/include)

add_subdirectory(${LLAMA_DIR} llama_build)


set(SD_DIR ${CMAKE_CURRENT_SOURCE_DIR}/stable-diffusion.cpp)

set(SD_VULKAN ON CACHE BOOL "Enable SD Vulkan" FORCE)
set(SD_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(SD_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(SD_BUILD_SHARED_LIBS OFF CACHE BOOL "Build static" FORCE)

# Use the same ggml build directory (for both llama.cpp and sd.cpp)
add_subdirectory(${SD_DIR} sd_build)


add_library(infercore SHARED
        native-lib.cpp
        core/llm_engine.cpp
        core/sd_engine.cpp
        core/backend_status.h
        core/llm/tokenizer.cpp
        core/llm/tokenizer.h
        core/llm/sampler.cpp
        core/llm/sampler.h
        core/llm/llm_session.cpp
        core/llm/llm_session.h
)


include_directories(${LLAMA_DIR}/include)
include_directories(${SD_DIR})

target_link_libraries(infercore
        PRIVATE
        llama
        stable-diffusion
        ggml
        android
        log
)