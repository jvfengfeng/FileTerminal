package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch77VaultTest {

    private fun e(id: String, name: String, size: Long, dir: Boolean = false, exists: Boolean = true) =
        VaultExportCheck.Entry(id, name, size, dir, exists)

    @Test fun sameNameNumberingAndSkip() {
        // 手工核算编号（与 VaultIndex.uniqueName 同口径）：a.txt 碰目标已有 -> a (1).txt，再同名 -> a (2).txt
        val existing = setOf("a.txt")
        val entries = listOf(e("n1", "a.txt", 100L), e("n2", "a.txt", 200L), e("n3", "b.bin", 50L))
        val auto = VaultExportCheck.checkAll(entries, existing, unlocked = true, availableBytes = 10_000L, strategy = VaultExportCheck.Strategy.AUTO_RENAME)
        assertEquals(listOf("a (1).txt", "a (2).txt", "b.bin"), auto.map { it.exportName })
        assertEquals(listOf(true, true, true), auto.map { it.shouldExport })
        assertEquals(VaultExportCheck.Issue.SAME_NAME, auto[0].issue)
        assertEquals(listOf("n1", "n2", "n3"), VaultExportCheck.exportIds(auto))
        // 跳过同名：两条同名 exportName=null 不导出、不占名，b 正常
        val skip = VaultExportCheck.checkAll(entries, existing, true, 10_000L, VaultExportCheck.Strategy.SKIP_PROBLEM)
        assertEquals(listOf(false, false, true), skip.map { it.shouldExport })
        assertNull(skip[0].exportName)
        assertEquals(listOf("n3"), VaultExportCheck.exportIds(skip))
        // 无扩展名与多段扩展名编号
        assertEquals("README (1)", VaultExportCheck.uniqueName("README", setOf("README")))
        assertEquals("archive.tar (1).gz", VaultExportCheck.uniqueName("archive.tar.gz", setOf("archive.tar.gz")))
        // 空选：无条目 checkAll 空、summaryLine 空串、exportIds 空
        val empty = VaultExportCheck.checkAll(emptyList(), existing, true, 1000L, VaultExportCheck.Strategy.AUTO_RENAME)
        assertTrue(empty.isEmpty())
        assertEquals("", VaultExportCheck.summaryLine(empty))
        assertTrue(VaultExportCheck.exportIds(empty).isEmpty())
    }

    @Test fun emptySpaceLockedNotFoundSummary() {
        // 空文件：普通文件 size==0 -> EMPTY_FILE 跳过；目录 size 0 不判空 -> OK
        val emptyFile = e("n1", "zero.bin", 0L)
        val dirE = e("n2", "folder", 0L, dir = true)
        val res = VaultExportCheck.checkAll(listOf(emptyFile, dirE), emptySet(), true, 10_000L, VaultExportCheck.Strategy.AUTO_RENAME)
        assertEquals(VaultExportCheck.Issue.EMPTY_FILE, res[0].issue)
        assertFalse(res[0].shouldExport)
        assertEquals(VaultExportCheck.Issue.OK, res[1].issue)
        assertTrue(res[1].shouldExport)
        // 空间：可用 150 字节，依次 100(OK 扣后剩 50)、100(>50 NO_SPACE)、恰 50(==剩 -> OK，扣后 0)、目录不扣恒 OK
        val spaceEntries = listOf(e("s1", "a.bin", 100L), e("s2", "b.bin", 100L), e("s3", "c.bin", 50L), e("s4", "dir", 0L, dir = true))
        val spaceRes = VaultExportCheck.checkAll(spaceEntries, emptySet(), true, 150L, VaultExportCheck.Strategy.AUTO_RENAME)
        assertEquals(listOf(VaultExportCheck.Issue.OK, VaultExportCheck.Issue.NO_SPACE, VaultExportCheck.Issue.OK, VaultExportCheck.Issue.OK), spaceRes.map { it.issue })
        assertEquals(listOf(true, false, true, true), spaceRes.map { it.shouldExport })
        // availableBytes<0 未知：不判空间不足（大文件亦 OK）
        val unknown = VaultExportCheck.checkAll(listOf(e("u1", "huge.bin", 999_999_999L)), emptySet(), true, -1L, VaultExportCheck.Strategy.AUTO_RENAME)
        assertEquals(VaultExportCheck.Issue.OK, unknown[0].issue)
        // 优先级：上锁压过不存在与空；不存在压过空/空间不足/同名
        assertEquals(VaultExportCheck.Issue.LOCKED, VaultExportCheck.issueOf(e("x", "a.txt", 0L, exists = false), setOf("a.txt"), unlocked = false, availableBytes = -1L))
        assertEquals(VaultExportCheck.Issue.NOT_FOUND, VaultExportCheck.issueOf(e("x", "a.txt", 0L, exists = false), setOf("a.txt"), unlocked = true, availableBytes = 0L))
        // 上锁整批不可用：全部 LOCKED 且不导出
        val lockedAll = VaultExportCheck.checkAll(listOf(e("n1", "a.txt", 10L), e("n2", "b.txt", 10L)), emptySet(), false, 10_000L, VaultExportCheck.Strategy.AUTO_RENAME)
        assertEquals(listOf(VaultExportCheck.Issue.LOCKED, VaultExportCheck.Issue.LOCKED), lockedAll.map { it.issue })
        assertTrue(VaultExportCheck.exportIds(lockedAll).isEmpty())
        // 手工汇总：预检 [a 同名自动(导出), b 空(跳过), c 正常(导出), d 不存在(跳过)] -> 跳过 2；执行 exported=1 failed=1 -> Summary(1,2,1)
        val mixed = VaultExportCheck.checkAll(
            listOf(e("n1", "dup.txt", 100L), e("n2", "empty.bin", 0L), e("n3", "ok.bin", 10L), e("n4", "gone.bin", 10L, exists = false)),
            setOf("dup.txt"), true, 10_000L, VaultExportCheck.Strategy.AUTO_RENAME)
        assertEquals(listOf(true, false, true, false), mixed.map { it.shouldExport })
        val summary = VaultExportCheck.summarize(mixed, exportedCount = 1, failedCount = 1)
        assertEquals(VaultExportCheck.Summary(1, 2, 1), summary)
        assertEquals("成功 1 项；跳过 2 项；失败 1 项", summary.line())
        assertEquals("将导出 2 项；跳过 2 项（同名/空文件/空间不足/不存在/已上锁）", VaultExportCheck.summaryLine(mixed))
        // 全导出无跳过失败时文案精简
        assertEquals("成功 3 项", VaultExportCheck.summarize(mixed.filter { it.shouldExport }, 3, 0).line())
        assertTrue(VaultExportCheck.lineOf(mixed[0]).contains("目标同名"))
        assertTrue(VaultExportCheck.lineOf(mixed[0]).contains("编号为 dup (1).txt"))
    }
}
