# InferCore

**Run an LLM on your Android phone. No server, no account, and no internet once the model is downloaded.**

InferCore is an Android app for chatting with language models that live entirely on your device. It can
look at images, open things on your phone when you ask, and search documents you give it. Under the hood
it's [`llama.cpp`](https://github.com/ggml-org/llama.cpp) compiled into a native library, with a Jetpack
Compose app on top.

It's also a final-year research project, so this README reports what we measured, including the parts
that didn't work.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/chat.png" width="250" alt="Chat screen with the model's reasoning shown in a collapsible Thinking panel"></td>
    <td align="center"><img src="docs/screenshots/vision.png" width="250" alt="The model identifying a lion in an attached photo"></td>
    <td align="center"><img src="docs/screenshots/toolcall.png" width="250" alt="The model calling a tool that opens Bluetooth settings"></td>
  </tr>
  <tr>
    <td align="center"><b>Chat</b>, with visible reasoning</td>
    <td align="center"><b>Vision</b>: ask about a photo</td>
    <td align="center"><b>Tools</b>: the model acts on the phone</td>
  </tr>
</table>

## What it does

- **Chat** with GGUF models from Hugging Face. Replies stream in as they're generated, and reasoning
  goes into its own collapsible panel.
- **Understand images.** Attach a photo and ask about it. If a model has a vision projector (`mmproj`),
  the app downloads it along with the model.
- **Use tools.** The model can open Wi-Fi, Bluetooth, or display settings, open a URL, or pre-fill the
  dialer. You choose which tools it gets.
