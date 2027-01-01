package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第438批 文件操作进度与冲突弹窗 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch438FileJobUiTest {

    @Test fun errorNameTruncatesKeepingExtension() {
        // 空与空白回空串
        assertEquals("", FileJobNotificationRules.errorDisplayName438(null))
        assertEquals("", FileJobNotificationRules.errorDisplayName438(""))
        assertEquals("", FileJobNotificationRules.errorDisplayName438("  "))
        // 短名原样
        assertEquals("a.txt", FileJobNotificationRules.errorDisplayName438("a.txt"))
        // 28字恰界原样
        assertEquals("b".repeat(28), FileJobNotificationRules.errorDisplayName438("b".repeat(28)))
        // 29字省略后共28字以省略号开头
        val capped29 = FileJobNotificationRules.errorDisplayName438("b".repeat(29))
        assertEquals("…" + "b".repeat(27), capped29)
        assertEquals(28, capped29.length)
        // 长名保扩展名：42字主名加点txt共46字，截为省略号加尾23字主名加扩展共28字
        val longName = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEF.txt"
        assertEquals(46, longName.length)
        val cappedLong = FileJobNotificationRules.errorDisplayName438(longName)
        assertEquals("…tuvwxyz0123456789ABCDEF.txt", cappedLong)
        assertEquals(28, cappedLong.length)
        assertTrue(cappedLong.endsWith(".txt"))
        // 无扩展长名截尾28字
        val noExt = "noext" + "x".repeat(30)
        assertEquals(28, FileJobNotificationRules.errorDisplayName438(noExt).length)
    }

    @Test fun errorDetail120Regression() {
        // 第346批回归：120字内原样（trim后），超限首59加省略号加尾60共120字
        assertEquals("", FileJobNotificationRules.jobErrorDetail346(null))
        assertEquals("java.io.IOException: Permission denied", FileJobNotificationRules.jobErrorDetail346("  java.io.IOException: Permission denied  "))
        assertEquals(120, FileJobNotificationRules.jobErrorDetail346("x".repeat(120)).length)
        val capped = FileJobNotificationRules.jobErrorDetail346("E".repeat(130))
        assertEquals("E".repeat(59) + "…" + "E".repeat(60), capped)
        assertEquals(120, capped.length)
        assertEquals(120, FileJobNotificationRules.jobErrorDetail346("x".repeat(121)).length)
    }

    @Test fun conflictButtonLabelEchoesApplyAll() {
        // 勾选且非改名：基础文加分隔加全部后缀
        assertEquals("替换 · 全部", FileJobNotificationRules.conflictButtonLabel438("替换", true, false, "全部"))
        assertEquals(7, FileJobNotificationRules.conflictButtonLabel438("替换", true, false, "全部").length)
        assertEquals("跳过 · 全部", FileJobNotificationRules.conflictButtonLabel438("跳过", true, false, "全部"))
        // 未勾选回基础文
        assertEquals("替换", FileJobNotificationRules.conflictButtonLabel438("替换", false, false, "全部"))
        // 改名态忽略勾选
        assertEquals("重命名", FileJobNotificationRules.conflictButtonLabel438("重命名", true, true, "全部"))
        // 后缀空或基础空不悬空分隔
        assertEquals("替换", FileJobNotificationRules.conflictButtonLabel438("替换", true, false, ""))
        assertEquals("", FileJobNotificationRules.conflictButtonLabel438("", true, false, "全部"))
        assertEquals("", FileJobNotificationRules.conflictButtonLabel438(null, true, false, "全部"))
        // 首尾空白修剪后拼接
        assertEquals("替换 · 全部", FileJobNotificationRules.conflictButtonLabel438(" 替换 ", true, false, " 全部 "))
    }

    @Test fun progressRegressions361And407() {
        // 第361批回归：标题总数不回退、计数单调、字节钳制不变
        assertEquals(10, FileJobNotificationRules.transferTitleTotal(10, 9))
        assertEquals(Pair(10, 7), FileJobNotificationRules.countProgressMonotonic(10, 3, 7))
        assertEquals(Pair(100L, 100L), FileJobNotificationRules.clampedByteText(100L, 150L))
        // 第407批回归：冲突行名与拼接口径不变
        assertEquals("原始文件 · a.txt", ZipArchiveRules.conflictRowLabel407("原始文件", "a.txt"))
        assertEquals(28, ZipArchiveRules.conflictRowName407("abcdefghijklmnopqrstuvwxyz0123456789.jpg").length)
    }
}
