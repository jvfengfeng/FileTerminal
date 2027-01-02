package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第548批：PDF 书签导出界面 UI 复查纯逻辑（手工核算）。
// 1) defaultFileName548：本地带书名建议名（去 .pdf、走 normalizeExportFileName 60 字/折叠/回退）、保险箱恒通用名。
// 2) exportButtonContentDescription548 / successMessage548：作用域+计数整句（负钳零），与 format 首行共 N 项同源。
// 既有口径回归：77/22 format 首行与逐行、531 落点/行读屏、209 normalizeExportFileName、462 钮读屏。
class BmeBatch548PdfBookmarkExportUiTest {

    @Test fun defaultFileNameLocal() {
        // 短名：去 .pdf 后缀拼 _PDF书签导出.txt（不叠 .pdf.txt）
        assertEquals("报告_PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/Download/报告.pdf", "报告.pdf"))
        assertEquals("报告_PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", "报告.PDF"))
        assertEquals("报告_PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", " 报告.pdf "))
        // 无后缀原样拼
        assertEquals("我的书_PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", "我的书"))
        // 空名/null/空白回退固定名不双拼
        assertEquals("PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", ""))
        assertEquals("PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", null))
        assertEquals("PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", "   "))
        assertEquals("PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", ".pdf"))
        assertEquals("PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", "///"))
        // 斜杠/控制符折叠为空格（209 同口径）：a/b\\c.pdf -> base a/b\\c -> a b c
        assertEquals("a b c_PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", "a/b\\c.pdf"))
        // 超长截 60 字后拼后缀（209 口径：normalize 上限 60）
        assertEquals("x".repeat(60) + "_PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", "x".repeat(100) + ".pdf"))
        // 恰为回退名本身不双拼：原文件名即 PDF书签导出.pdf -> 固定名
        assertEquals("PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("f:/x", "PDF书签导出.pdf"))
        // 路径穿越不含斜杠
        assertFalse(PdfBookmarkExport.defaultFileName548("f:/x", "../evil/name.pdf").contains('/'))
    }

    @Test fun defaultFileNameVaultNeverContainsName() {
        // 保险箱恒通用名，任何真实文件名/路径不出现（与 format 首行脱敏同口径）
        assertEquals("保险箱PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("v:node9", "真实文件名不应出现.pdf"))
        assertEquals("保险箱PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("v:node9", "../secret.pdf"))
        assertEquals("保险箱PDF书签导出.txt", PdfBookmarkExport.defaultFileName548("v:node9", ""))
        assertFalse(PdfBookmarkExport.defaultFileName548("v:node9", "机密.pdf").contains("机密"))
    }

    @Test fun exportButtonAndSuccess() {
        // 本地整句：含文件名和页码，共 N 项（负钳零）
        assertEquals("导出书签文本，含文件名和页码，共 3 项", PdfBookmarkExport.exportButtonContentDescription548("f:/x.pdf", 3))
        assertEquals("导出书签文本，含文件名和页码，共 0 项", PdfBookmarkExport.exportButtonContentDescription548("f:/x.pdf", -2))
        // 保险箱整句：仅页码不含文件名，共 N 项
        assertEquals("导出书签，仅页码不含文件名，共 2 项", PdfBookmarkExport.exportButtonContentDescription548("v:n1", 2))
        assertEquals("导出书签，仅页码不含文件名，共 0 项", PdfBookmarkExport.exportButtonContentDescription548("v:n1", 0))
        // 与 format 首行计数同值对账（3 项清单首行含共 3 项）
        val bms = listOf(PdfBookmark(0, 10), PdfBookmark(4, 10), PdfBookmark(9, 10))
        assertTrue(PdfBookmarkExport.format("f:/a.pdf", "a.pdf", bms).startsWith("PDF书签清单：a.pdf（共 3 项）"))
        assertTrue(PdfBookmarkExport.exportButtonContentDescription548("f:/a.pdf", bms.size).endsWith("共 3 项"))
        assertTrue(PdfBookmarkExport.format("v:n", "secret.pdf", bms).startsWith("保险箱PDF书签清单（共 3 项）"))
        assertTrue(PdfBookmarkExport.exportButtonContentDescription548("v:n", bms.size).endsWith("共 3 项"))
        // 成功提示带计数（负钳零）
        assertEquals("书签已导出，共 3 项", PdfBookmarkExport.successMessage548(3))
        assertEquals("书签已导出，共 0 项", PdfBookmarkExport.successMessage548(0))
        assertEquals("书签已导出，共 0 项", PdfBookmarkExport.successMessage548(-1))
    }

    @Test fun regression77_209_531_462() {
        // 77/22：format 首行与逐行不变（本地含名、保险箱只页码、空名未命名、空清单暂无）
        val bms = listOf(PdfBookmark(pageIndex = 0, totalPages = 10, createdAt = 0L), PdfBookmark(pageIndex = 4, totalPages = 10, createdAt = 0L))
        assertEquals("PDF书签清单：报告.pdf（共 2 项）\n- 第 1 页 / 共 10 页\n- 第 5 页 / 共 10 页", PdfBookmarkExport.format("f:/Download/报告.pdf", "报告.pdf", bms))
        assertEquals("保险箱PDF书签清单（共 2 项）\n- 第 1 页 / 共 10 页\n- 第 5 页 / 共 10 页", PdfBookmarkExport.format("v:node9", "不应出现.pdf", bms))
        assertEquals("PDF书签清单：空.pdf（共 0 项）\n暂无书签。", PdfBookmarkExport.format("f:/空.pdf", "空.pdf", emptyList()))
        assertEquals("PDF书签清单：未命名（共 1 项）\n- 第 3 页", PdfBookmarkExport.format("f:/x.pdf", "  ", listOf(PdfBookmark(pageIndex = 2, totalPages = 0, createdAt = 0L))))
        assertEquals("- 第 1 页", PdfBookmarkExport.lineOf(PdfBookmark(pageIndex = -5, totalPages = 0)))
        assertTrue(PdfBookmarkExport.isVaultKey("v:1"))
        assertFalse(PdfBookmarkExport.isVaultKey("f:/a.pdf"))
        // 209：normalizeExportFileName 既有口径不变（548 复用其上）
        assertEquals("a b c", EntryNotes.normalizeExportFileName("a/b\\c", "兜底"))
        assertEquals("兜底", EntryNotes.normalizeExportFileName(null, "兜底"))
        assertEquals("x".repeat(60), EntryNotes.normalizeExportFileName("x".repeat(100), "兜底"))
        // 531：书签落点与行读屏不变
        val list531 = listOf(PdfBookmark(0, 20), PdfBookmark(4, 20), PdfBookmark(9, 20))
        assertEquals(1, PdfBookmarks.bookmarkScrollTarget531(list531, 4, 20))
        assertEquals(-1, PdfBookmarks.bookmarkScrollTarget531(list531, 7, 20))
        assertEquals("第 5 页 / 共 20 页，当前页", PdfBookmarks.bookmarkRowContentDescription531("第 5 页 / 共 20 页", true))
        // 462：删/注钮读屏与时间行不变（548 不碰行内入口）
        assertEquals("删除第 5 页书签", PdfBookmarks.deleteBookmarkLabel462(4))
        assertEquals("编辑第 5 页书签备注", PdfBookmarks.noteBookmarkLabel462(4))
        assertEquals("● 03-05 12:30", PdfBookmarks.bookmarkTimeText462("03-05 12:30", true))
    }
}
