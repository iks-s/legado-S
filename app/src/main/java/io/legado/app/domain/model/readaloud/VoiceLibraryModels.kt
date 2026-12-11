package io.legado.app.domain.model.readaloud

/** Folder/group metadata for user-managed voices; engine identity remains on ReadAloudVoice. */
data class VoiceFolder(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val sortOrder: Int = 0,
)

data class VoiceLibraryEntry(
    val voice: ReadAloudVoice,
    val folderIds: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val favorite: Boolean = false,
)

object VoiceLibraryOrganizer {
    fun filter(
        entries: List<VoiceLibraryEntry>,
        folderId: String? = null,
        query: String = "",
        favoriteOnly: Boolean = false,
    ): List<VoiceLibraryEntry> {
        val normalized = query.trim()
        return entries.filter { entry ->
            (folderId == null || folderId in entry.folderIds) &&
                (!favoriteOnly || entry.favorite) &&
                (normalized.isBlank() || entry.voice.displayName.contains(normalized, ignoreCase = true) ||
                    entry.tags.any { it.contains(normalized, ignoreCase = true) })
        }.sortedWith(compareByDescending<VoiceLibraryEntry> { it.favorite }.thenBy { it.voice.displayName.lowercase() })
    }

    fun moveToFolder(entry: VoiceLibraryEntry, folderId: String): VoiceLibraryEntry =
        entry.copy(folderIds = (entry.folderIds + folderId).distinct())
}
