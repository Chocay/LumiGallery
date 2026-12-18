package com.chocay.lumigallery.ui.screens

import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.TimeSource
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoGridDedupTest {

    private fun photo(path: String): PhotoItem = PhotoItem(
        file = File(path),
        exifTime = LocalDateTime.of(2026, 12, 1, 12, 0, 18),
        mediaModify = LocalDateTime.of(2026, 12, 1, 12, 0, 18),
        hasGps = false,
        guessTime = null,
        guessSource = TimeSource.NONE,
        guessNote = null,
        writable = true
    )

    @Test
    fun buildGridEntriesDeduplicatesDuplicatePathsAndHeaders() {
        val p1 = photo("/storage/emulated/0/Pictures/QQ/IMG_20261201_120018.jpg")
        val p1Dup = photo("/storage/emulated/0/Pictures/QQ/IMG_20261201_120018.jpg")
        val p2 = photo("/storage/emulated/0/Pictures/QQ/IMG_20261201_120019.jpg")

        val entries = buildGridEntries(
            listOf(
                "2026年12月" to listOf(p1, p1Dup, p2),
                "2026年12月" to listOf(p1)
            )
        )

        val keys = entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        val cells = entries.filterIsInstance<GridEntry.Cell>()
        assertEquals(2, cells.size)
        val headers = entries.filterIsInstance<GridEntry.Header>()
        assertEquals(1, headers.size)
        assertEquals(2, headers.single().count)
    }
}
