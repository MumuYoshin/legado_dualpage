package io.legado.app.ui.book.changesource

import org.junit.Assert.assertEquals
import org.junit.Test

class ChangeBookSourceExpressiveStateTest {

    @Test
    fun `filteredCandidates filters case-insensitively by originName and latestChapterTitle`() {
        val state = ChangeBookSourceExpressiveState(
            query = "biquge",
            candidates = listOf(
                ChangeSourceCandidate("1", "u1", "Biquge Main", "Ch 100"),
                ChangeSourceCandidate("2", "u2", "Other Source", "Ch 200 biquge mirror"),
                ChangeSourceCandidate("3", "u3", "Third Source", "Ch 50"),
            ),
        )

        assertEquals(listOf("1", "2"), state.filteredCandidates.map { it.id })
    }
}
