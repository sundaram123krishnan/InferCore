package com.example.infercore.domain.model

/**
 * A downloaded model, classified by the role it plays. This is the type the app
 * routes on — a [Chat] model is loaded into the inference engine and chosen by
 * the user, an [Embedding] model is loaded automatically for document search and
 * is never "selected". Classification is derived once, in [asInstalledModel];
 * nothing else inspects [ModelModality] for control flow.
 */
sealed interface InstalledModel {

    val info: ModelInfo

    val localPath: String? get() = info.localPath

    /** A model the user chats with. [vision] means it also accepts image input. */
    data class Chat(override val info: ModelInfo, val vision: Boolean) : InstalledModel

    /** The text-embedding model used for on-device retrieval. */
    data class Embedding(override val info: ModelInfo) : InstalledModel
}

fun ModelInfo.asInstalledModel(): InstalledModel = when (modality) {
    ModelModality.EMBEDDING -> InstalledModel.Embedding(this)
    ModelModality.VISION -> InstalledModel.Chat(this, vision = true)
    ModelModality.TEXT -> InstalledModel.Chat(this, vision = false)
}

fun Iterable<ModelInfo>.classified(): List<InstalledModel> = map { it.asInstalledModel() }

val Iterable<InstalledModel>.chatModels: List<InstalledModel.Chat>
    get() = filterIsInstance<InstalledModel.Chat>()

val Iterable<InstalledModel>.embeddingModel: InstalledModel.Embedding?
    get() = filterIsInstance<InstalledModel.Embedding>().firstOrNull()
