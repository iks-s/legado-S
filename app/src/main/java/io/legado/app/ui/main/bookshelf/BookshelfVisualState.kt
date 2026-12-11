package io.legado.app.ui.main.bookshelf

/** Visual state labels used by the bookshelf shell to keep loading/empty/error states explicit. */
enum class BookshelfVisualState { Loading, Empty, Ready, Refreshing, Error }

internal fun BookshelfUiState.visualState(hasError: Boolean = false): BookshelfVisualState = when {
    hasError -> BookshelfVisualState.Error
    isInitialLoading || isLoading -> BookshelfVisualState.Loading
    isRefreshing -> BookshelfVisualState.Refreshing
    items.isEmpty() -> BookshelfVisualState.Empty
    else -> BookshelfVisualState.Ready
}
