package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch122SelectionTest {

    @Test fun selectAllOnlyVisible() {
        // 全选并集只含当前可见 keys（筛选外/隐藏不在 visible 时不并入），已选历史项保留去重保序
        val sel = TransientSelection.selectAll(setOf("a"), listOf("a", "b", "c"))
        assertEquals(setOf("a", "b", "c"), sel)
        assertEquals(listOf("a", "b", "c"), sel.toList())
        // visible 重复 key 不重复计
        val dup = TransientSelection.selectAll(emptySet(), listOf("x", "x", "y"))
        assertEquals(setOf("x", "y"), dup)
        assertEquals(2, dup.size)
        // 历史已选（筛选外）保留：selectAll 不清空已选，再由 pruned 按存活集统一清理（分工锁定）
        val keep = TransientSelection.selectAll(setOf("old"), listOf("n1", "n2"))
        assertEquals(setOf("old", "n1", "n2"), keep)
        assertEquals(setOf("n1", "n2"), TransientSelection.pruned(keep, setOf("n1", "n2", "n3")))
    }

    @Test fun isAllSelectedCases() {
        assertTrue(TransientSelection.isAllSelected(setOf("a", "b"), listOf("a", "b")))
        // 已选含失效 id（selectedNodes.size 口径会与 children.size 不等）时按可见集逐个判定：visible 全含即全选（失效项已由 pruned 先剪，不影响全选文案）
        assertTrue(TransientSelection.isAllSelected(setOf("a", "b", "dead"), listOf("a", "b")))
        assertFalse(TransientSelection.isAllSelected(setOf("a"), listOf("a", "b")))
        assertFalse(TransientSelection.isAllSelected(emptySet(), listOf("a")))
        assertFalse(TransientSelection.isAllSelected(setOf("a"), emptyList()))
    }

    @Test fun lockClearsSelectionViaPrunedEmptyAlive() {
        // 锁定后存活集为空：pruned 清空并 isActive=false（媒体库锁定时、保险箱切目录同一口径）
        val pruned = TransientSelection.pruned(setOf("v:1", "v:2"), emptySet())
        assertEquals(emptySet<String>(), pruned)
        assertFalse(TransientSelection.isActive(pruned))
        // 切页签恢复：remember(type,scope) 重置时 restored 按新类型存活集剪枝
        val restored = TransientSelection.restored(listOf("v:1", "f:/a", "v:1"), setOf("v:1"))
        assertEquals(setOf("v:1"), restored)
        assertTrue(TransientSelection.isActive(restored))
        // 保存往返：toSavedList 顺序与 restored 可逆（旋转/进程重建不丢不串）
        val saved = TransientSelection.toSavedList(linkedSetOf("k2", "k1"))
        assertEquals(listOf("k2", "k1"), saved)
        assertEquals(linkedSetOf("k2", "k1"), TransientSelection.restored(saved, setOf("k1", "k2")))
    }

    @Test fun batchResultKeepsSelectionOnlyOnFailure() {
        // 批量结果保留选中判定（纯逻辑复刻 UI 口径）：全成功退出、任一失败/跳过保留（删除统一口径）；导出仅失败保留
        fun keepOnDelete(failed: Int, skipped: Int) = failed > 0 || skipped > 0
        fun keepOnExport(failed: Int) = failed > 0
        assertFalse(keepOnDelete(0, 0))
        assertTrue(keepOnDelete(1, 0))
        assertTrue(keepOnDelete(0, 2))
        assertFalse(keepOnExport(0))
        assertTrue(keepOnExport(3))
    }
}
