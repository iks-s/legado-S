package io.legado.app.domain.model.readaloud

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceLibraryOrganizerTest {
    @Test
    fun `filters folders favorites and tags`() {
        val first = entry("a", favorite = true, folderIds = listOf("main"), tags = listOf("女声"))
        val second = entry("b", folderIds = listOf("other"), tags = listOf("男声"))
        assertEquals(listOf(first), VoiceLibraryOrganizer.filter(listOf(second, first), "main", "女", true))
    }

    private fun entry(id: String, favorite: Boolean = false, folderIds: List<String> = emptyList(), tags: List<String> = emptyList()) =
        VoiceLibraryEntry(
            voice = ReadAloudVoice(id, "system", "engine", id, id),
            folderIds = folderIds,
            tags = tags,
            favorite = favorite,
        )
}
