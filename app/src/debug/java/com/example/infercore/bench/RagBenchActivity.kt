package com.example.infercore.bench

import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.rag.DocumentIndex
import com.example.infercore.domain.rag.DocumentStore
import com.example.infercore.domain.tools.ToolRegistry
import com.example.infercore.domain.rag.EmbeddingGateway
import com.example.infercore.domain.rag.EmbeddingTask
import com.example.infercore.domain.rag.RetrievalCache
import com.example.infercore.domain.rag.RetrievalStage
import com.example.infercore.domain.rag.RetrievalTrace
import com.example.infercore.domain.usecase.rag.AddDocumentUseCase
import com.example.infercore.domain.usecase.rag.ObserveIngestProgressUseCase
import com.example.infercore.domain.usecase.rag.SearchDocumentsUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import javax.inject.Inject

/**
 * DEBUG-ONLY retrieval benchmark harness (lives in `app/src/debug`, never in release).
 *
 * Drives the production retrieval path — [SearchDocumentsUseCase] with the real
 * EmbeddingGemma engine, hybrid index, SCR refiner and retrieval cache — and writes
 * per-stage timings to CSV under `Android/data/<pkg>/files/bench/out/`.
 *
 *   adb shell am start -n com.example.infercore/.bench.RagBenchActivity --es cmd ingest
 *   adb shell am start -n com.example.infercore/.bench.RagBenchActivity --es cmd run --ei reps 10 --ei livereps 5
 *
 * Inputs (pushed by the host script to `files/bench/`):
 *   corpus/          markdown documents to ingest
 *   queries.tsv      id \t kind(unique|repeat|para) \t source_id \t text
 *   workload.txt     one query id per line — the order replayed through the live cache
 */
@AndroidEntryPoint
class RagBenchActivity : ComponentActivity() {

    @Inject lateinit var search: SearchDocumentsUseCase
    @Inject lateinit var cache: RetrievalCache
    @Inject lateinit var addDocument: AddDocumentUseCase
    @Inject lateinit var ingestProgress: ObserveIngestProgressUseCase
    @Inject lateinit var embeddings: EmbeddingGateway
    @Inject lateinit var index: DocumentIndex
    @Inject lateinit var gateway: InferenceGateway
    @Inject lateinit var tools: ToolRegistry
    @Inject lateinit var documents: DocumentStore

    private lateinit var status: TextView
    private lateinit var benchDir: File
    private lateinit var outDir: File
    private lateinit var logFile: File

    private data class Query(val id: String, val kind: String, val sourceId: String, val text: String)

    private class Collector : RetrievalTrace {
        val stages = LinkedHashMap<String, Long>()
        override fun record(stage: String, nanos: Long) {
            stages[stage] = (stages[stage] ?: 0L) + nanos
        }
        fun ms(stage: String): String = stages[stage]?.let { "%.3f".format(it / 1e6) } ?: ""
        val outcome: String
            get() = stages.keys.firstOrNull { it.startsWith("outcome_") }?.removePrefix("outcome_") ?: "none"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        status = TextView(this).apply { textSize = 13f; setPadding(32, 48, 32, 32) }
        setContentView(ScrollView(this).apply { addView(status) })

        benchDir = File(getExternalFilesDir(null), "bench")
        outDir = File(benchDir, "out").apply { mkdirs() }
        logFile = File(outDir, "log.txt")

        val cmd = intent.getStringExtra("cmd") ?: "run"
        val reps = intent.getIntExtra("reps", 10)
        val liveReps = intent.getIntExtra("livereps", 5)
        val skipA = intent.getBooleanExtra("skipa", false)

