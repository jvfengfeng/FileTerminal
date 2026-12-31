package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch350NotificationUiTest {
    @Test fun displaySourceNameRegression() {
        // 第346与250批口径回归：短名原样、长名 28 字省略号开头保短扩展名
        assertEquals("short.zip", FileJobNotificationRules.displaySourceName("short.zip"))
        val shown = FileJobNotificationRules.displaySourceName("a".repeat(40) + ".zip")
        assertEquals(28, shown.length)
        assertEquals("…" + "a".repeat(23) + ".zip", shown)
    }
    @Test fun progressDedupRegression() {
        // 第250批：多文件正文只报当前尾段名、总数只由标题承载
        assertEquals("b.txt", FileJobNotificationRules.multiFileProgressText("dir/b.txt", 3, 1))
        assertEquals("", FileJobNotificationRules.multiFileProgressText("dir/b.txt", 1, 0))
        assertEquals("c.txt", FileJobNotificationRules.extractProgressText("a/b/c.txt"))
    }
    @Test fun clampedProgressRegression() {
        // 第296批：超总量与负值钳制回归，进度条与正文字节同源不双报不同数
        assertEquals(Pair(100, 100), FileJobNotificationRules.clampedProgress(100L, 150L))
        assertEquals(Pair(0, 0), FileJobNotificationRules.clampedProgress(-5L, -1L))
        assertTrue(FileJobNotificationRules.scaledProgress(100L, 50L).second == 50)
    }
}
