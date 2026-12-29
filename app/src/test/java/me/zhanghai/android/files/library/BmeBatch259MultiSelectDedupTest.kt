package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch259MultiSelectDedupTest {

    @Test fun statsTextHiddenInMultiSelect() {
        // 多选时批量条已报已选计数，统计行隐藏不再报总数
        assertFalse(TransientSelection.shouldShowStatsText(true))
        // 非多选保留统计行总数口径
        assertTrue(TransientSelection.shouldShowStatsText(false))
    }

    @Test fun selectAllLabelMatchesAllSelected() {
        // 已全选时入口显取消语义，未全选显全选，与保险箱既有互斥口径一致
        assertEquals("取消全选", TransientSelection.selectAllLabel(true))
        assertEquals("全选", TransientSelection.selectAllLabel(false))
    }

    @Test fun isAllSelectedGatesLabel() {
        // 与标签同源：可见集非空且全含才算全选，空可见集不误报全选
        assertTrue(TransientSelection.isAllSelected(setOf("a", "b"), listOf("a", "b")))
        assertFalse(TransientSelection.isAllSelected(setOf("a"), listOf("a", "b")))
        assertFalse(TransientSelection.isAllSelected(emptySet(), emptyList()))
    }
}
