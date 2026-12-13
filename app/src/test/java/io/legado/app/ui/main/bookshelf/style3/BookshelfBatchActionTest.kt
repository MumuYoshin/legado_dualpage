package io.legado.app.ui.main.bookshelf.style3

import io.legado.app.constant.BookType
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class BookshelfBatchActionTest {
    private val groups = flowOf(listOf(BookGroup(1L, "甲"), BookGroup(2L, "乙")))
    private val first = Book(bookUrl = "a", name = "Alpha", durChapterTime = 10L, durChapterPos = 3)
    private val local = Book(bookUrl = "b", name = "Beta", durChapterTime = 20L, type = BookType.local)
    private val selected = UiControlState(isSelectionMode = true, selectedBookUrls = persistentSetOf("a"))

    @Test
    fun switchInvalidatesOldActionsBeforeRoomAndNeverPairsNewTitleWithOldList() = runBlocking {
        withTimeout(5_000L) {
            val queries = MutableStateFlow(ShelfQuery(groupId = 1L))
            val nextRoom = MutableSharedFlow<List<Book>>(replay = 1)
            val states = shelfProjections(queries, groups, booksForGroup = { group ->
                if (group == 1L) flowOf(listOf(first)) else nextRoom
            }).withControls(flowOf(selected)).produceIn(this)
            try {
                val old = states.receive()
                val frozen = checkNotNull(old.uiState.freezeDeleteSelection())
                assertEquals("甲", old.uiState.selectedGroupName)
                assertTrue(frozen.isCurrent(old.projection, queries.value, selected))

                queries.value = ShelfQuery(groupId = 2L)
                assertFalse(checkNotNull(old.projection).isCurrent(queries.value))
                assertFalse(frozen.isCurrent(old.projection, queries.value, selected))
                val loading = states.receive()
                assertTrue(loading.uiState.isLoading)
                assertEquals("乙", loading.uiState.selectedGroupName)
                assertEquals(0, loading.uiState.totalVisibleCount)
                assertTrue(loading.uiState.selectedBookUrls.isEmpty())
                assertNull(loading.uiState.continueReadingBook)
                assertNull(loading.uiState.freezeDeleteSelection())

                nextRoom.emit(listOf(local))
                val ready = states.receive()
                assertTrue(checkNotNull(ready.projection).isCurrent(queries.value))
                assertEquals("乙", ready.uiState.selectedGroupName)
                assertEquals(2L, ready.uiState.groups.single { it.isSelected }.groupId)
                assertEquals(setOf("b"), checkNotNull(ready.projection).visibleUrls)
                assertTrue(ready.uiState.selectedBookUrls.isEmpty())
            } finally {
                states.cancel()
            }
        }
    }

    @Test
    fun controlsReuseProjectionAndFiltersKeepRealProgressHeroEvenWhenHidden() = runBlocking {
        withTimeout(5_000L) {
            val queries = MutableStateFlow(ShelfQuery(groupId = 1L))
            val controls = MutableStateFlow(UiControlState())
            val room = MutableSharedFlow<List<Book>>(replay = 1)
            room.emit(listOf(first, local))
            var sorts = 0
            val states = shelfProjections(queries, groups, { room }, nowMillis = {
                sorts++
                100L
            }).withControls(controls).produceIn(this)
            try {
                val initial = states.receive()
                assertEquals("a", initial.uiState.continueReadingBook?.bookUrl)
                controls.value = selected.copy(activeOverlay = BookshelfOverlay.BatchActionSheet)
                val checked = states.receive()
                assertEquals(setOf("a"), checked.uiState.selectedBookUrls)
                assertSame(initial.projection, checked.projection)
                controls.value = selected.copy(
                    isLeftHanded = true, amoledPureBlack = true, wideDockAlignment = WideDockAlignment.LEFT,
                    wideGridColumns = 4, refreshPendingCount = 3, recentSearchHistory = listOf("test"),
                )
                val changed = states.receive()
                assertTrue(changed.uiState.isRefreshing)
                assertSame(initial.projection, changed.projection)
                assertSame(initial.uiState.activeBooks, changed.uiState.activeBooks)
                controls.value = selected.copy(batchRunning = true)
                assertTrue(states.receive().uiState.batchRunning)
                val message = checkNotNull(DeleteResult(1, 0, 1).errorMessage)
                controls.value = selected.copy(batchError = message)
                val failed = states.receive()
                assertEquals(message, failed.uiState.batchError)
                assertFalse(failed.uiState.batchRunning)
                assertSame(initial.projection, failed.projection)
                assertEquals(1, sorts)

                queries.value = queries.value.copy(quickFilter = QuickFilter.LOCAL)
                val filtered = states.receive().uiState
                assertEquals("b", filtered.activeBooks.single().bookUrl)
                assertTrue(filtered.selectedBookUrls.isEmpty())
                assertSame(initial.uiState.continueReadingBook, filtered.continueReadingBook)
                queries.value = queries.value.copy(search = "nothing")
                val empty = states.receive().uiState
                assertEquals(0, empty.totalVisibleCount)
                assertEquals("a", empty.continueReadingBook?.bookUrl)
                assertEquals(1, sorts)

                // Book.equals is URL-only. A real Room emission must still update the Hero.
                room.emit(listOf(first, local.copy(durChapterIndex = 1)))
                assertEquals("b", states.receive().uiState.continueReadingBook?.bookUrl)
                assertEquals(2, sorts)
            } finally {
                states.cancel()
            }
        }
    }

    private fun selectedState(vararg books: Book): BookshelfUiState {
        val (active, dormant) = partitionBooksIntoTiers(books.toList(), nowMillis = 100L)
        return BookshelfUiState(
            activeBooks = active.toImmutableList(),
            dormantBooks = dormant.toImmutableList(),
            selectedBookUrls = books.map { it.bookUrl }.toImmutableSet(),
            isLoading = false,
            isSelectionMode = true,
        )
    }

    @Test
    fun selectionIsPrunedAcrossBothTiersAndDoesNotReturnWithReappearingBooks() {
        val dormant = first.copy(durChapterTime = -DEFAULT_ACTIVE_WINDOW_MILLIS)
        val full = ShelfProjection(ShelfQuery(), listOf(dormant, local), selectedState(dormant, local))
        val all = selected.withSelection(full.visibleUrls)
        val confirmation = checkNotNull(full.content.freezeDeleteSelection())
        assertEquals(2, confirmation.targets.size)
        assertTrue(confirmation.hasLocal)
        assertTrue(confirmation.isCurrent(full, ShelfQuery(), all))

        val partial = ShelfProjection(ShelfQuery(), listOf(first), selectedState(first))
        val pruned = partial.pruneSelection(all)
        assertEquals(setOf("a"), pruned.selectedBookUrls)
        assertFalse(confirmation.isCurrent(partial, ShelfQuery(), pruned))
        assertEquals(setOf("a"), full.pruneSelection(pruned).selectedBookUrls)

        val empty = ShelfProjection(ShelfQuery(), emptyList(), selectedState())
        val cleared = empty.pruneSelection(pruned.copy(activeOverlay = BookshelfOverlay.BatchGroupPicker))
        assertFalse(cleared.isSelectionMode)
        assertTrue(cleared.selectedBookUrls.isEmpty())
        assertEquals(BookshelfOverlay.None, cleared.activeOverlay)
    }

    @Test
    fun dialogAndExecutionShareFrozenVisibleTargetsAndNeverUpgradeToOriginalDeletion() = runBlocking {
        val state = selectedState(first).copy(selectedBookUrls = persistentSetOf("a", "b"))
        val frozen = checkNotNull(state.freezeDeleteSelection())
        assertFalse(frozen.hasLocal)
        assertEquals(listOf("a"), frozen.targets.map { it.bookUrl })
        val target = frozen.targets.single()
        assertTrue(target.matchesForRemoval(first.copy(durChapterPos = 150)))
        assertFalse(target.matchesForRemoval(first.copy(type = BookType.local)))
        assertFalse(target.matchesForRemoval(first.copy(name = "replacement")))
        assertFalse(target.matchesForRemoval(first.copy(group = 2L)))
        assertFalse(target.matchesForRemoval(first.copy(type = BookType.notShelf)))

        val changed = ShelfProjection(ShelfQuery(), listOf(first, local), selectedState(first, local))
        val newSelection = selected.copy(selectedBookUrls = persistentSetOf("b"))
        assertFalse(frozen.isCurrent(changed, ShelfQuery(), newSelection))
        assertFalse(frozen.isCurrent(changed, ShelfQuery(search = "Beta"), selected))
        val cleaned = mutableListOf<Pair<String, Boolean>>()
        val result = frozen.execute(
            deleteOriginal = true,
            remove = { RemovedBook(first.copy(bookUrl = it.bookUrl), null) },
            cleanup = { removed, original -> cleaned.add(removed.book.bookUrl to original) },
            report = { _, e -> throw e },
        )
        assertEquals(listOf("a" to false), cleaned)
        assertNull(result.errorMessage)
        assertNull(state.copy(selectedBookUrls = persistentSetOf("b")).freezeDeleteSelection())
    }

    @Test
    fun waitsForCleanupAndDistinguishesFailedRemovalFromFailedCleanup() = runBlocking {
        withTimeout(5_000L) {
            val third = first.copy(bookUrl = "c", name = "Gamma")
            val frozen = checkNotNull(selectedState(first, local, third).freezeDeleteSelection())
            assertTrue(frozen.hasLocal)
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val cleaned = mutableListOf<String>()
            val reported = mutableListOf<String>()
            val result = async {
                frozen.execute(
                    deleteOriginal = true,
                    remove = { target ->
                        if (target.bookUrl == "a") error("transaction rollback")
                        RemovedBook(if (target.isLocal) local else third, null)
                    },
                    cleanup = { removed, original ->
                        cleaned.add(removed.book.bookUrl)
                        if (original) throw IOException("provider denied deletion")
                        started.complete(Unit)
                        release.await()
                    },
                    report = { target, _ -> reported.add(target.bookUrl) },
                )
            }
            started.await()
            assertFalse(result.isCompleted)
            release.complete(Unit)
            val outcome = result.await()
            assertEquals(DeleteResult(total = 3, notRemoved = 1, cleanupFailed = 1), outcome)
            assertTrue(checkNotNull(outcome.errorMessage).contains("2 / 3"))
            assertEquals(setOf("b", "c"), cleaned.toSet())
            assertEquals(setOf("a", "b"), reported.toSet())
        }
    }

    @Test
    fun fullFailureIsReportedAndCancellationIsNotAResult() = runBlocking {
        val frozen = checkNotNull(selectedState(first).freezeDeleteSelection())
        val result = frozen.execute(
            deleteOriginal = false,
            remove = { error("database failure") },
            cleanup = { _, _ -> fail("cleanup without commit") },
            report = { _, error -> assertEquals("database failure", error.message) },
        )
        assertEquals(1, result.notRemoved)
        assertNotNull(result.errorMessage)
        try {
            frozen.execute(
                deleteOriginal = false,
                remove = { throw CancellationException("cancel") },
                cleanup = { _, _ -> fail("cleanup after cancellation") },
                report = { _, _ -> fail("reported cancellation as failure") },
            )
            fail("expected cancellation")
        } catch (cancelled: CancellationException) {
            assertEquals("cancel", cancelled.message)
        }
    }
}
