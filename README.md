# InferCore

On-device LLM inference for Android. InferCore runs chat, vision, and document retrieval (RAG)
entirely on the phone, with no server and no network needed after the model download. It uses
[`llama.cpp`](https://github.com/ggml-org/llama.cpp), compiled into a native `libinfercore.so` and
called through JNI from a Jetpack Compose app.

## Features

- **Streaming text chat** with any GGUF model from Hugging Face: reasoning traces (`<think>…`) are
  routed to their own view, and tokens are batched so the UI recomposes less often.
- **Tool calling.** The model can trigger device actions (open apps, Android intents) and a
  `search_documents` tool, with a round-trip loop capped at 5 tool rounds.
- **Vision.** Image understanding through `mtmd` (a ViT projector plus the LLM). An `mmproj` sidecar
  is downloaded automatically, and image-token caps took a vision turn from about 4.8 min to about 48 s.
- **On-device RAG.** Attach a `.txt`, `.md`, or `.pdf` file and it is chunked, embedded with
  EmbeddingGemma-300M, and indexed locally. The chat model decides for itself when to search the
  library, and answers cite their sources as `[n]`.
- **Model management.** Search the Hugging Face catalog, download models in a resumable foreground
  service, and manage installed models and the document library.

### Performance work

- **Speculative draft prefill.** The prompt is prefilled into the KV cache while you type, so most
  prompt processing is done before you press send.
- **Separate prefill, generation, and vision thread pools**, pinned to the big cores (ranked by max
  frequency).
- **Transactional KV cache.** Cancelled or failed turns roll back cleanly, and tool-call turns can be
  discarded on models that support rewinding the cache.
- **Session snapshots**, so a fixed system prompt isn't prefilled again on every cold start.
- **Armv9.2 codegen** (`dotprod`, `i8mm`, `fp16`, SVE2, SME) with KleidiAI microkernels and weight
  repacking. Everything runs on the CPU; there is no GPU offload.

## Requirements

- An **arm64-v8a** Android device running Android 8.1 (API 27) or later. The native library is compiled
  with `-march=armv9.2-a+…+sme`, so it targets recent Armv9 cores. Older CPUs may not run it.
- JDK 21, the Android SDK (compileSdk 37), the NDK, and CMake 4.3.3.

## Building

```bash
git clone --recurse-submodules https://github.com/sundaram123krishnan/Infercore.git
cd Infercore
# if you cloned without --recurse-submodules:
git submodule update --init --recursive

./gradlew :app:assembleDebug        # debug APK (what CI builds)
./gradlew :app:assembleRelease      # release APK
./gradlew :native:externalNativeBuildDebug   # just libinfercore.so
```

If Gradle can't find CMake, point it at one in `local.properties`:

```properties
cmake.dir=/path/to/sdk/cmake/4.3.3
```

### Formatting

CI checks the C++ sources with clang-format (the `llama.cpp` submodule is excluded):

```bash
clang-format --dry-run --Werror $(find native/src/main/cpp \
  -path native/src/main/cpp/llama.cpp -prune -o \( -name '*.cpp' -o -name '*.h' \) -print)
```

Remove `--dry-run --Werror` to apply the fixes.

## Project structure

```
app       Compose UI, Hilt modules, tools (intents + search_documents), RAG model manager
data      Hugging Face catalog, downloads, model storage, the whole RAG data layer
services  Foreground download service and notifications
native    JNI bridge + C++ engine (chat/vision engine and embedding engine)
domain    Pure-Kotlin contracts, models, and use cases (no Android dependencies)
core      Cross-cutting abstractions (dispatchers, logging)
```

Dependencies point inward: `app → data/native/core/domain`, `data → services/core/domain`,
`native → core/domain`, `services → domain`.

The C++ engine lives in `native/src/main/cpp/`. `native-lib.cpp` holds all the JNI glue, and
`core/` contains the engine itself: the model lifecycle, KV-cache transactions, chat templates, tool
parsing, stream routing, thread pools, and the embedding engine.

## On-device RAG (research project)

RAG is the subject of a final-year research project. The pipeline:

1. **Ingest:** hash and deduplicate, extract text (PDFBox for PDFs), chunk on headings into
   ~300-token windows with 50-token overlap, embed in batches, and write per-document files under
   `filesDir/rag/`.
2. **Retrieve:** a brute-force hybrid search (cosine similarity plus BM25, each min-max normalised,
   fused as `0.6·dense + 0.4·lexical`) returns the top 4 chunks.
3. **Refine:** Selective Content Reduction picks the best 3-sentence window in each chunk, which
   reranks the chunks and trims prompt tokens without a second model.
4. **Cache:** an LRU retrieval cache with exact and near-duplicate (cosine ≥ 0.96) query hits.

The research contributions are **C1, tool-gated retrieval** (the chat model's own function calling
decides when to retrieve, instead of retrieving on every turn) and **C2, context-state reuse**
(the retrieval cache, plus a characterisation of KV-cache splicing on phones). Every ablation is a
single `RagSettings` config swap.

## Documentation

| Doc | Contents |
|---|---|
| [`CLAUDE.md`](CLAUDE.md) | Detailed architecture and code map |
| [`RAG_PLAN.md`](RAG_PLAN.md) | RAG design, literature sweep, evaluation plan |
| [`RAG_RESEARCH.md`](RAG_RESEARCH.md) | Research writeup: contributions, papers, architecture |
| [`VISION_PERFORMANCE.md`](VISION_PERFORMANCE.md) | Vision pipeline and the profiling and bottleneck hunt |

## Status

- There are no automated tests yet. CI runs only the clang-format check and `assembleDebug`, and
  native correctness is verified by hand on a device.
- Known RAG gaps: the chat model doesn't see a list of the documents in the library, ingest isn't
  backed by WorkManager yet, and the energy/latency evaluation harness hasn't been built.
- There is no `LICENSE` file yet. Note that `llama.cpp` (MIT) and PdfBox-Android (Apache-2.0) require
  attribution when you redistribute the app.
