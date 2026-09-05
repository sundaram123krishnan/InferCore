package com.example.infercore.nativebridge

import com.example.infercore.domain.inference.BackendType
import com.example.infercore.nativebridge.NativeInferenceEngine.GenerateCallback
import com.example.infercore.nativebridge.NativeInferenceEngine.LoadStateCallback
import com.example.infercore.nativebridge.status.NativeStatus

class JniInferenceEngine : NativeInferenceEngine {
    companion object {
        init {
            System.loadLibrary("infercore")
        }
    }
    // TODO: Too much params, wrap it in a data class
    override fun loadBackend(
        path: String,
        backendType: BackendType,
        enableDraftPrefill: Boolean,
        systemSessionCachePath: String?,
        toolsJson: String?,
        projectorPath: String?,
        callback: LoadStateCallback?
    ): NativeStatus {
        val statusCode = loadBackendNative(
            path, backendType.id, enableDraftPrefill,
            systemSessionCachePath ?: "", toolsJson ?: "", projectorPath ?: "", callback
        )
        return NativeStatus.fromCode(statusCode)
    }

    override fun generate(prompt: String, imageBytes: ByteArray?, callback: GenerateCallback): NativeStatus {
        return try {
            val statusCode = generateResponseNative(prompt, imageBytes, callback)
            NativeStatus.fromCode(statusCode)
        } catch (_: Throwable) {
            NativeStatus.ERROR_JNI_EXCEPTION
        }
    }

    override fun submitToolResult(
        toolName: String, toolCallId: String, result: String, callback: GenerateCallback,
    ): NativeStatus {
        return try {
            NativeStatus.fromCode(submitToolResultNative(toolName, toolCallId, result, callback))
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
        enableDraftPrefill: Boolean,
        systemSessionCachePath: String,
        toolsJson: String,
        projectorPath: String,
        callback: LoadStateCallback?
    ): Int

    private external fun prefillDraftNative(prompt: String): Int
    private external fun generateResponseNative(prompt: String, imageBytes: ByteArray?, callback: GenerateCallback): Int
    private external fun submitToolResultNative(
        toolName: String, toolCallId: String, result: String, callback: GenerateCallback,
    ): Int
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
