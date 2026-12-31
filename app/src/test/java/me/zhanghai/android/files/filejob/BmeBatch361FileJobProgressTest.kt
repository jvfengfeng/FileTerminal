package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch361FileJobProgressTest {

    @Test fun titleTotalKeepsOriginalAfterSkip() {
        assertEquals(10, FileJobNotificationRules.transferTitleTotal(10, 10))
        assertEquals(10, FileJobNotificationRules.transferTitleTotal(10, 9))
        assertEquals(10, FileJobNotificationRules.transferTitleTotal(10, 1))
        assertEquals(0, FileJobNotificationRules.transferTitleTotal(0, 0))
        assertEquals(5, FileJobNotificationRules.transferTitleTotal(0, 5))
        assertEquals(0, FileJobNotificationRules.transferTitleTotal(-3, -1))
        assertEquals(7, FileJobNotificationRules.transferTitleTotal(-1, 7))
    }

    @Test fun byteProgressMonotonicHoldsAndClamps() {
        assertEquals(Pair(100, 40), FileJobNotificationRules.byteProgressMonotonic(100L, 40L, 0))
        assertEquals(Pair(100, 60), FileJobNotificationRules.byteProgressMonotonic(100L, 40L, 60))
        assertEquals(Pair(90, 90), FileJobNotificationRules.byteProgressMonotonic(90L, 40L, 95))
        assertEquals(Pair(100, 40), FileJobNotificationRules.byteProgressMonotonic(100L, 40L, -5))
        assertEquals(Pair(0, 0), FileJobNotificationRules.byteProgressMonotonic(-5L, 3L, 10))
        assertEquals(Pair(100, 100), FileJobNotificationRules.byteProgressMonotonic(100L, 150L, 0))
        assertEquals(Pair(100, 80), FileJobNotificationRules.byteProgressMonotonic(100L, 80L, 80))
    }

    @Test fun countProgressMonotonicHoldsAndClamps() {
        assertEquals(Pair(10, 3), FileJobNotificationRules.countProgressMonotonic(10, 3, 0))
        assertEquals(Pair(10, 7), FileJobNotificationRules.countProgressMonotonic(10, 3, 7))
        assertEquals(Pair(9, 9), FileJobNotificationRules.countProgressMonotonic(9, 3, 12))
        assertEquals(Pair(0, 0), FileJobNotificationRules.countProgressMonotonic(0, 5, 8))
        assertEquals(Pair(10, 0), FileJobNotificationRules.countProgressMonotonic(10, -2, -1))
        assertEquals(Pair(10, 10), FileJobNotificationRules.countProgressMonotonic(10, 99, 0))
    }

    @Test fun clampedByteTextMatchesBarBounds() {
        assertEquals(Pair(40L, 100L), FileJobNotificationRules.clampedByteText(100L, 40L))
        assertEquals(Pair(100L, 100L), FileJobNotificationRules.clampedByteText(100L, 150L))
        assertEquals(Pair(0L, 0L), FileJobNotificationRules.clampedByteText(-5L, 3L))
        assertEquals(Pair(0L, 100L), FileJobNotificationRules.clampedByteText(100L, -3L))
    }

    @Test fun multiFileTextTruncatesLongTailName() {
        assertEquals("a.txt", FileJobNotificationRules.multiFileProgressText("a.txt", 10, 1))
        assertEquals("b.txt", FileJobNotificationRules.multiFileProgressText("dir/b.txt", 3, 1))
        // 长尾段名经 displaySourceName 截断：主名 36 字加扩展 .txt 共 4 字，headLength 为 28 减 4 减 1 等于 23，总长 28
        val longName = "abcdefghijklmnopqrstuvwxyz0123456789.txt"
        val shown = FileJobNotificationRules.multiFileProgressText(longName, 3, 1)
        assertEquals(28, shown.length)
        assertEquals(true, shown.endsWith(".txt"))
        assertEquals(
            "\u2026" + longName.substringBeforeLast('.').takeLast(23) + ".txt",
            shown
        )
    }
}
