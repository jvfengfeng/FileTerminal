package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 第 97 批：瞬态多选恢复纯逻辑（TransientSelection）。
 * 进程被杀/旋转重建后已保存的选择须与当前存活集合求交、去重、保序，
 * 失效 id（已删除节点/已移出条目）丢弃；为空即退出多选。
 */
class BmeBatch97TransientSelectionTest {

    @Test fun restoredIntersectsWithAliveAndPreservesOrder() {
        // 手工核算：saved=[a,b,c]，alive={b,c,d} -> 仅 b、c 存活，保序 [b,c] -> Set{b,c}，size=2。
        val r = TransientSelection.restored(listOf("a", "b", "c"), setOf("b", "c", "d"))
        assertEquals(setOf("b", "c"), r)
        assertEquals(2, r.size)
        assertEquals(listOf("b", "c"), r.toList())
    }

    @Test fun restoredEmptyAndAllDead() {
        // 手工核算：saved=[] -> {}；saved=[a]、alive={} -> {}（全失效）。
        assertEquals(emptySet<String>(), TransientSelection.restored(emptyList(), setOf("a")))
        assertEquals(emptySet<String>(), TransientSelection.restored(listOf("a"), emptySet()))
        assertFalse(TransientSelection.isActive(TransientSelection.restored(listOf("a"), emptySet())))
    }

    @Test fun restoredDeduplicates() {
        // 手工核算：saved=[a,a,b]、alive={a,b} -> {a,b}（重复 a 只留一份），size=2。
        val r = TransientSelection.restored(listOf("a", "a", "b"), setOf("a", "b"))
        assertEquals(setOf("a", "b"), r)
        assertEquals(2, r.size)
        assertEquals(listOf("a", "b"), r.toList())
    }

    @Test fun prunedAndIsActiveAndToSavedList() {
        // 手工核算：selected={x,y,z}、alive={y} -> pruned={y}，isActive=true；
        // selected={x}、alive={y} -> pruned={}，isActive=false。
        assertEquals(setOf("y"), TransientSelection.pruned(setOf("x", "y", "z"), setOf("y")))
        assertTrue(TransientSelection.isActive(setOf("y")))
        assertEquals(emptySet<String>(), TransientSelection.pruned(setOf("x"), setOf("y")))
        assertFalse(TransientSelection.isActive(emptySet()))
        // toSavedList：{y} -> [y]（单元素顺序唯一）；{} -> []。
        assertEquals(listOf("y"), TransientSelection.toSavedList(setOf("y")))
        assertEquals(emptyList<String>(), TransientSelection.toSavedList(emptySet()))
    }
}
