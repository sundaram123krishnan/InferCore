## OpenCL Setup (Android NDK)

This project is configured to build `llama.cpp` with `GGML_OPENCL=ON` and `GGML_VULKAN=OFF`.

### 1) Initialize OpenCL dependencies

```bash
git submodule update --init --recursive \
  native/src/main/cpp/opencl-headers \
  native/src/main/cpp/opencl-icd-loader
```

Expected paths:

- `native/src/main/cpp/opencl-headers/CL/cl.h`
- `native/src/main/cpp/opencl-icd-loader/CMakeLists.txt`

### 2) Build app

```bash
./gradlew clean :app:installDebug
```

The native CMake now builds Khronos `OpenCL-ICD-Loader` in-tree and pre-seeds
`FindOpenCL`, so no manual `libOpenCL.so` copy into NDK sysroot is required.
