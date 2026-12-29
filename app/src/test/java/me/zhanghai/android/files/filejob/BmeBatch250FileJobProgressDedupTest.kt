package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch250FileJobProgressDedupTest {

    @Test fun multiFileProgressTextShowsCurrentTailName() {
        assertEquals("b.txt", FileJobNotificationRules.multiFileProgressText("dir/b.txt", 3, 1))
        assertEquals("b.txt", FileJobNotificationRules.multiFileProgressText("dir\\b.txt", 3, 1))
        assertEquals("", FileJobNotificationRules.multiFileProgressText(null, 3, 1))
        assertEquals("", FileJobNotificationRules.multiFileProgressText("", 3, 1))
        assertEquals("", FileJobNotificationRules.multiFileProgressText("a.txt", 1, 0))
        assertEquals("", FileJobNotificationRules.multiFileProgressText("a.txt", 0, 0))
        // 既有 extractProgressText 同口径复核
        assertEquals("c.dat", FileJobNotificationRules.extractProgressText("/x/y/c.dat"))
    }

    @Test fun displaySourceNameShortAndLimit() {
        assertEquals("", FileJobNotificationRules.displaySourceName(null))
        assertEquals("", FileJobNotificationRules.displaySourceName("   "))
        assertEquals("a.txt", FileJobNotificationRules.displaySourceName("a.txt"))
        val exact = "1234567890123456789012345678"
        assertEquals(28, exact.length)
        assertEquals(exact, FileJobNotificationRules.displaySourceName(exact))
        val over = "12345678901234567890123456789"
        assertEquals(29, over.length)
        assertEquals("\u2026345678901234567890123456789", FileJobNotificationRules.displaySourceName(over))
        assertEquals(28, FileJobNotificationRules.displaySourceName(over).length)
    }

    @Test fun displaySourceNameKeepsShortExtension() {
        // 长名带 .jpg(扩展含点 4 字)：headLength=28-4-1=23，取尾 23 字加扩展，总长 1+23+4=28
        val name = "abcdefghijklmnopqrstuvwxyz0123456789.jpg"
        val shown = FileJobNotificationRules.displaySourceName(name)
        assertEquals(28, shown.length)
        assertTrue(shown.startsWith("\u2026"))
        assertTrue(shown.endsWith(".jpg"))
        assertEquals("\u2026" + name.substringBeforeLast('.').takeLast(23) + ".jpg", shown)
        // 无扩展名长名：省略号加尾 27 字
        val noExt = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEF"
        assertEquals("\u2026" + noExt.takeLast(27), FileJobNotificationRules.displaySourceName(noExt))
        // 超长扩展(>8)按无扩展口径
        val longExt = "abcdefghijklmnopqrstuvwxyz01.123456789"
        assertEquals("\u2026" + longExt.takeLast(27), FileJobNotificationRules.displaySourceName(longExt))
        // 既有结构化反馈与缩放复核
        assertTrue(FileJobNotificationRules.isStructuredFeedback("文件任务失败，请稍后重试"))
        assertFalse(FileJobNotificationRules.isStructuredFeedback("java.io.IOException: No space"))
        assertEquals(Pair(100, 40), FileJobNotificationRules.scaledProgress(100L, 40L))
    }
}
