
package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第563批：保险箱导入冲突处理弹窗 UI 复查纯逻辑（手工核算）。
// 说明：本应用无独立"覆盖/跳过"冲突弹窗，同名冲突在导入确认弹窗内以预检行 + 策略钮（跳过同名/自动编号）
// 处理，不虚构新弹窗。563 只修其内部显示面：
// 1) displayOriginalName563：自动编号行行首回原始文件名、编号名只留"编号为"段（不再同报两次、原名可见）；
// 2) importHeaderLine563：顶部署名按 checked.shouldImport 同源分开报真实移入数与跳过数（旧口径把全量当移入）。
// 既有口径回归：534 读屏、444 截断与确认门、75 判定与策略。
class BmeBatch563VaultImportConflictUiTest {

    private fun ok(name: String = "c.txt") = VaultImportCheck.Checked(VaultImportCheck.Entry(name, 7L), VaultImportCheck.Issue.OK, name, true)
    private fun auto(orig: String, numbered: String) = VaultImportCheck.Checked(VaultImportCheck.Entry(orig, 5L), VaultImportCheck.Issue.SAME_NAME, numbered, true)
    private fun skip(name: String, issue: VaultImportCheck.Issue) = VaultImportCheck.Checked(VaultImportCheck.Entry(name, 3L), issue, null, false)

    @Test fun displayOriginalName563Cases() {
        // 自动编号：行首回原名（编号名仅在 action 段出现一次）
        val a = auto("b.txt", "b (1).txt")
        assertEquals("b.txt", VaultImportCheck.displayOriginalName563(a))
        assertEquals("编号为 b (1).txt", "编号为 " + a.importName)
        // 正常行：原名即入库名，行首不变
        assertEquals("c.txt", VaultImportCheck.displayOriginalName563(ok()))
        // 跳过同名（importName=null）：非 shouldImport 行首回 displayName = 原名
        assertEquals("dup.txt", VaultImportCheck.displayOriginalName563(skip("dup.txt", VaultImportCheck.Issue.SAME_NAME)))
    }

    @Test fun lineOfAutoRenameShowsOriginalFirst563() {
        // 短名自动编号：行首原名 + 编号为段（编号名只出现一次；26 字内不截 406 同口径）
        val a = auto("b.txt", "b (1).txt")
        assertEquals("b.txt · 5 字节 · 同名冲突 · 编号为 b (1).txt", VaultImportCheck.lineOf(a))
        // 长名自动编号手工核算：406 策略为首…+尾段保扩展（28 字）。
        // 原名 40a + .txt -> … + 23a + .txt（同 444 既有断言口径）；编号名 40b + " (1).log"（.log）同理 23 头。
        val origShown = "…" + "a".repeat(23) + ".txt"
        // 逐字复算 truncatePreviewName406(b*40 + " (1).log")：ext=".log"(4)，headLength=28-4-1=23，
        // takeLast(23) 于 base(b*40+" (1)") -> 19 个 b + " (1)"，再加 "…" 与 ".log" => 总 28。
        val expectedNumShown = "…" + "b".repeat(19) + " (1).log"
        assertEquals(28, expectedNumShown.length)
        val la = VaultImportCheck.Checked(VaultImportCheck.Entry("a".repeat(40) + ".txt", 5L), VaultImportCheck.Issue.SAME_NAME, "b".repeat(40) + " (1).log", true)
        assertEquals(origShown + " · 5 字节 · 同名冲突 · 编号为 " + expectedNumShown, VaultImportCheck.lineOf(la))
        // 正常长名行首与 444 既有口径逐字一致（非编号行不变）
        val longOk = VaultImportCheck.Checked(VaultImportCheck.Entry("a".repeat(40) + ".txt", 123L), VaultImportCheck.Issue.OK, "a".repeat(40) + ".txt", true)
        assertEquals(origShown + " · 123 字节 · 正常 · 将导入", VaultImportCheck.lineOf(longOk))
    }

    @Test fun header563SplitsCounts() {
        // 全移入：与旧顶部署名同句逐字（pending 总数即移入数，无跳过不加尾缀）
        assertEquals("将以下 2 项加密后移入保险箱，并删除原件：", VaultImportCheck.importHeaderLine563(listOf(ok("a.txt"), ok("b.txt")), 2))
        // 混合：真移入数/跳过数分开报（旧口径把 3 项全说成将移入）
        assertEquals("将以下 1 项加密后移入保险箱，并删除原件；另有 2 项将跳过（见下方冲突与问题列表）：", VaultImportCheck.importHeaderLine563(listOf(ok(), skip("e.txt", VaultImportCheck.Issue.EMPTY_FILE), skip("dup.txt", VaultImportCheck.Issue.SAME_NAME)), 3))
        // 空预检 + pending=0：旧口径"0 项…并删除原件："逐字不变（不加跳过尾缀）
        assertEquals("将以下 0 项加密后移入保险箱，并删除原件：", VaultImportCheck.importHeaderLine563(emptyList(), 0))
        // checked 数少于 pending（极端对账）：跳过数以 pending 总数同源补（负值/溢出钳制）
        assertEquals("将以下 1 项加密后移入保险箱，并删除原件；另有 4 项将跳过（见下方冲突与问题列表）：", VaultImportCheck.importHeaderLine563(listOf(ok()), 5))
        assertEquals("将以下 0 项加密后移入保险箱，并删除原件：", VaultImportCheck.importHeaderLine563(emptyList(), -3))
    }

    @Test fun regression534_444_75() {
        // 534：读屏完整原名与编号名不变（563 只改可见行首以与读屏首段同源，不动 534 文案本体）
        val a = auto("b.txt", "b (1).txt")
        assertEquals("b.txt · 5 字节 · 同名冲突 · 编号为 b (1).txt", VaultImportCheck.checkedRowContentDescription534(a))
        assertEquals("自动编号，已选", VaultImportCheck.strategyStateDescription534(VaultImportCheck.Strategy.AUTO_RENAME, VaultImportCheck.Strategy.AUTO_RENAME))
        // 444：确认门与顶部去重不变（563 顶部署名计数与 canConfirm 同源数 shouldImport）
        assertFalse(VaultImportCheck.canConfirm444(emptyList()))
        assertTrue(VaultImportCheck.canConfirm444(listOf(ok())))
        assertTrue(VaultImportCheck.topNames444(listOf("a.txt")).isEmpty())
        // 75：判定优先级与两策略执行不变（563 只改显示面）
        val checkedAuto = VaultImportCheck.checkAll(listOf(VaultImportCheck.Entry("dup.txt", 3L)), setOf("dup.txt"), VaultImportCheck.Strategy.AUTO_RENAME)
        assertEquals("dup (1).txt", checkedAuto[0].importName)
        assertTrue(checkedAuto[0].shouldImport)
        val checkedSkip = VaultImportCheck.checkAll(listOf(VaultImportCheck.Entry("dup.txt", 3L)), setOf("dup.txt"), VaultImportCheck.Strategy.SKIP_SAME)
        assertEquals(null, checkedAuto[0].let { checkedSkip[0].importName })
        assertFalse(checkedSkip[0].shouldImport)
    }
}
