package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch346CreateCompressUiTest {
    @Test fun jobErrorDetailShortUnchanged() {
        assertEquals(120, FileJobNotificationRules.MAX_JOB_ERROR_CHARS)
        assertEquals("", FileJobNotificationRules.jobErrorDetail346(null))
        assertEquals("", FileJobNotificationRules.jobErrorDetail346("  "))
        assertEquals("short error", FileJobNotificationRules.jobErrorDetail346("  short error  "))
        assertEquals("x".repeat(120), FileJobNotificationRules.jobErrorDetail346("x".repeat(120)))
    }
    @Test fun jobErrorDetailClampsLong() {
        // 第346批：超 120 字首 59 加省略号加尾 60 共 120 字（与第341批同口径），短串原样
        val long = "java.io.IOException: " + "y".repeat(200)
        val clamped = FileJobNotificationRules.jobErrorDetail346(long)
        assertEquals(120, clamped.length)
        assertTrue(clamped.startsWith("java.io.IOException: "))
        assertTrue(clamped.endsWith("y".repeat(60)))
        val over121 = FileJobNotificationRules.jobErrorDetail346("x".repeat(121))
        assertEquals(120, over121.length)
        assertEquals("x".repeat(59) + "…" + "x".repeat(60), over121)
    }
    @Test fun archiveTargetNameClampRegression() {
        // 压缩目标名经既有 displaySourceName 截断（28 字省略号开头保短扩展名），单文件标题两名均钳制
        assertEquals("short.zip", FileJobNotificationRules.displaySourceName("short.zip"))
        val longTarget = "a".repeat(40) + ".zip"
        val shown = FileJobNotificationRules.displaySourceName(longTarget)
        assertEquals(28, shown.length)
        assertTrue(shown.startsWith("…"))
        assertTrue(shown.endsWith(".zip"))
        assertEquals("…" + "a".repeat(23) + ".zip", shown)
        // 既有进度去重口径不变（第250批）：多文件正文只报尾段名
        assertEquals("b.txt", FileJobNotificationRules.multiFileProgressText("dir/b.txt", 3, 1))
    }
}