        lifecycleScope.launch(Dispatchers.Default) {
            runCatching {
                when (cmd) {
                    "ingest" -> ingestCorpus()
                    "run" -> runBenchmark(reps, liveReps, skipA)
                    "speed" -> runSpeed(
                        modelPath = intent.getStringExtra("model") ?: error("--es model <path> is required"),
                        reps = intent.getIntExtra("reps", 3),
                    )
                    "gate" -> runGate(
                        modelPath = intent.getStringExtra("model") ?: error("--es model <path> is required"),
                        maxMs = intent.getIntExtra("maxms", 120_000).toLong(),
                        contentCap = intent.getIntExtra("contentcap", 200),
                    )
                    else -> log("unknown cmd=$cmd")
                }
            }.onFailure { log("FAILED: ${it.stackTraceToString()}") }
            log("DONE cmd=$cmd")
        }
    }

    // ── ingest ───────────────────────────────────────────────────────────────

    private suspend fun ingestCorpus() {
        awaitEmbeddingModel()
        val files = File(benchDir, "corpus").listFiles()?.filter { it.isFile }?.sortedBy { it.name }.orEmpty()
        log("ingesting ${files.size} files")
        for (file in files) {
            val id = addDocument(Uri.fromFile(file).toString())
            val state = withTimeout(10 * 60_000L) { ingestProgress(id).first { it.isTerminal } }
            log("  ${file.name} -> $state")
        }
        log("index chunk count = ${index.chunkCount()}")
    }

    // ── benchmark ────────────────────────────────────────────────────────────

    private suspend fun runBenchmark(reps: Int, liveReps: Int, skipA: Boolean) {
        awaitEmbeddingModel()
        val queries = File(benchDir, "queries.tsv").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line -> line.split('\t').let { Query(it[0], it[1], it[2], it[3]) } }
        val byId = queries.associateBy { it.id }
        val workload = File(benchDir, "workload.txt").readLines().map { it.trim() }.filter { it.isNotEmpty() }
        val distinct = queries.filter { it.kind != "repeat" } // exact repeats share text with their source

        if (!skipA) writeDeviceInfo(queries.size, distinct.size, workload.size, reps, liveReps)
        else File(outDir, "device_bc.txt").writeText("phases B+C started_epoch_ms=${System.currentTimeMillis()} battery_temp_c=${batteryTempC()}\n")

        // Warm-up: JIT, page cache, embedding context. Discarded.
        repeat(if (skipA) 1 else 3) { cache.invalidateAll(); search(distinct.first().text) }

        val fresh = HashMap<String, List<String>>()
        if (skipA) {
            // Reuse the fresh top-k already recorded by an earlier (partial) phase A.
            File(outDir, "stages.csv").readLines().drop(1).forEach { line ->
                val cols = line.split(',')
                fresh[cols[1]] = cols.last().split(';').filter { it.isNotEmpty() }
            }
            log("phase A skipped; fresh results reused for ${fresh.size} queries")
        } else {
        // Phase A — per-stage latency of an uncached retrieval call.
        log("phase A: ${distinct.size} queries x $reps reps (cache cleared before every call)")
        val stageCols = listOf(
            RetrievalStage.CACHE_EXACT, RetrievalStage.EMBED_QUERY, RetrievalStage.CACHE_SEMANTIC,
            RetrievalStage.SEARCH_TOTAL, RetrievalStage.DENSE, RetrievalStage.BM25, RetrievalStage.FUSE,
            RetrievalStage.SCR, RetrievalStage.CACHE_PUT,
        )
        var done = 0
        File(outDir, "stages.csv").bufferedWriter().use { w ->
            w.write("rep,qid,battery_temp_c,total_ms,${stageCols.joinToString(",")},outcome,n_passages,chunk_ids\n")
            for (rep in 1..reps) {
                val temp = batteryTempC()
                for (q in distinct) {
                    cache.invalidateAll()
                    val tr = Collector()
                    val t0 = System.nanoTime()
                    val result = search(q.text, trace = tr)
                    val totalMs = (System.nanoTime() - t0) / 1e6
                    val ids = result.passages.map { it.chunkId.value }
                    fresh[q.id] = ids
                    w.write("$rep,${q.id},$temp,${"%.3f".format(totalMs)},${stageCols.joinToString(",") { tr.ms(it) }},")
                    w.write("${tr.outcome},${ids.size},${ids.joinToString(";")}\n")
                    w.flush()
                    done++
                    if (done % 10 == 0) log("    $done calls, last ${"%.0f".format(totalMs)} ms (scr ${tr.ms(RetrievalStage.SCR)} ms)")
                }
                log("  rep $rep/$reps done (battery ${temp}°C)")
            }
        }
        }

