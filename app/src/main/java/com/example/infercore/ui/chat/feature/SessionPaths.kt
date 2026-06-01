package com.example.infercore.ui.chat.feature

import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.model.ModelInfo

data class SessionPaths(
    val chat: String,
    val toolSystemCache: String,
)

data class ModelSnapshot(val modelPath: String, val backendType: BackendType)

class ChatModelSwitcher(
    private val inferenceGateway: InferenceGateway,
    private val sessionPaths: SessionPaths,
) {
    suspend fun snapshotAndSwitch(toolModel: ModelInfo): ModelSnapshot? {
        val toolPath = toolModel.localPath ?: return null
        inferenceGateway.notifySwitching()
        val savedPath = inferenceGateway.activeModelPath()
        val savedBackend = inferenceGateway.activeBackend() ?: BackendType.LLAMA
        inferenceGateway.prefillDraft("")
        inferenceGateway.saveSession(sessionPaths.chat)
        inferenceGateway.unload()
        inferenceGateway.load(
            BackendConfig(
                modelPath = toolPath,
                backendType = BackendType.LLAMA,
                inferenceMode = InferenceMode.TOOL_CALLING,
                systemSessionCachePath = sessionPaths.toolSystemCache,
            ),
        )
        return savedPath?.let { ModelSnapshot(it, savedBackend) }
    }

    suspend fun restoreSnapshot(snapshot: ModelSnapshot) {
        inferenceGateway.notifySwitching()
        inferenceGateway.unload()
        inferenceGateway.load(
            BackendConfig(
                modelPath = snapshot.modelPath,
                backendType = snapshot.backendType,
                inferenceMode = InferenceMode.CHAT,
            ),
        )
        inferenceGateway.loadSession(sessionPaths.chat)
    }
}
