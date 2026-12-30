package me.zhanghai.android.files.util

import me.zhanghai.android.files.library.BatchRename
import me.zhanghai.android.files.vault.VaultBatchRename
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第314批：手工复算尾点保留名、仅大小写变化排除自身与批量忽略大小写判重，与新增纯逻辑逐字对账
class BmeBatch314NameBoundaryTest {

    @Test fun trailingDotReserved() {
        // 手工核算：单点、双点、单尾点、双尾点判保留；无尾点普通名与中点名不判；单名校验随之拒绝尾点名
        assertTrue(FileNameRules.isReservedName("."))
        assertTrue(FileNameRules.isReservedName(".."))
        assertTrue(FileNameRules.isReservedName("a."))
        assertTrue(FileNameRules.isReservedName("a.."))
        assertFalse(FileNameRules.isReservedName("a.txt"))
        assertFalse(FileNameRules.isReservedName("...x"))
        assertFalse(FileNameRules.isValidSingleName("a."))
        assertTrue(FileNameRules.isValidSingleName("...x"))
        // 本地批量与保险箱批量尾点同口径拒绝（手工复算：a. 末字节为点判无效，a.txt 合法）
        assertFalse(BatchRename.isValidName("a."))
        assertFalse(VaultBatchRename.isValidName("a.."))
        assertTrue(BatchRename.isValidName("a.txt"))
    }

    @Test fun caseOnlyChangeExcludesSelf() {
        // 手工核算：a.txt 对 A.TXT 忽略大小写相等且字节不同判仅大小写变化；完全相同与真改名不判
        assertTrue(FileNameRules.isOnlyCaseChange("a.txt", "A.TXT"))
        assertFalse(FileNameRules.isOnlyCaseChange("a.txt", "a.txt"))
        assertFalse(FileNameRules.isOnlyCaseChange("a.txt", "b.txt"))
        // 排除自身后仅大小写变化不冲突；与其它已存名 IgnoringCase 冲突仍拦截；新建无排除全量逐值不变
        assertFalse(FileNameConflict.hasCaseInsensitiveConflictExcluding("A.TXT", listOf("a.txt", "b.txt"), "a.txt"))
        assertTrue(FileNameConflict.hasCaseInsensitiveConflictExcluding("B.TXT", listOf("a.txt", "b.txt"), "a.txt"))
        assertTrue(FileNameRules.hasCaseInsensitiveNameConflict("A.TXT", listOf("a.txt")))
        assertFalse(FileNameRules.hasCaseInsensitiveNameConflict("c.txt", listOf("a.txt")))
    }

    @Test fun batchCaseInsensitiveConflicts() {
        // 手工核算一：同目录 a.txt 改 A.TXT（仅大小写、排除自身）判 null 可执行，原误杀 EXISTS 消除
        val planCaseOnly = BatchRename.buildPlan(
            listOf("a.txt"), listOf("/d"), mapOf("/d" to setOf("a.txt")),
            BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "A"))
        assertEquals(null, planCaseOnly[0].issue)
        // 手工核算二：同目录已有 B.TXT，a.txt 改 b.txt 忽略大小写命中已存判 EXISTS_IN_DIRECTORY 整批阻止
        val planHit = BatchRename.buildPlan(
            listOf("a.txt"), listOf("/d"), mapOf("/d" to setOf("a.txt", "B.TXT")),
            BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "b"))
        assertEquals(BatchRename.Issue.EXISTS_IN_DIRECTORY, planHit[0].issue)
        assertTrue(planHit[0].isConflict)
        // 手工核算三：两项新名仅大小写不同判批内重复（手工复算生成结果逐项对账）：
        // 项一 前缀 x 加基名 A 得 xA.txt，项二 前缀 X 加基名 a 得 Xa.txt，两小写同为 xa.txt 判 DUPLICATE
        // 注：AFFIX 生成为 prefix 加 baseOf 加 suffix 加 extensionOf，两项基名分别为 A 与 a（旧名 A.txt 与 a.txt 大小写已分）
        val dupOld = listOf("A.txt", "a.txt")
        val dupRule = BatchRename.Rule(mode = BatchRename.Mode.AFFIX, prefix = "x")
        val gen0 = BatchRename.generate(dupOld[0], dupRule, 0)
        val gen1 = BatchRename.generate(dupOld[1], dupRule, 1)
        assertEquals("xA.txt", gen0)
        assertEquals("xa.txt", gen1)
        val dup = BatchRename.buildPlan(dupOld, listOf("/d", "/d"), mapOf("/d" to setOf("A.txt", "a.txt")), dupRule)
        assertEquals(BatchRename.Issue.DUPLICATE_IN_BATCH, dup[0].issue)
        assertEquals(BatchRename.Issue.DUPLICATE_IN_BATCH, dup[1].issue)
    }
}
