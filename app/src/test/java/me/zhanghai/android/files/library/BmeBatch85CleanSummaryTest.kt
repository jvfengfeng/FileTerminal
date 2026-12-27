package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch85CleanSummaryTest {

    private fun fmt(bytes: Long): String = MediaSize.format(bytes)

    @Test fun topLineDedup() {
        // 1024L -> 1.0 KB（MediaSize.format 一位小数 1024 进制）
        assertEquals("已选 2 项 · 可释放 1.0 KB · 共 5 项", CleanSummaryDedup.topLine(2, 1024L, 5) { fmt(it) })
        assertEquals("已选 0 项 · 可释放 0 B · 共 5 项", CleanSummaryDedup.topLine(0, 0L, 5) { fmt(it) })
        // 无候选：只前段（total<=0 不拼「共 0 项」与下一行重复）
        assertEquals("已选 0 项 · 可释放 0 B", CleanSummaryDedup.topLine(0, 0L, 0) { fmt(it) })
        // 负数钳 0
        assertEquals("已选 0 项 · 可释放 0 B · 共 5 项", CleanSummaryDedup.topLine(-1, -8L, 5) { fmt(it) })
        // 1048576 -> 1.0 MB
        assertEquals("已选 1 项 · 可释放 1.0 MB · 共 3 项", CleanSummaryDedup.topLine(1, 1048576L, 3) { fmt(it) })
    }

    @Test fun groupsLineDedup() {
        assertEquals("共 3 组 · 5 项", CleanSummaryDedup.groupsLine(3, 5))
        assertEquals("共 3 组", CleanSummaryDedup.groupsLine(3, 0))
        assertEquals("", CleanSummaryDedup.groupsLine(0, 5))
        assertEquals("", CleanSummaryDedup.groupsLine(-1, -2))
    }

    @Test fun emptyLineAndNoRepeat() {
        assertEquals("", CleanSummaryDedup.emptyLine(true, true))
        assertEquals("", CleanSummaryDedup.emptyLine(false, true))
        assertEquals("点击顶部「扫描」开始。", CleanSummaryDedup.emptyLine(false, false))
        assertEquals("没有不小于所选阈值的文件。可换更大阈值或点「扫描」重扫。", CleanSummaryDedup.emptyLine(true, false))
        // 顶部行只报一次已选：不含「组」字（分组数只在底部行）
        assertTrue(!CleanSummaryDedup.topLine(1, 1024L, 5) { fmt(it) }.contains("组"))
        assertTrue(!CleanSummaryDedup.groupsLine(3, 5).contains("已选"))
    }
}