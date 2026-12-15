package io.legado.app.ui.about

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadRecordSummaryTest {

    @Test
    fun summarizeReadRecordDurations_handlesEmptyAndAggregatedTotals() {
        val (emptyCount, emptyDuration) = summarizeReadRecordDurations(
            durationsMillis = emptyList(),
            useDays = false,
            showSeconds = true,
        )
        assertEquals(0, emptyCount)
        assertEquals("0秒", emptyDuration)

        val oneHour = 3_600_000L
        val (count, duration) = summarizeReadRecordDurations(
            durationsMillis = listOf(oneHour * 25, 60_000L * 5),
            useDays = true,
            showSeconds = false,
        )
        assertEquals(2, count)
        assertEquals("1天1小时5分钟", duration)
    }
}
