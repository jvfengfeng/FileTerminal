package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch289MediaBatchBoundaryTest {

    @Test fun uniqueKeysDedupsPreservingOrder() {
        // 手工核算：重复 key 保首出现序去重，空与 null 返空集
        assertEquals(emptyList<String>(), BatchClearProgress.uniqueKeys(null))
        assertEquals(emptyList<String>(), BatchClearProgress.uniqueKeys(emptyList()))
        assertEquals(listOf("a", "b", "c"), BatchClearProgress.uniqueKeys(listOf("a", "b", "a", "c", "b")))
        assertEquals(listOf("k1"), BatchClearProgress.uniqueKeys(listOf("k1", "k1", "k1")))
        // 大小写敏感不合并（key 为路径或 v:id，大小写即不同条目）
        assertEquals(listOf("A", "a"), BatchClearProgress.uniqueKeys(listOf("A", "a", "A")))
    }

    @Test fun renamedMergesOnNormalizedConflict() {
        // 手工核算：Tech 与 tech 规范化同名合并去重保序；源不存在与同名改名原样返
        assertEquals(listOf("tech", "life"), BatchTags.renamed(listOf("Tech", "life"), "Tech", " tech "))
        assertEquals(listOf("a", "b"), BatchTags.renamed(listOf("a", "b"), "missing", "c"))
        assertEquals(listOf("a", "b"), BatchTags.renamed(listOf("A", "b"), "a", "A"))
        assertEquals(listOf("x", "y"), BatchTags.renamed(listOf("x", "y"), "x", ""))
        assertEquals(listOf("y"), BatchTags.renamed(listOf("x", "y"), "x", "Y"))
        // 改名到新名保原位序
        assertEquals(listOf("a", "new", "c"), BatchTags.renamed(listOf("a", "b", "c"), "B", "NEW"))
    }

    @Test fun batchCountsUseUniqueKeysAndGroupRulesUnchanged() {
        // 既有口径回归：分组重名判定（排除自身由调用方保证）与批量计数行钳制不变
        assertTrue(GroupNameValidation.isDuplicate(" Tech ", listOf("tech")))
        assertEquals("标签：已更新 2 项", BatchEditReport.line("标签", 5, 2, 0))
        assertEquals("标签：0 项变更（共 3 项，1 项未生效）", BatchEditReport.line("标签", 3, 0, 1))
        // 进度批量计数按进度表实际有无（去重后集合口径一致）
        assertEquals(2, BatchClearProgress.countWithProgress(setOf("p1", "p2"), listOf("p1", "p1", "p2", "p3")))
    }
}
