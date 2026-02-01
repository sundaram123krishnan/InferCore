# Copilot instructions for InferCore

## Big picture
- Single Android app module in `app/` with a Jetpack Compose UI (`MainActivity.kt`, `ui/app/AppNavHost.kt`).
- App uses Hilt for DI (`di/AppModule.kt`) and `ViewModel` + `StateFlow` UI state (`ui/chat/ChatViewModel.kt`, `ui/model/ModelViewModel.kt`).
- Inference path: `ChatViewModel`/`ModelViewModel` → `InferenceManager` → `InferenceEngine` (JNI) → `native-lib.cpp` → C++ engines (`core/llm_engine.*`, `core/sd_engine.*`).
- Native deps are vendored under `app/src/main/cpp/` (`llama.cpp`, `stable-diffusion.cpp`, `vulkan-headers`) and wired in `app/src/main/cpp/CMakeLists.txt`.

## Architecture & data flow
- `InferenceManager` owns load/generate/unload and readiness; UI consumes `EngineResult`/`InferenceError` (`inference/EngineResult.kt`, `inference/InferenceError.kt`).
- `BackendType` IDs must match native IDs (`LLAMA=0`, `SD=1`); currently only `backendId == 0` is wired in `native-lib.cpp`.
- Chat streaming is token-based: `InferenceManager.generate()` calls into JNI and `ChatViewModel` appends tokens to the last assistant message; tokens prefixed with `"[Error"` are treated as error text.
- Model discovery uses Hugging Face REST: `HuggingFaceCatalog` builds `https://huggingface.co/api/models?search=...` and parses JSON via `org.json`.
- Downloads are currently disabled by default: `AppModule` binds `ModelDownloader.Noop` (see `model/ModelDownloader.kt`).

## Project conventions
- UI state is immutable data classes (`ChatUiState`, `ModelUiState`) updated via `StateFlow.update` in view models.
- Long-running work uses `DispatcherProvider` (`core/DispatcherProvider.kt`) to keep IO/Main dispatchers swappable.
- Native status codes map to `BackendStatus` (`inference/status/BackendStatus.kt`); JNI functions should return these codes.

## Native/C++ workflow notes
- CMake builds static llama.cpp + stable-diffusion.cpp, then links into the `infercore` shared lib; add new native sources in `app/src/main/cpp/CMakeLists.txt`.
- JNI entry points live in `app/src/main/cpp/native-lib.cpp` and must mirror `InferenceEngine` external methods.

## Build & test
- Use the Gradle wrapper and the `:app` module; external native build uses CMake 3.22.1 and NDK `arm64-v8a` only (`app/build.gradle.kts`).
- Common tasks: assemble/debug `:app:assembleDebug`, unit tests `:app:testDebugUnitTest` (if configured).
- Compose + Material3 versions are managed via `gradle/libs.versions.toml` (Compose BOM pinned in `app/build.gradle.kts`).
