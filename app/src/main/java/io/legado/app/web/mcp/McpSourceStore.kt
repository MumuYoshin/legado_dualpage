package io.legado.app.web.mcp

import io.legado.app.data.entities.BookSource
import io.legado.app.model.jsSource.JsSourceUpsert
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext

internal object McpSourceStore {

    suspend fun saveDeclarative(text: String): BookSource = withContext(IO) {
        JsSourceUpsert.withSaveLock {
            val source = parseDeclarative(text)
            JsSourceUpsert.persist(source) { old -> JsSourceUpsert.prepareForSave(source, old) }
        }
    }

    internal fun parseDeclarative(text: String): BookSource {
        require(text.toByteArray(Charsets.UTF_8).size <= JsSourceUpsert.MAX_SOURCE_BYTES) {
            "书源 JSON 不能超过 1 MiB"
        }
        val json = text.dropWhile { it.isWhitespace() || it == '\uFEFF' }
        val source = GSON.fromJsonObject<BookSource>(json).getOrThrow()
        require(source.bookSourceName.isNotBlank() && source.bookSourceUrl.isNotBlank()) {
            "源名称和 URL 不能为空"
        }
        require(source.mainJs.isNullOrBlank()) {
            "带 mainJs 的书源必须使用 format=js 提交脚本原文"
        }
        source.mainJs = null
        return source
    }
}