- **Search your documents.** Attach a `.txt`, `.md`, or `.pdf` and it's indexed on the phone. The model
  can then search it and cite passages as `[n]`. Small models struggle with this; see
  [the benchmarks](#can-a-small-model-decide-when-to-search).
- **Manage models.** Search Hugging Face, paste a URL, or import a file. Downloads resume if interrupted
  and keep going in the background.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/models.png" width="250" alt="Models screen with Hugging Face search and a list of installed models"></td>
    <td align="center"><img src="docs/screenshots/tools.png" width="250" alt="Tools screen with a switch for each device tool"></td>
  </tr>
  <tr>
    <td align="center">Installed models</td>
    <td align="center">Choosing tools</td>
  </tr>
</table>

<sub>Real captures from the app running Qwen 3.5 0.8B. The tools screenshot was taken without the
document search tool, which current builds also list.</sub>

## Benchmarks

Unless noted otherwise, these were measured on 30 November 2026 on one mid-range phone: a **Nothing
Phone (2a)** (Dimensity 7200 Pro, 8 GB RAM, Android 16), using only the CPU. We haven't benchmarked
other phones yet, so expect your numbers to differ.

### Text generation

| Model | Setup | Speed |
|---|---|---|
| Qwen 3.5 0.8B, Q3_K_M | Reasoning off, no tools | **16.5 ± 0.7 tok/s** (3 runs, 288–462 tokens each) |
| Qwen 3.5 0.8B, Q3_K_M | Reasoning on, 6 tools loaded | 4.2 tok/s (one 522-token turn) |

With the tools loaded and reasoning off, the first word of an answer took 0.9 ± 0.2 s (12 queries).
Loading the model with all six tools is slow: about 40 s warm and 120 s cold.

### Vision

Early on, asking about one image took almost five minutes. Most of that went on encoding far more image
tokens than we needed, so we capped the resolution:

| Longest image side | Image tokens | Encode + prefill | Generation | Total |
|---|---|---|---|---|
| 1024 px (before) | 1045 | 277.0 s | 14.8 s | ~292 s |
| **448 px (now)** | **217** | **37.7 s** | **10.5 s** | **~48 s** |

That's about 6× faster overall. These are single runs on one test image from an earlier tuning session,
and the two replies differed in length (213 and 167 tokens). The trade-off is that small text and fine
detail can get lost.

### Document search

Measured over 302 indexed chunks. The uncached rows average 71 calls.

| Step | Time |
|---|---|
| Embed the question | 58 ± 24 ms |
| Search the index (vectors + BM25 + fusion) | 12 ± 8 ms |
| Trim results to the relevant sentences | **29.6 ± 6.4 s** |
| **Total, first time asking** | **29.7 ± 6.4 s** |
| Same question again (cached) | 0.24 ms (2 hits) |

Search itself is quick. Trimming the results is not: it re-embeds every sentence window and accounts for
99.8% of the wait. Fixing that is the most obvious next win.

The cache only helps when a question is repeated exactly. It's meant to catch rephrased questions too, but
at the current similarity threshold (0.96) it never did. Our paraphrases scored between 0.53 and 0.81.

### Can a small model decide when to search?

Rather than searching on every message, InferCore lets the chat model decide. We tested that with Qwen 3.5
0.8B, reasoning off:

| Prompt type | Did the right thing |
|---|---|
| Questions that need the documents | **0 / 6** |
| Explicit "search my documents…" requests | **0 / 4** |
| General questions (should *not* search) | 6 / 6 |
| "Open Bluetooth / Wi-Fi settings" | 2 / 2 |

So the 0.8B model can call tools, but it never chose document search. Telling it which documents exist
helped a little (1/6 and 1/4) in a benchmark-only build. The samples are small, but this model clearly
isn't a dependable judge of when to search. Larger models are next on the list.

We haven't measured energy use or the effect of document search on time to first token.

<details>
<summary><b>Raw data and how to reproduce</b></summary>

Full tables, with confidence intervals, are in [`bench/results.md`](bench/results.md) (retrieval) and
[`bench/gate_main_results.md`](bench/gate_main_results.md) (search decisions). Raw CSVs and logs are in
[`bench/out/`](bench/out).

The harness is an activity that exists only in debug builds and runs the production retrieval code. Install
a debug build, download the embedding model in the app, then:

```bash
DEST=/sdcard/Android/data/com.example.infercore/files/bench
adb shell mkdir -p $DEST
adb push bench/corpus bench/queries.tsv bench/workload.txt $DEST/

adb shell am start -n com.example.infercore/.bench.RagBenchActivity --es cmd ingest
# wait for ingest to finish, then:
adb shell am force-stop com.example.infercore
adb shell am start -n com.example.infercore/.bench.RagBenchActivity \
  --es cmd run --ei reps 3 --ei livereps 1
```

Each uncached search takes around 30 s, so start with a low `reps`. Our corpus also included two PDFs that
aren't in `bench/corpus`, so your chunk count will be lower than 302.

</details>

## How it stays usable on a phone

- **It reads while you type.** On models that can rewind their cache, your draft is processed before you
  press send. Qwen 3.5 can't rewind, so it doesn't get this one.
- **Each job gets its own threads.** Prompt processing, generation, and image encoding have separate thread
  pools that favour the fastest cores.
- **Cancelling is clean.** The KV cache works in transactions, so on models that can rewind, a stopped reply
  doesn't leave half a turn behind.
- **The build targets modern Arm chips**, with KleidiAI kernels and `i8mm`/`dotprod` instructions.
  Everything runs on the CPU.

## Build it

You'll need JDK 21, the Android SDK (compileSdk 37), the NDK, CMake 4.3.3, and an **arm64 phone running
Android 8.1 or later**. The native code is compiled for Armv9.2, so older processors may crash on launch
or when loading a model.

```bash
git clone --recurse-submodules https://github.com/sundaram123krishnan/Infercore.git
cd Infercore
./gradlew :app:assembleDebug
```

Already cloned without the submodule? Run `git submodule update --init --recursive`.

If Gradle can't find CMake, add its path to `local.properties`:

```properties
cmake.dir=/path/to/sdk/cmake/4.3.3
```

CI also checks C++ formatting. To fix it locally:

```bash
clang-format -i $(find native/src/main/cpp \
  -path native/src/main/cpp/llama.cpp -prune -o \( -name '*.cpp' -o -name '*.h' \) -print)
```

## Finding your way around

| Module | What's in it |
|---|---|
| `app` | Compose UI, dependency injection, tools |
| `domain` | Interfaces, models, and use cases in plain Kotlin |
| `data` | Hugging Face catalog, downloads, storage, document indexing and search |
| `native` | JNI bridge and the C++ engines (chat/vision, and embeddings) |
| `services` | Foreground download service |
| `core` | Shared logging and dispatchers |

## Known gaps

- There are no automated tests. CI checks formatting and that the app builds; we test the native code by
  hand on a phone.
- The model isn't told which documents are in your library.
- If Android kills the app while it's indexing a document, that document gets stuck.
- There's no `LICENSE` file yet. `llama.cpp` (MIT) and PdfBox-Android (Apache 2.0) both require attribution
  if you redistribute the app.
