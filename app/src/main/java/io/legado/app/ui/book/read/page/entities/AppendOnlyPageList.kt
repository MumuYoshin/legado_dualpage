package io.legado.app.ui.book.read.page.entities

/**
 * One layout writer, any number of readers. Each snapshot fixes both the array and
 * its readable prefix. Slots in that prefix are never overwritten, even on growth.
 * The volatile publication also makes the completed page visible to readers.
 */
internal class AppendOnlyPageList<T : Any> {
    private var elements = arrayOfNulls<Any>(8)

    @Volatile
    var snapshot: List<T> = emptyList()
        private set

    fun append(page: T) {
        val index = snapshot.size
        if (index == elements.size) elements = elements.copyOf(index * 2)
        elements[index] = page
        snapshot = Snapshot(elements, index + 1)
    }

    private class Snapshot<T : Any>(
        private val elements: Array<Any?>,
        override val size: Int,
    ) : AbstractList<T>(), RandomAccess {
        @Suppress("UNCHECKED_CAST") // Only append(T) writes these slots.
        override fun get(index: Int): T {
            if (index < 0 || index >= size) {
                throw IndexOutOfBoundsException("index: $index, size: $size")
            }
            return elements[index] as T
        }
    }
}