        // Phase B — query embeddings + fresh top-k per query, for the host-side cache replay.
        log("phase B: dumping query embeddings")
        File(outDir, "embeddings.csv").bufferedWriter().use { w ->
            for (q in distinct) {
                val v = embeddings.embed(listOf(q.text.trim()), EmbeddingTask.RETRIEVAL_QUERY).first()
                w.write("${q.id},${v.joinToString(",")}\n")
            }
        }
        File(outDir, "fresh.csv").bufferedWriter().use { w ->
            for (q in distinct) w.write("${q.id},${fresh[q.id].orEmpty().joinToString(";")}\n")
        }

        // Phase C — the workload through the real cache at its default configuration.
        log("phase C: ${workload.size}-step workload x $liveReps passes through the live cache")
        File(outDir, "live_cache.csv").bufferedWriter().use { w ->
            w.write("pass,step,qid,kind,total_ms,cache_exact,embed_query,cache_semantic,outcome,chunk_ids\n")
            for (pass in 1..liveReps) {
                cache.invalidateAll()
                workload.forEachIndexed { step, qid ->
                    val q = byId.getValue(qid)
                    val tr = Collector()
                    val t0 = System.nanoTime()
                    val result = search(q.text, trace = tr)
                    val totalMs = (System.nanoTime() - t0) / 1e6
                    w.write("$pass,$step,$qid,${q.kind},${"%.3f".format(totalMs)},")
                    w.write("${tr.ms(RetrievalStage.CACHE_EXACT)},${tr.ms(RetrievalStage.EMBED_QUERY)},")
                    w.write("${tr.ms(RetrievalStage.CACHE_SEMANTIC)},${tr.outcome},")
                    w.write("${result.passages.joinToString(";") { it.chunkId.value }}\n")
                    w.flush()
                }
                val stats = cache.stats()
                log("  pass $pass/$liveReps: cache counters hits=${stats.hits} misses=${stats.misses}")
            }
        }
        log("end battery ${batteryTempC()}°C")
    }

    // ── generation speed ─────────────────────────────────────────────────────

    /** Plain chat generation without tools; tokens/s is read from the engine's InferCoreTiming log line. */
    private suspend fun runSpeed(modelPath: String, reps: Int) {
        val config = BackendConfig(modelPath = modelPath, backendType = BackendType.LLAMA, enableDraftPrefill = false)
        val prompt = "Write a paragraph of about 150 words describing the monsoon season in India."
        for (rep in 1..reps) {
            gateway.unload()
            check(gateway.load(config) !is InferenceResult.Failure) { "load failed" }
            val t0 = System.nanoTime()
            var chars = 0
            gateway.generateStream(prompt).collect { ev ->
                when (ev) {
                    is GenerationEvent.TokenBatch -> chars += ev.text.length
                    is GenerationEvent.ReasoningBatch -> chars += ev.text.length
                    else -> Unit
                }
            }
            log("  speed rep $rep: ${"%.1f".format((System.nanoTime() - t0) / 1e9)} s, $chars chars (battery ${batteryTempC()}°C)")
        }
        gateway.unload()
    }

    // ── gate (C1) ────────────────────────────────────────────────────────────

    /**
     * Gate evaluation: for each labelled query, start from a freshly loaded model (all registered
     * tools enabled, as in the app), stream the reply, and record whether the model calls
     * search_documents. Generation is cancelled as soon as the decision is known — a tool call, or
     * [contentCap] characters of answer text without one — so no retrieval is executed.
     */
    private suspend fun runGate(modelPath: String, maxMs: Long, contentCap: Int) {
        val queries = File(benchDir, intent.getStringExtra("queries") ?: "gate_queries.tsv").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.split('\t') }
        // Snapshot restore does not reset hybrid-SSM models (e.g. Qwen 3.5): `--ez reload true` reloads per query.
        val forceReload = intent.getBooleanExtra("reload", false)
        val toolIds = tools.availableTools().map { it.id }.toSet()
        var toolsJson = tools.openAiToolsJson(toolIds)
        // Variant (`--ez titles true`): tell the model which documents exist by listing the library's titles in the
        // search_documents description — the "corpus-blindness" fix from RAG_RESEARCH.md §8.
        if (intent.getBooleanExtra("titles", false)) {
            val titles = documents.observeAll().first().filter { it.isSearchable }.map { it.title }
            val arr = org.json.JSONArray(toolsJson)
            for (k in 0 until arr.length()) {
                val fn = arr.getJSONObject(k).getJSONObject("function")
                if (fn.getString("name") == "search_documents") {
                    fn.put("description",
                        "Search the user's imported documents for passages relevant to a question. The user's " +
                            "document library contains: ${titles.joinToString("; ")}. Call this tool whenever the " +
                            "user asks about the content of these documents. Returns numbered passages, each with " +
                            "its source — cite them as [1], [2].")
                }
            }
            toolsJson = arr.toString()
            File(outDir, "gate_titles_description.txt").writeText(toolsJson)
            log("gate: variant with ${titles.size} document titles in the tool description")
        }
        val config = BackendConfig(
            modelPath = modelPath,
            backendType = BackendType.LLAMA,
            enableDraftPrefill = false,
            toolsJson = toolsJson,
            projectorPath = null,
        )
        File(outDir, "gate_config.txt").writeText(
            "model=$modelPath\ntools=${toolIds.joinToString { it.value }}\nmax_ms=$maxMs content_cap=$contentCap\n" +
                "battery_temp_c=${batteryTempC()}\nstarted_epoch_ms=${System.currentTimeMillis()}\n",
        )
        log("gate: ${queries.size} queries, tools=${toolIds.joinToString { it.value }}")

        // Load once (system prompt + tool schemas are prefilled into the KV cache at load), snapshot that
        // state, and restore it before every query: equivalent to a fresh load, without re-prefilling.
        val snapshot = File(filesDir, "bench_gate_system.state")
        gateway.unload()
        val tLoad0 = System.nanoTime()
        val first = gateway.load(config)
        val initialLoadMs = (System.nanoTime() - tLoad0) / 1e6
        check(first !is InferenceResult.Failure) { "model load failed: ${(first as InferenceResult.Failure).error.message}" }
        check(gateway.saveSession(snapshot.absolutePath) !is InferenceResult.Failure) { "saveSession failed" }
        log("gate: model loaded + system prompt prefilled in ${"%.0f".format(initialLoadMs)} ms; snapshot saved")
        File(outDir, "gate_config.txt").appendText("initial_load_ms=${"%.0f".format(initialLoadMs)}\n")

        File(outDir, intent.getStringExtra("out") ?: "gate.csv").bufferedWriter().use { w ->
            w.write("qid,label,subtype,decision,tool,reset,reset_ms,decision_ms,first_content_ms,first_reasoning_ms," +
                "reasoning_chars,content_chars,battery_temp_c,args,content\n")
            for ((i, q) in queries.withIndex()) {
                val (qid, label, subtype, text) = q
                val tReset = System.nanoTime()
                var reset = "snapshot"
                if (forceReload || gateway.loadSession(snapshot.absolutePath) is InferenceResult.Failure) {
                    reset = "reload"
                    gateway.unload()
                    if (gateway.load(config) is InferenceResult.Failure) {
                        log("  $qid reload failed")
                        w.write("$qid,$label,$subtype,load_failed,,reload,,,,,,,,\n"); w.flush()
                        continue
                    }
                    gateway.saveSession(snapshot.absolutePath)
                }
                val loadMs = (System.nanoTime() - tReset) / 1e6

                var decision = "no_tool"
                var tool = ""
                var args = ""
                var decided = false
                var firstContent = -1.0
                var firstReasoning = -1.0
                var decisionMs = -1.0
                val content = StringBuilder()
                var reasoningChars = 0
                val t0 = System.nanoTime()
                fun now() = (System.nanoTime() - t0) / 1e6

                val finished = withTimeoutOrNull(maxMs) {
                    gateway.generateStream(text).collect { ev ->
                        when (ev) {
                            is GenerationEvent.ReasoningBatch -> {
                                if (firstReasoning < 0) firstReasoning = now()
                                reasoningChars += ev.text.length
                            }
                            is GenerationEvent.TokenBatch -> {
                                if (firstContent < 0 && ev.text.isNotBlank()) firstContent = now()
                                content.append(ev.text)
                                if (!decided && content.trim().length >= contentCap) {
                                    decided = true; decision = "no_tool"; decisionMs = now()
                                    gateway.cancelGeneration()
                                }
                            }
                            is GenerationEvent.ToolCallStarted -> if (!decided) {
                                decided = true; decisionMs = now()
                                tool = ev.toolName
                                decision = if (ev.toolName == "search_documents") "search_documents" else "other_tool"
                                args = ev.argumentsJson
                                gateway.cancelGeneration()
                            }
                            is GenerationEvent.Failed -> if (!decided) {
                                decided = true; decision = "failed"; decisionMs = now(); args = ev.error.message
                            }
                            else -> Unit
                        }
                    }
                    true
                }
                if (finished == null) {
                    gateway.cancelGeneration()
                    if (!decided) { decision = "timeout"; decisionMs = now() }
                } else if (!decided) {
                    decisionMs = now() // completed with a short answer and no tool call
                }
                val safeArgs = args.replace("\n", " ").replace("\"", "'").replace(",", ";")
                w.write("$qid,$label,$subtype,$decision,$tool,$reset,${"%.0f".format(loadMs)},${"%.0f".format(decisionMs)}," +
                    "${"%.0f".format(firstContent)},${"%.0f".format(firstReasoning)},$reasoningChars," +
                    "${content.length},${batteryTempC()},\"$safeArgs\",\"${content.toString().replace("\n", " ").replace("\"", "'").replace(",", ";")}\"\n")
                w.flush()
                log("  [${i + 1}/${queries.size}] $qid ($label) -> $decision ${"%.0f".format(decisionMs)} ms [$reset]")
            }
        }
        gateway.unload()
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private suspend fun awaitEmbeddingModel() {
        log("waiting for embedding model…")
        withTimeout(5 * 60_000L) { embeddings.isReady.first { it } }
        log("embedding model ready (dim=${embeddings.dimension})")
    }

    private suspend fun writeDeviceInfo(nQueries: Int, nDistinct: Int, nWorkload: Int, reps: Int, liveReps: Int) {
        val soc = if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else "unknown"
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val info = buildString {
            appendLine("manufacturer=${Build.MANUFACTURER}")
            appendLine("model=${Build.MODEL}")
            appendLine("device=${Build.DEVICE}")
            appendLine("soc=$soc")
            appendLine("android=${Build.VERSION.RELEASE} (sdk ${Build.VERSION.SDK_INT})")
            appendLine("cores=${Runtime.getRuntime().availableProcessors()}")
            appendLine("battery_level=${battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)}")
            appendLine("battery_temp_c=${batteryTempC()}")
            appendLine("plugged=${battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)}")
            appendLine("index_chunks=${index.chunkCount()}")
            appendLine("embedding_dim=${embeddings.dimension}")
            appendLine("queries_total=$nQueries distinct_texts=$nDistinct workload_steps=$nWorkload")
            appendLine("reps=$reps live_passes=$liveReps")
            appendLine("started_epoch_ms=${System.currentTimeMillis()}")
        }
        File(outDir, "device.txt").writeText(info)
        log(info.trim())
    }

    private fun batteryTempC(): Double {
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1) / 10.0
    }

    private suspend fun log(message: String) {
        Log.i(TAG, message)
        logFile.appendText(message + "\n")
        withContext(Dispatchers.Main) { status.append(message + "\n") }
    }

    private companion object {
        const val TAG = "InferCoreBench"
    }
}
