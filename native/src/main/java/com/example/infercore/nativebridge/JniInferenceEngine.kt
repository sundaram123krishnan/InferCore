package com.example.infercore.nativebridge

import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.nativebridge.NativeInferenceEngine.LoadStateCallback
import com.example.infercore.nativebridge.status.NativeStatus

class JniInferenceEngine : NativeInferenceEngine {
    companion object {
        init {
            System.loadLibrary("infercore")
        }
    }

    fun interface GenerateCallback {
        fun onToken(token: String)
    }

    override fun loadBackend(
        path: String,
        backendType: BackendType,
        inferenceMode: InferenceMode,
        enableDraftPrefill: Boolean,
        systemSessionCachePath: String?,
        callback: LoadStateCallback?
    ): NativeStatus {
        val isToolCalling = inferenceMode == InferenceMode.TOOL_CALLING
        val statusCode = loadBackendNative(
            path, backendType.id, isToolCalling, enableDraftPrefill,
            systemSessionCachePath ?: "", callback
        )
        return NativeStatus.fromCode(statusCode)
    }

    override fun generate(prompt: String, callback: (String) -> Unit): NativeStatus {
        return try {
            val listener = GenerateCallback { token -> callback(token) }
            val statusCode = generateResponseNative(prompt, listener)
            NativeStatus.fromCode(statusCode)
        } catch (_: Throwable) {
            NativeStatus.ERROR_JNI_EXCEPTION
        }
    }

    override fun prefillDraft(prompt: String): NativeStatus {
        return try {
            NativeStatus.fromCode(prefillDraftNative(prompt))
        } catch (_: Throwable) {
            NativeStatus.ERROR_JNI_EXCEPTION
        }
    }

    override fun unload(): NativeStatus {
        return try {
            val statusCode = unloadNative()
            NativeStatus.fromCode(statusCode)
        } catch (_: Throwable) {
            NativeStatus.ERROR_JNI_EXCEPTION
        }
    }

    private external fun loadBackendNative(
        path: String,
        backendId: Int,
        toolCallingMode: Boolean,
        enableDraftPrefill: Boolean,
        systemSessionCachePath: String,
        callback: LoadStateCallback?
    ): Int

    private external fun prefillDraftNative(prompt: String): Int
    private external fun generateResponseNative(prompt: String, callback: GenerateCallback): Int
    private external fun cancelNative(): Int
    private external fun unloadNative(): Int

    override fun cancel(): NativeStatus {
        return try {
            NativeStatus.fromCode(cancelNative())
        } catch (_: Throwable) {
            NativeStatus.ERROR_JNI_EXCEPTION
        }
    }

    override fun saveSession(path: String): NativeStatus {
        return try {
            NativeStatus.fromCode(saveSessionNative(path))
        } catch (_: Throwable) {
            NativeStatus.ERROR_JNI_EXCEPTION
        }
    }

    override fun loadSession(path: String): NativeStatus {
        return try {
            NativeStatus.fromCode(loadSessionNative(path))
        } catch (_: Throwable) {
            NativeStatus.ERROR_JNI_EXCEPTION
        }
    }

    private external fun saveSessionNative(path: String): Int
    private external fun loadSessionNative(path: String): Int
}
