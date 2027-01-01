package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第454批 大文件清理与重复文件界面 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch454CleanDuplicateUiTest {

    @Test fun groupHeadLine() {
        // 只报单文件大小与份数，不再尾拼组级可释放（与顶部已选可释放同数双显的根源）
        assertEquals("2.0 MB · 3 个文件", CleanSummaryDedup.duplicateGroupHeadLine(2097152L, 3) { DuplicateFiles.formatSize(it) })
        assertEquals("0 B · 1 个文件", CleanSummaryDedup.duplicateGroupHeadLine(0L, 1) { DuplicateFiles.formatSize(it) })
        // 负数钳零：大小负回0B、份数负回0
        assertEquals("0 B · 0 个文件", CleanSummaryDedup.duplicateGroupHeadLine(-5L, -2) { DuplicateFiles.formatSize(it) })
        // 回归：组级可释放字段本身不变，顶部汇总仍是已选量口径
        assertEquals("共 3 组", CleanSummaryDedup.groupsLineGroupedOnly(3))
    }

    @Test fun displayPathMiddleTruncate() {
        // 短路径原样；空与空白回空串
        assertEquals("/a/b/c.txt", CleanSummaryDedup.displayPath454("/a/b/c.txt", 56))
        assertEquals("", CleanSummaryDedup.displayPath454("", 56))
        assertEquals("", CleanSummaryDedup.displayPath454("   ", 56))
        assertEquals("", CleanSummaryDedup.displayPath454(null, 56))
        // 恰界56字原样；57字中截为首27尾28共56且尾部目录与文件名保留
        val exact56 = "a".repeat(27) + "/" + "b".repeat(15) + "/file-1234.txt"
        assertEquals(56, exact56.length)
        assertEquals(exact56, CleanSummaryDedup.displayPath454(exact56, 56))
        val long57 = "a".repeat(28) + "/" + "b".repeat(15) + "/file-1234.txt"
        assertEquals(57, long57.length)
        val shown = CleanSummaryDedup.displayPath454(long57, 56)
        assertEquals(56, shown.length)
        assertEquals(long57.substring(0, 27) + "…" + long57.substring(29), shown)
        assertTrue(shown.endsWith("/file-1234.txt"))
        // 与第449批同算法对照：上限8时首3尾4
        val short = CleanSummaryDedup.displayPath454("0123456789ABC", 8)
        assertEquals(8, short.length)
        assertEquals("012…9ABC", short)
    }

    @Test fun existingRegression() {
        // 第85与244批顶部行与空状态回归不变
        assertEquals("已选 2 项 · 可释放 3.0 MB · 共 5 项", CleanSummaryDedup.topLine(2, 3145728L, 5) { MediaSize.format(it) })
        assertEquals("点击顶部「扫描」开始。", CleanSummaryDedup.emptyLine(false, false))
        assertEquals("没有不小于所选阈值的文件。可换更大阈值或点「扫描」重扫。", CleanSummaryDedup.emptyLine(true, false))
        // 重复文件既有汇总与保留口径不变
        assertEquals(0L, DuplicateFiles.totalReclaimable(emptyList()))
    }
}
