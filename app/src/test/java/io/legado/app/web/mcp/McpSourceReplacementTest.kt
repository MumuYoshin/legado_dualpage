package io.legado.app.web.mcp

import io.legado.app.data.entities.BookSource
import io.legado.app.model.jsSource.JsSourceUpsert
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class McpSourceReplacementTest {
    private val old = BookSource(
        bookSourceUrl = "https://example.test", bookSourceName = "old",
        enabled = false, customOrder = 7, lastUpdateTime = 123L,
    )
    private val sources = mutableMapOf(old.bookSourceUrl to old)
    private val events = mutableListOf<String>()

    private fun save(
        name: String = "new",
        url: String = old.bookSourceUrl,
        opened: String? = null,
        failAt: String? = null,
    ): BookSource = runBlocking {
        val source = McpSourceStore.parseDeclarative("""{"bookSourceUrl":"$url","bookSourceName":"$name"}""")
        JsSourceUpsert.persist(source, opened,
            transaction = { write ->
                val before = sources.toMap()
                events += "begin"
                try {
                    write()
                    check(failAt != "commit")
                    events += "commit"
                } catch (e: Throwable) {
                    sources.clear()
                    sources.putAll(before)
                    events += "rollback"
                    throw e
                }
            },
            find = { events += "find"; sources[it] },
            delete = { previous, renamed ->
                events += if (renamed) "rename" else "delete"
                assertSame(old, sources.remove(previous.bookSourceUrl))
            },
            insert = {
                events += "insert"
                sources[it.bookSourceUrl] = it
                check(failAt != "insert")
            },
            afterCommit = { previous, saved ->
                assertSame(old, previous)
                assertSame(saved, sources[url])
                events += "invalidate"
            },
        ) { previous ->
            events += "prepare"
            JsSourceUpsert.prepareForSave(source, previous, stamp = 456L)
        }
    }

    @Test
    fun `lookup and writes are atomic and cache invalidation follows commit`() {
        val saved = save()
        assertEquals(listOf("begin", "find", "prepare", "delete", "insert", "commit", "invalidate"), events)
        assertFalse(saved.enabled)
        assertEquals(7, saved.customOrder)
        assertEquals(456L, saved.lastUpdateTime)
    }

    @Test
    fun `reposting identical JSON does not rewrite check state or invalidate caches`() {
        assertSame(old, save(name = "old"))
        assertEquals(listOf("begin", "find", "prepare", "commit"), events)
        assertEquals(123L, old.lastUpdateTime)
    }

    @Test
    fun `failed insert or commit leaves old source and caches intact`() {
        for (failure in listOf("insert", "commit")) {
            events.clear()
            assertThrows(IllegalStateException::class.java) { save(failAt = failure) }
            assertEquals(listOf("begin", "find", "prepare", "delete", "insert", "rollback"), events)
            assertSame(old, sources[old.bookSourceUrl])
        }
    }

    @Test
    fun `failed URL change also restores the opened source`() {
        assertThrows(IllegalStateException::class.java) {
            save(url = "https://other.test", opened = old.bookSourceUrl, failAt = "insert")
        }
        assertEquals(listOf("begin", "find", "find", "prepare", "rename", "insert", "rollback"), events)
        assertSame(old, sources.values.single())
    }
}
