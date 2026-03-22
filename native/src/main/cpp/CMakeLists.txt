cmake_minimum_required(VERSION 3.22.1)

project("infercore")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_C_STANDARD 11)

set(GGML_VULKAN OFF CACHE BOOL "Disable Vulkan for OpenCL test" FORCE)
set(GGML_OPENCL ON CACHE BOOL "Enable OpenCL" FORCE)
set(GGML_NNAPI ON CACHE BOOL "Enable NNAPI" FORCE)

if (GGML_OPENCL)
    set(OPENCL_HEADERS_DIR "${CMAKE_CURRENT_SOURCE_DIR}/opencl-headers")
    set(OPENCL_ICD_LOADER_DIR "${CMAKE_CURRENT_SOURCE_DIR}/opencl-icd-loader")

    if (NOT EXISTS "${OPENCL_HEADERS_DIR}/CL/cl.h")
        message(FATAL_ERROR
                "GGML_OPENCL=ON but OpenCL headers are missing. "
                "Expected: ${OPENCL_HEADERS_DIR}/CL/cl.h")
    endif ()

    if (NOT EXISTS "${OPENCL_ICD_LOADER_DIR}/CMakeLists.txt")
        message(FATAL_ERROR
                "GGML_OPENCL=ON but OpenCL ICD loader is missing. "
                "Initialize submodule at: ${OPENCL_ICD_LOADER_DIR}")
    endif ()

    # Build the Khronos ICD loader in-tree so Android builds do not rely on NDK shipping libOpenCL.so.
    set(OPENCL_ICD_LOADER_HEADERS_DIR "${OPENCL_HEADERS_DIR}" CACHE PATH "Path to OpenCL headers" FORCE)
    set(OPENCL_ICD_LOADER_BUILD_TESTING OFF CACHE BOOL "Disable OpenCL ICD loader tests" FORCE)
    set(ENABLE_OPENCL_LAYERINFO OFF CACHE BOOL "Disable OpenCL layer tool" FORCE)
    set(OPENCL_ICD_LOADER_BUILD_SHARED_LIBS OFF CACHE BOOL "Use static ICD loader for Android AAR" FORCE)
    add_subdirectory("${OPENCL_ICD_LOADER_DIR}" opencl_icd_loader_build EXCLUDE_FROM_ALL)

    # Pre-seed FindOpenCL (used by ggml-opencl) with in-tree loader + headers.
    set(OpenCL_LIBRARY OpenCL CACHE STRING "OpenCL ICD loader target" FORCE)
    set(OpenCL_LIBRARIES OpenCL CACHE STRING "OpenCL ICD loader target" FORCE)
    set(OpenCL_INCLUDE_DIR "${OPENCL_HEADERS_DIR}" CACHE PATH "OpenCL include dir" FORCE)
    set(OpenCL_INCLUDE_DIRS "${OPENCL_HEADERS_DIR}" CACHE PATH "OpenCL include dirs" FORCE)
endif ()

set(LLAMA_DIR ${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp)

set(LLAMA_BUILD_COMMON ON CACHE BOOL "Build common lib" FORCE)

set(BUILD_SHARED_LIBS OFF CACHE BOOL "Build static" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)

add_subdirectory(${LLAMA_DIR} llama_build)

add_library(infercore SHARED
        native-lib.cpp
        core/llm_engine.cpp
        core/llm_engine_internal.cpp
        core/token_utils.cpp
        core/android_cpu_affinity.cpp
        core/prompt_templates.cpp
        core/prompt_templates.cpp
)

target_include_directories(infercore PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}
        ${LLAMA_DIR}/include
        ${LLAMA_DIR}/common
        ${LLAMA_DIR}
)

target_link_libraries(infercore
        PRIVATE
        llama
        common
        ggml
        android
        log
        neuralnetworks
)
