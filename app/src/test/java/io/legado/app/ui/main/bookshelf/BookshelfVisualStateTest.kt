package io.legado.app.ui.main.bookshelf

import io.legado.app.data.entities.BookGroup
import org.junit.Assert.assertEquals
import org.junit.Test

class BookshelfVisualStateTest {
    @Test
    fun `empty bookshelf state is explicit`() {
        assertEquals(BookshelfVisualState.Empty, BookshelfUiState().copy(isInitialLoading = false).visualState())
    }

    @Test
    fun `loading wins before empty`() {
        assertEquals(BookshelfVisualState.Loading, BookshelfUiState().visualState())
        assertEquals(BookGroup.IdAll, BookshelfUiState().selectedGroupId)
    }
}
