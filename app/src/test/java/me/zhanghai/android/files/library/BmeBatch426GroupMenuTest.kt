package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B426 group card and detail count single source. Hand computed.
class BmeBatch426GroupMenuTest {

    @Test fun groupCardLineUnified() {
        // lineOf: finished>0 appends suffix; total 0 plain
        assertEquals("共 5 项 · 已读完 2", GroupStats.groupCardLine426(GroupStats.Count(5, 2)))
        assertEquals("共 5 项", GroupStats.groupCardLine426(GroupStats.Count(5, 0)))
        assertEquals("共 0 项", GroupStats.groupCardLine426(GroupStats.Count(0, 0)))
        assertEquals("共 12 项 · 已读完 12", GroupStats.groupCardLine426(GroupStats.Count(12, 12)))
    }

    @Test fun groupDetailTitleUnified() {
        assertEquals("我的分组（共 5 项 · 已读完 2）", GroupStats.groupDetailTitle426("我的分组", GroupStats.Count(5, 2)))
        assertEquals("分组（共 0 项）", GroupStats.groupDetailTitle426("  ", GroupStats.Count(0, 0)))
        assertEquals("分组（共 3 项）", GroupStats.groupDetailTitle426("", GroupStats.Count(3, 0)))
        assertEquals("A（共 1 项）", GroupStats.groupDetailTitle426(" A ", GroupStats.Count(1, 0)))
    }

    @Test fun countsRegressionAndScope() {
        assertEquals("共 5 项 · 已读完 2", GroupStats.lineOf(GroupStats.Count(5, 2)))
        assertEquals("共 0 项", GroupStats.lineOf(GroupStats.Count(0, 0)))
        assertEquals(40, GroupStats.percentOf(GroupStats.Count(5, 2)))
        assertEquals("未分组：2 项（共 9 项）", UngroupedStats.lineOf(UngroupedStats.Count(9, 2)))
        assertEquals("未分组 0 项", UngroupedStats.lineOf(UngroupedStats.Count(0, 0)))
        assertTrue(GroupStats.scopedCounts(emptyList(), "vault").total == 0)
        assertFalse(GroupStats.groupDetailTitle426("x", GroupStats.Count(1, 0)).contains("共1本"))
    }
}
