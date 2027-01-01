package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch387MediaMultiSelectTest {

    @Test fun batchBarCountText() {
        assertEquals("\u5df2\u9009 0 \u9879", TransientSelection.batchBarCountText387(0))
        assertEquals("\u5df2\u9009 3 \u9879", TransientSelection.batchBarCountText387(3))
        assertEquals(6, TransientSelection.batchBarCountText387(3).length)
        assertEquals("\u5df2\u9009 0 \u9879", TransientSelection.batchBarCountText387(-5))
    }

    @Test fun selectAllVisibilityAndLabelRegression() {
        assertTrue(TransientSelection.shouldShowSelectAll387(true, 3))
        assertFalse(TransientSelection.shouldShowSelectAll387(true, 0))
        assertFalse(TransientSelection.shouldShowSelectAll387(false, 3))
        assertEquals("\u53d6\u6d88\u5168\u9009", TransientSelection.selectAllLabel(true))
        assertEquals(4, TransientSelection.selectAllLabel(true).length)
        assertEquals("\u5168\u9009", TransientSelection.selectAllLabel(false))
        assertTrue(TransientSelection.isAllSelected(setOf("a", "b"), listOf("a", "b")))
        assertFalse(TransientSelection.isAllSelected(setOf("a"), listOf("a", "b")))
        assertFalse(TransientSelection.isAllSelected(emptySet(), emptyList()))
        // 全选并集回归：筛选外历史项保留、可见项并入
        assertEquals(setOf("x", "a", "b"), TransientSelection.selectAll(setOf("x"), listOf("a", "b")))
    }

    @Test fun statsVisibilityRegression() {
        // 第259批回归：多选时统计行不报总数（批量条计数唯一承载），非多选原样显示
        assertFalse(TransientSelection.shouldShowStatsText(true))
        assertTrue(TransientSelection.shouldShowStatsText(false))
    }
}
