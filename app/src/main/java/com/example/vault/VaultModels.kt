package com.example.vault

import androidx.compose.runtime.Immutable

enum class VaultMediaType(val label: String) {
    PHOTO("Photos"),
    VIDEO("Videos"),
    AUDIO("Audio"),
    DOCUMENT("Documents"),
}

enum class VaultFilterTab(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
}

enum class VaultSortMode(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    NAME_ASC("Name A–Z"),
    SIZE_DESC("Largest"),
}

enum class VaultImportAction {
    COPY,
    MOVE,
}

@Immutable
data class VaultFolder(
    val id: String,
    val name: String,
    val createdAtMs: Long,
)

@Immutable
data class VaultEntry(
    val id: String,
    val diskFileName: String,
    val thumbFileName: String? = null,
    val displayName: String,
    val mimeType: String,
    val mediaType: VaultMediaType,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val originalPath: String = "",
    val addedAtMs: Long,
    val folderId: String? = null,
) {
    val vaultUriString: String get() = "vault://entry/$id"
}

@Immutable
data class VaultIndex(
    val version: Int = 1,
    val folders: List<VaultFolder> = emptyList(),
    val entries: List<VaultEntry> = emptyList(),
)

@Immutable
data class VaultProgressState(
    val active: Boolean = false,
    val label: String = "",
    val currentItem: Int = 0,
    val totalItems: Int = 0,
    val fraction: Float = 0f,
    val detail: String = "",
)

sealed interface VaultOperationResult {
    data class Success(val message: String, val count: Int = 1) : VaultOperationResult
    data class Failure(val message: String) : VaultOperationResult
}
