package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch76Test {

    private fun item(key: String, title: String = "") = MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = 0L)

    @Test fun staleScopeIsolationAndLocked() {
        // 手工核算：输入条目（含重复 key 与空 key）先去重保序
        val items = listOf(
            item("f:/a/ok.txt", "甲"),
            item("f:/a/gone.txt", "乙"),
            item("f:/a/gone.txt", "乙重复"),
            item("", "空"),
            item("v:n1", "丙"),
            item("v:nGone", "丁")
        )
        val localOk = setOf("/a/ok.txt")
        val vaultOk = setOf("n1")
        // local 作用域解锁：仅检测本地 2 项（ok/gone，去重后），v: 条目完全忽略不计数；gone 判失效标题=乙
        val localRes = StaleLibraryItems.detectInScope(items, MediaLibrary.SCOPE_LOCAL, vaultUnlocked = true,
            localExists = { it in localOk }, vaultNodeExists = { it in vaultOk })
        assertEquals(2, localRes.checkedLocalCount)
        assertEquals(0, localRes.checkedVaultCount)
        assertEquals(listOf("f:/a/gone.txt"), localRes.staleKeys)
        assertEquals("乙", localRes.stale[0].title)
        assertFalse(localRes.stale[0].isVault)
        // vault 作用域解锁：仅检测保险箱 2 项，本地忽略；nGone 失效标题=丁
        val vaultRes = StaleLibraryItems.detectInScope(items, MediaLibrary.SCOPE_VAULT, vaultUnlocked = true,
            localExists = { it in localOk }, vaultNodeExists = { it in vaultOk })
        assertEquals(0, vaultRes.checkedLocalCount)
        assertEquals(2, vaultRes.checkedVaultCount)
        assertEquals(listOf("v:nGone"), vaultRes.staleKeys)
        assertEquals("丁", vaultRes.stale[0].title)
        assertTrue(vaultRes.stale[0].isVault)
        // vault 锁定：不扫不显示不计数不判失效
        val locked = StaleLibraryItems.detectInScope(items, MediaLibrary.SCOPE_VAULT, vaultUnlocked = false,
            localExists = { it in localOk }, vaultNodeExists = { it in vaultOk })
        assertEquals(0, locked.checkedVaultCount)
        assertTrue(locked.stale.isEmpty())
        assertFalse(locked.hasStale)
        // local 作用域且 vault 条目同批：锁定不影响本地判定
        val localLocked = StaleLibraryItems.detectInScope(items, MediaLibrary.SCOPE_LOCAL, vaultUnlocked = false,
            localExists = { it in localOk }, vaultNodeExists = { it in vaultOk })
        assertEquals(listOf("f:/a/gone.txt"), localLocked.staleKeys)
    }

    @Test fun staleEmptyAndTitleFallbacks() {
        // 空结果：空列表、全部存在、标题为空回退各自判
        val empty = StaleLibraryItems.detectInScope(emptyList(), MediaLibrary.SCOPE_LOCAL, true, { true }, { true })
        assertEquals(0, empty.checkedLocalCount); assertEquals(0, empty.checkedVaultCount); assertTrue(empty.stale.isEmpty())
        // 全部存在：hasStale=false，计数=各 1
        val okLocal = StaleLibraryItems.detectInScope(listOf(item("f:/a/ok.txt")), MediaLibrary.SCOPE_LOCAL, true, { true }, { false })
        assertEquals(1, okLocal.checkedLocalCount); assertTrue(okLocal.stale.isEmpty())
        // 标题回退：本地空标题 -> 路径末段 gone.txt；保险箱空标题 -> 占位「保险箱文件」（不泄露原名）
        val fbLocal = StaleLibraryItems.detectInScope(listOf(item("f:/x/y/gone.txt", "  ")), MediaLibrary.SCOPE_LOCAL, true, { false }, { true })
        assertEquals(listOf("gone.txt"), fbLocal.stale.map { it.title })
        val fbVault = StaleLibraryItems.detectInScope(listOf(item("v:secretNode", "")), MediaLibrary.SCOPE_VAULT, true, { true }, { false })
        assertEquals(listOf("保险箱文件"), fbVault.stale.map { it.title })
        // 文案：0 条与正数条、清理结果
        assertEquals("没有失效条目。", StaleLibraryItems.confirmSummary(0))
        assertEquals("检测到 2 个失效条目（源文件已不存在）。清理将把它们移出媒体库并从所有分组移除，不会删除任何文件。确定清理吗？", StaleLibraryItems.confirmSummary(2))
        assertEquals("已清理 3 个失效条目", StaleLibraryItems.resultLine(3))
        // 旧版 detect 仍可用（不回归）：解锁时本地+保险箱混合
        val legacy = StaleLibraryItems.detect(listOf("f:/gone", "v:gone"), vaultUnlocked = true, localExists = { false }, vaultNodeExists = { false })
        assertEquals(listOf("f:/gone", "v:gone"), legacy.staleKeys)
    }

    @Test fun catalogExportFormatAndVaultRedaction() {
        // 手工核算字数：A=500 字 ->「500 字」；B=1500 字 ->「1.5 千字」；总=2000 字 ->「2.0 千字」（ChapterWordCount 口径）
        val entries = listOf(
            ChapterCatalogExport.Entry("第一章 起始", 500L),
            ChapterCatalogExport.Entry("第二章", 1500L)
        )
        val local = ChapterCatalogExport.format("f:/books/a.txt", "甲书", entries)
        assertEquals("章节清单：甲书（共 2 章 · 约 2.0 千字）\n1. 第一章 起始（500 字）\n2. 第二章（1.5 千字）", local)
        assertEquals(3, ChapterCatalogExport.lineCount(entries))
        // 字数缺失：null 省略括号、总字数不含该章；本地空章名回退「第 N 章」
        val mixed = ChapterCatalogExport.format("f:/b.txt", "", listOf(
            ChapterCatalogExport.Entry("", null),
            ChapterCatalogExport.Entry("有名章", 800L)
        ))
        // 总字数仅 800 ->「800 字」；首行书名空白 -> 未命名
        assertEquals("章节清单：未命名（共 2 章 · 约 800 字）\n1. 第 1 章\n2. 有名章（800 字）", mixed)
        // 全部字数缺失：首行不含总字数
        val noChars = ChapterCatalogExport.format("f:/b.txt", "乙书", listOf(ChapterCatalogExport.Entry("甲章", null)))
        assertEquals("章节清单：乙书（共 1 章）\n1. 甲章", noChars)
        // 负字数钳 0：-5 ->「0 字」，总 0 ->「0 字」
        val neg = ChapterCatalogExport.format("f:/b.txt", "丙书", listOf(ChapterCatalogExport.Entry("负章", -5L)))
        assertEquals("章节清单：丙书（共 1 章 · 约 0 字）\n1. 负章（0 字）", neg)
        // 保险箱：标题/章节全脱敏（不含书名、章名、路径片段）
        val vaultTxt = ChapterCatalogExport.format("v:node9", "真实书名不该出现", listOf(ChapterCatalogExport.Entry("真实章名不该出现", 2000L)))
        assertEquals("保险箱小说章节清单（共 1 章 · 约 2.0 千字）\n1. 第 1 章（2.0 千字）", vaultTxt)
        assertFalse(vaultTxt.contains("真实"))
        assertFalse(vaultTxt.contains("node9"))
        assertFalse(vaultTxt.contains("/"))
        assertEquals("保险箱小说章节清单.txt", ChapterCatalogExport.defaultFileName("v:node9", "真实书名"))
        assertEquals("章节清单_甲书.txt", ChapterCatalogExport.defaultFileName("f:/x/甲书.txt", "甲书"))
    }

    @Test fun catalogEmptyAndTruncation() {
        // 空目录：首行（无总字数）+「暂无章节。」
        assertEquals("章节清单：空书（共 0 章）\n暂无章节。", ChapterCatalogExport.format("f:/b.txt", "空书", emptyList()))
        assertEquals(2, ChapterCatalogExport.lineCount(emptyList()))
        // 保险箱空目录
        assertEquals("保险箱小说章节清单（共 0 章）\n暂无章节。", ChapterCatalogExport.format("v:n1", "x", emptyList()))
        // 截断：构造 MAX+2=10002 章 -> truncated 取前 10000；备注「其余 2 章未导出」
        val many = (1..(ChapterCatalogExport.MAX_CHAPTERS + 2)).map { ChapterCatalogExport.Entry("第" + it + "章", null) }
        assertEquals(ChapterCatalogExport.MAX_CHAPTERS, ChapterCatalogExport.truncated(many).size)
        assertEquals("……（其余 2 章未导出）", ChapterCatalogExport.truncationNote(many))
        val within = ChapterCatalogExport.truncated(listOf(ChapterCatalogExport.Entry("a", 1L)))
        assertEquals(1, within.size)
        assertEquals("", ChapterCatalogExport.truncationNote(listOf(ChapterCatalogExport.Entry("a", 1L))))
        assertFalse(ChapterCatalogExport.lineOf(0, ChapterCatalogExport.Entry("一章", null), vault = true).contains("一章"))
        assertEquals("1. 第 1 章", ChapterCatalogExport.lineOf(0, ChapterCatalogExport.Entry("一章", null), vault = true))
    }
}
