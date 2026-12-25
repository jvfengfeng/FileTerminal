package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSpentAndCoverTest {
    @Test fun formatSpent() {
        assertEquals("0秒", MediaLibraryQuery.formatSpent(0))
        assertEquals("30秒", MediaLibraryQuery.formatSpent(30_000))
        assertEquals("5分钟", MediaLibraryQuery.formatSpent(5 * 60_000L))
        assertEquals("1小时5分", MediaLibraryQuery.formatSpent(65 * 60_000L))
        assertEquals("0秒", MediaLibraryQuery.formatSpent(-100))
    }

    @Test fun clampSpentDelta() {
        assertEquals(0L, MediaLibraryQuery.clampSpentDelta(-5))
        assertEquals(1000L, MediaLibraryQuery.clampSpentDelta(1000))
        assertEquals(60_000L, MediaLibraryQuery.clampSpentDelta(999_999))
    }

    @Test fun statsSumSpent() {
        val e1 = MediaEntry(MediaItem("f:/a", "novel", "A", 1, spentMs = 60_000), null)
        val e2 = MediaEntry(MediaItem("f:/b", "novel", "B", 2, spentMs = 120_000), null)
        assertEquals(180_000L, MediaLibraryQuery.stats(listOf(e1, e2)).totalSpentMs)
    }

    @Test fun coverFileNameSanitized() {
        val local = MediaLibrary.coverFileName("f:/sdcard/a b.jpg")
        assertTrue(local.endsWith(".jpg"))
        assertTrue(!local.contains("/"))
        val vault = MediaLibrary.coverFileName("v:abc-123")
        assertTrue(vault.endsWith(".enc"))
    }
}
