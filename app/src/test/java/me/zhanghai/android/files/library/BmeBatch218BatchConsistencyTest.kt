package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第218批：批量操作部分失败提示口径与全选口径纯逻辑单测（断言手工复算）。 */
class BmeBatch218BatchConsistencyTest {

    @Test fun instantBatchActionsReportSkipped() {
        // 批量条即时操作（收藏已读类）与对话框同走 BatchEditReport：实际变更与已选总数差额为未生效数
        assertEquals("收藏：已更新 2 项，1 项未生效（共 3 项）", BatchEditReport.line("收藏", 3, 2, 1))
        assertEquals("标记未读：0 项变更（共 4 项，4 项未生效）", BatchEditReport.line("标记未读", 4, 0, 4))
        assertEquals("取消收藏：已更新 5 项", BatchEditReport.line("取消收藏", 5, 5, 0))
    }

    @Test fun removeAndClearProgressReportActual() {
        // 移出媒体库只计实际移除的登记条目，清进度只计实际有进度记录的条目，与调用方差额口径一致
        assertEquals("移出媒体库：已更新 2 项，1 项未生效（共 3 项）", BatchEditReport.line("移出媒体库", 3, 2, 1))
        assertEquals("清除进度：已更新 1 项，2 项未生效（共 3 项）", BatchEditReport.line("清除进度", 3, 1, 2))
        assertEquals("清除进度：0 项变更（共 2 项，2 项未生效）", BatchEditReport.line("清除进度", 2, 0, 2))
        // 批量清进度纯逻辑：无进度条目不计数，但进度表其余记录原样保留
        val prog = listOf("f:a", "f:b", "f:c")
        assertEquals(2, BatchClearProgress.countWithProgress(prog, listOf("f:a", "f:c", "f:x")))
        assertEquals(0, BatchClearProgress.countWithProgress(emptyList(), listOf("f:a")))
    }

    @Test fun selectAllFilteredScopeBoundary() {
        // 筛选后全选口径：只并入当前可见集，筛选外历史已选保留，筛选外未选不并入
        val selected = setOf("a", "x")
        val visible = listOf("a", "b", "c")
        assertEquals(setOf("a", "x", "b", "c"), TransientSelection.selectAll(selected, visible))
        assertTrue(TransientSelection.isAllSelected(setOf("a", "b", "c", "x"), visible))
        assertFalse(TransientSelection.isAllSelected(setOf("a", "b"), visible))
        assertFalse(TransientSelection.isAllSelected(setOf("a"), emptyList()))
        // 剪枝后全选判定随存活集变化：已移出条目被剪掉，不再假全选
        val pruned = TransientSelection.pruned(setOf("a", "b", "gone"), setOf("a", "b", "c"))
        assertEquals(setOf("a", "b"), pruned)
        assertFalse(TransientSelection.isAllSelected(pruned, listOf("a", "b", "c")))
    }

    @Test fun batchLimitsAndEmptyBoundary() {
        // 评分钳制、备注空清、标签上限空值与既有单条口径一致（核查合格项回归锁定）
        assertEquals(0, BatchRating.clamp(-1))
        assertEquals(5, BatchRating.clamp(9))
        assertEquals("", BatchNote.normalize(null))
        assertEquals("", BatchNote.normalize("   "))
        assertEquals(0, BatchTags.normalizeAll(emptyList()).size)
        assertEquals(8, BatchTags.normalizeAll((1..12).map { "t" + it }).size)
        assertEquals(0, BatchRating.changedCount(listOf(3, 3), 3))
        assertEquals(2, BatchRating.changedCount(listOf(3, 5, 9), 3))
    }
}
