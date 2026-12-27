package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.PdfBrightness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch21Test {

    // ---- 任务 1 PDF 亮度档位纯逻辑（与小说 ReaderBrightness 同口径、独立键） ----
    @Test fun pdfBrightnessRules() {
        assertEquals(0, PdfBrightness.DEFAULT_INDEX)
        assertEquals(PdfBrightness.DEFAULT_INDEX, PdfBrightness.restoreIndex(99))
        assertEquals(PdfBrightness.DEFAULT_INDEX, PdfBrightness.restoreIndex(-1))
        assertEquals(4, PdfBrightness.restoreIndex(4))
        assertEquals("跟随系统", PdfBrightness.label(0))
        assertEquals("低", PdfBrightness.label(1))
        assertEquals("中", PdfBrightness.label(2))
        assertEquals("高", PdfBrightness.label(3))
        assertEquals("最亮", PdfBrightness.label(4))
        assertEquals("跟随系统", PdfBrightness.label(99))
        assertEquals(-1f, PdfBrightness.valueOf(0), 0.0001f)
        assertEquals(0.25f, PdfBrightness.valueOf(1), 0.0001f)
        assertEquals(0.5f, PdfBrightness.valueOf(2), 0.0001f)
        assertEquals(0.8f, PdfBrightness.valueOf(3), 0.0001f)
        assertEquals(1.0f, PdfBrightness.valueOf(4), 0.0001f)
        assertEquals(-1f, PdfBrightness.valueOf(99), 0.0001f)
        assertTrue(PdfBrightness.isSystem(0))
        assertTrue(PdfBrightness.isSystem(99))
        assertFalse(PdfBrightness.isSystem(3))
        assertEquals(1, PdfBrightness.next(0))
        assertEquals(0, PdfBrightness.next(4))
        assertEquals(-1f, PdfBrightness.exitValue(), 0.0001f)
        assertEquals("brightness", PdfBrightness.PREF_KEY)
    }

    // ---- 任务 2 备注搜索匹配判定（保险箱不走备注） ----
    @Test fun noteSearchRules() {
        // 空关键词全匹配（本地与保险箱均 true）
        assertTrue(NoteSearch.matches("f:/a", "标题", "备注", ""))
        assertTrue(NoteSearch.matches("f:/a", "标题", "备注", "   "))
        assertTrue(NoteSearch.matches("f:/a", "标题", "备注", null))
        assertTrue(NoteSearch.matches("v:1", "标题", "秘密备注", ""))
        // 标题命中（大小写不敏感）与本地备注命中
        assertTrue(NoteSearch.matches("f:/a", "My Book", "", "my"))
        assertTrue(NoteSearch.matches("f:/a", "标题", "我的备注 ABC", "abc"))
        assertTrue(NoteSearch.matches("f:/a", "标题", "我的备注", "备注"))
        assertFalse(NoteSearch.matches("f:/a", "标题", "备注", "不存在"))
        // 多词全命中：一词在标题、一词在备注也算命中；任一词都不命中则不命中
        assertTrue(NoteSearch.matches("f:/a", "Alpha 书", "beta 备注", "alpha beta"))
        assertFalse(NoteSearch.matches("f:/a", "Alpha 书", "beta 备注", "alpha gamma"))
        // 保险箱条目：备注恒不参与（即使内存中有明文也不匹配）
        assertFalse(NoteSearch.matches("v:1", "标题", "秘密备注", "秘密"))
        assertFalse(NoteSearch.matches("v:1", "标题", "秘密备注", "备注"))
        assertTrue(NoteSearch.matches("v:1", "标题含词", "秘密备注", "标题"))
        assertFalse(NoteSearch.matches("v:1", "标题", "", "标题不存在词"))
        // 分词归一化
        assertEquals(listOf("a", "b"), NoteSearch.tokensOf("  A  B "))
        assertEquals(emptyList<String>(), NoteSearch.tokensOf("   "))
        assertTrue(NoteSearch.isVaultKey("v:123"))
        assertFalse(NoteSearch.isVaultKey("f:/a"))
    }

    // ---- 任务 3 书签导出文本与脱敏 ----
    @Test fun bookmarkExportRules() {
        val local = NovelBookmark(chapterIndex = 1, paragraphIndex = 2, createdAt = 1L, excerpt = "精彩摘录")
        val localNoPara = NovelBookmark(chapterIndex = 0, paragraphIndex = -1, createdAt = 2L, excerpt = "")
        val vault = NovelBookmark(chapterIndex = 3, paragraphIndex = 0, createdAt = 3L, excerpt = "保险箱机密摘录")
        // 位置文案：有章名用章名，无章名（或越界）回退「第 N 章」
        assertEquals("第一章 · 第 3 段", BookmarkExport.positionText(local, "第一章"))
        assertEquals("第 2 章 · 第 3 段", BookmarkExport.positionText(local, null))
        assertEquals("第 2 章 · 第 3 段", BookmarkExport.positionText(local, "  "))
        assertEquals("第 1 章", BookmarkExport.positionText(localNoPara, null))
        // 单行：本地含摘录；本地空摘录省略；保险箱恒占位且不含摘录明文、章节名不用真实名
        assertEquals("- 第一章 · 第 3 段：精彩摘录", BookmarkExport.lineOf("f:/book", local, "第一章"))
        assertEquals("- 第 1 章", BookmarkExport.lineOf("f:/book", localNoPara, null))
        val vaultLine = BookmarkExport.lineOf("v:1", vault, "真实机密章名")
        assertEquals("- 第 4 章 · 第 1 段：（保险箱书签摘录不导出）", vaultLine)
        assertFalse(vaultLine.contains("保险箱机密摘录"))
        assertFalse(vaultLine.contains("真实机密章名"))
        // 整份清单：本地含书名与摘录；保险箱只位置；空书签为统计头+暂无
        val localText = BookmarkExport.format("f:/book", "我的书", listOf(local, localNoPara)) { idx -> if (idx == 1) "第一章" else null }
        assertTrue(localText.startsWith("书签清单：我的书（共 2 项）"))
        assertTrue(localText.contains("- 第一章 · 第 3 段：精彩摘录"))
        assertTrue(localText.contains("- 第 1 章"))
        val vaultText = BookmarkExport.format("v:1", "不应出现的书名", listOf(vault)) { "真实机密章名" }
        assertTrue(vaultText.startsWith("保险箱小说书签清单（共 1 项）"))
        assertFalse(vaultText.contains("保险箱机密摘录"))
        assertFalse(vaultText.contains("真实机密章名"))
        assertFalse(vaultText.contains("不应出现的书名"))
        val emptyText = BookmarkExport.format("f:/book", "空书", emptyList()) { null }
        assertEquals("书签清单：空书（共 0 项）\n暂无书签。", emptyText)
        assertTrue(BookmarkExport.isVaultKey("v:1"))
        assertFalse(BookmarkExport.isVaultKey("f:/book"))
    }
}
