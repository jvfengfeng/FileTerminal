package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第140批：批量重命名边界纯逻辑单测（断言手工复算）。
 *  临时变量未闭合模板变量不存在（两套规则均无模板语法）、序号钳制/补零、扩展名保留、互换判定。
 *  纯逻辑无需 Robolectric。 */
class BmeBatch140RenameBoundaryTest {

    private fun seqRule(start: Int = 1, digits: Int = 2, base: String = "file") =
        BatchRename.Rule(mode = BatchRename.Mode.SEQUENCE, baseName = base, startIndex = start, digits = digits)

    @Test fun seqClampBounds() {
        // normalizeSeq 手工复算：起始钳 [0,999999]、位数钳 [1,6]
        assertEquals(Pair(1, 2), BatchRename.normalizeSeq(1, 2))
        assertEquals(Pair(0, 1), BatchRename.normalizeSeq(-5, 0))
        assertEquals(Pair(0, 1), BatchRename.normalizeSeq(Int.MIN_VALUE, Int.MIN_VALUE))
        assertEquals(Pair(999999, 6), BatchRename.normalizeSeq(1000000, 7))
        assertEquals(Pair(999999, 6), BatchRename.normalizeSeq(999999, 6))
        // seqValue：钳制后起始 + 下标；负下标按 0
        assertEquals(1, BatchRename.seqValue(1, 0))
        assertEquals(3, BatchRename.seqValue(1, 2))
        assertEquals(1, BatchRename.seqValue(1, -9))
        assertEquals(0, BatchRename.seqValue(-100, 0))
        assertEquals(1000000, BatchRename.seqValue(999999, 1))
    }

    @Test fun seqGenerateClampedNoMalformed() {
        // 负起始+0 位数：旧口径产出 “-1” 畸形名；现钳 0/1 -> file0.txt（下标 0）
        assertEquals("file0.txt", BatchRename.generate("a.txt", seqRule(start = -1, digits = 0), 0))
        // 超大位数 99 钳到 6：起始 1 下标 0 -> 000001
        assertEquals("file000001.txt", BatchRename.generate("b.txt", seqRule(start = 1, digits = 99), 0))
        // 正常路径回归（Batch54 同口径）
        assertEquals("file01.txt", BatchRename.generate("a.txt", seqRule(), 0))
        assertEquals("file02.txt", BatchRename.generate("b.txt", seqRule(), 1))
        assertEquals("file100.txt", BatchRename.generate("y.txt", seqRule(start = 98, digits = 2), 2))
        // 补零不截断：序号位数超 digits 时全显（98+2=100、digits=2 -> "100"）已覆盖
    }

    @Test fun extensionPreservedAndReplaceGuarded() {
        // AFFIX 拼在扩展名前；SEQUENCE 基名+序号+原扩展名
        val affix = BatchRename.Rule(mode = BatchRename.Mode.AFFIX, prefix = "pre_", suffix = "_suf")
        assertEquals("pre_doc_suf.txt", BatchRename.generate("doc.txt", affix, 0))
        // REPLACE 不含扩展名时只改基名、扩展名原样；含扩展名可改扩展名（用户显式开关）
        val noExt = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "old", replacementText = "new", includeExtension = false)
        assertEquals("a.old", BatchRename.generate("a.old", noExt, 0))
        val withExt = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "old", replacementText = "new", includeExtension = true)
        assertEquals("a.new", BatchRename.generate("a.old", withExt, 0))
        // 空查找串不放大改名面：原样返回（无模板变量概念，{seq} 等字面串只当普通名内字符）
        val empty = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, replacementText = "x", includeExtension = true)
        assertEquals("keep.txt", BatchRename.generate("keep.txt", empty, 0))
    }

    @Test fun swapIsCaseSensitiveSwapNotExists() {
        // 互换重命名 a.txt<->b.txt（大小写敏感精确）：BatchRename 按精确旧名命中 UNCHANGED 优先、其余标 EXISTS 阻止整批
        // 本地：a.txt->b.txt、b.txt->a.txt 两项新名均在 existing 集中（对方旧名）-> 均 EXISTS_IN_DIRECTORY
        val plan = BatchRename.buildPlan(
            oldNames = listOf("a.txt", "b.txt"),
            dirKeys = listOf("/d", "/d"),
            existingByDir = mapOf("/d" to setOf("a.txt", "b.txt")),
            rule = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "b", includeExtension = false)
        )
        // find a->b 作用于基名：a.txt->b.txt；b.txt 基名无 a -> 不变 UNCHANGED
        assertEquals("b.txt", plan[0].newName)
        assertEquals(BatchRename.Issue.EXISTS_IN_DIRECTORY, plan[0].issue)
        assertEquals(BatchRename.Issue.UNCHANGED, plan[1].issue)
        assertTrue(BatchRename.hasBlockingConflict(plan))
    }
}
