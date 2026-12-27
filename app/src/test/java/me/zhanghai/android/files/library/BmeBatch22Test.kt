package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaBrightness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch22Test {

    // ---- 任务 1 漫画亮度档位纯逻辑（与小说/PDF 同口径、独立键 manga_prefs/brightness） ----
    @Test fun mangaBrightnessRules() {
        assertEquals(0, MangaBrightness.DEFAULT_INDEX)
        assertEquals(MangaBrightness.DEFAULT_INDEX, MangaBrightness.restoreIndex(99))
        assertEquals(MangaBrightness.DEFAULT_INDEX, MangaBrightness.restoreIndex(-1))
        assertEquals(4, MangaBrightness.restoreIndex(4))
        assertEquals("跟随系统", MangaBrightness.label(0))
        assertEquals("低", MangaBrightness.label(1))
        assertEquals("中", MangaBrightness.label(2))
        assertEquals("高", MangaBrightness.label(3))
        assertEquals("最亮", MangaBrightness.label(4))
        assertEquals("跟随系统", MangaBrightness.label(99))
        assertEquals(-1f, MangaBrightness.valueOf(0), 0.0001f)
        assertEquals(0.25f, MangaBrightness.valueOf(1), 0.0001f)
        assertEquals(0.5f, MangaBrightness.valueOf(2), 0.0001f)
        assertEquals(0.8f, MangaBrightness.valueOf(3), 0.0001f)
        assertEquals(1.0f, MangaBrightness.valueOf(4), 0.0001f)
        assertEquals(-1f, MangaBrightness.valueOf(99), 0.0001f)
        assertTrue(MangaBrightness.isSystem(0))
        assertTrue(MangaBrightness.isSystem(99))
        assertFalse(MangaBrightness.isSystem(3))
        assertEquals(1, MangaBrightness.next(0))
        assertEquals(0, MangaBrightness.next(4))
        assertEquals(-1f, MangaBrightness.exitValue(), 0.0001f)
        assertEquals("brightness", MangaBrightness.PREF_KEY)
    }

    // ---- 任务 2 PDF 书签导出文本与脱敏（本地含文件名，保险箱只页码） ----
    @Test fun pdfBookmarkExportRules() {
        val a = PdfBookmark(pageIndex = 4, totalPages = 20, createdAt = 1L)
        val b = PdfBookmark(pageIndex = 0, totalPages = 0, createdAt = 2L)
        val neg = PdfBookmark(pageIndex = -3, totalPages = -1, createdAt = 3L)
        // 单行：页码 1 起；totalPages>0 才附总页数；负页码规范化为第 1 页且不附总页数
        assertEquals("- 第 5 页 / 共 20 页", PdfBookmarkExport.lineOf(a))
        assertEquals("- 第 1 页", PdfBookmarkExport.lineOf(b))
        assertEquals("- 第 1 页", PdfBookmarkExport.lineOf(neg))
        // 整份清单：本地首行含文件名与计数；保险箱首行恒通用标题、不含文件名
        val localText = PdfBookmarkExport.format("f:/docs/a.pdf", "a.pdf", listOf(a, b))
        assertTrue(localText.startsWith("PDF书签清单：a.pdf（共 2 项）"))
        assertTrue(localText.contains("- 第 5 页 / 共 20 页"))
        assertTrue(localText.contains("- 第 1 页"))
        val vaultText = PdfBookmarkExport.format("v:secret", "机密文件名.pdf", listOf(a))
        assertTrue(vaultText.startsWith("保险箱PDF书签清单（共 1 项）"))
        assertFalse(vaultText.contains("机密文件名.pdf"))
        assertTrue(vaultText.contains("- 第 5 页 / 共 20 页"))
        // 空清单与空白文件名回退
        assertEquals("PDF书签清单：空.pdf（共 0 项）\n暂无书签。", PdfBookmarkExport.format("f:/x", "空.pdf", emptyList()))
        // 手算口径：format 对空白文件名走 ifBlank 回退「未命名」，故首行为 PDF书签清单：未命名（共 1 项）
        assertTrue(PdfBookmarkExport.format("f:/x", "  ", listOf(b)).startsWith("PDF书签清单：未命名（共 1 项）"))
        assertTrue(PdfBookmarkExport.isVaultKey("v:1"))
        assertFalse(PdfBookmarkExport.isVaultKey("f:/a.pdf"))
    }

    // ---- 任务 3 继续专区数量档位（6/12/24/全部，默认 12 与旧版一致） ----
    @Test fun continueLimitRules() {
        assertEquals(1, ContinueLimit.DEFAULT_INDEX)
        assertEquals(ContinueLimit.DEFAULT_INDEX, ContinueLimit.restoreIndex(99))
        assertEquals(ContinueLimit.DEFAULT_INDEX, ContinueLimit.restoreIndex(-1))
        assertEquals(0, ContinueLimit.restoreIndex(0))
        assertEquals(3, ContinueLimit.restoreIndex(3))
        assertEquals("6 条", ContinueLimit.label(0))
        assertEquals("12 条", ContinueLimit.label(1))
        assertEquals("24 条", ContinueLimit.label(2))
        assertEquals("全部", ContinueLimit.label(3))
        assertEquals("12 条", ContinueLimit.label(99))
        assertEquals(6, ContinueLimit.limitOf(0))
        assertEquals(12, ContinueLimit.limitOf(1))
        assertEquals(24, ContinueLimit.limitOf(2))
        assertEquals(Int.MAX_VALUE, ContinueLimit.limitOf(3))
        assertEquals(12, ContinueLimit.limitOf(99))
        assertTrue(ContinueLimit.isAll(3))
        assertFalse(ContinueLimit.isAll(1))
        assertFalse(ContinueLimit.isAll(99))
        assertEquals(0, ContinueLimit.next(3))
        assertEquals(2, ContinueLimit.next(1))
        assertEquals("continue_limit", ContinueLimit.PREF_KEY)
        // 截取口径：仅截条数、不改顺序；列表短于档位时全取；「全部」全取
        val items = (1..30).toList()
        assertEquals(6, ContinueLimit.take(items, 0).size)
        assertEquals(12, ContinueLimit.take(items, 1).size)
        assertEquals(24, ContinueLimit.take(items, 2).size)
        assertEquals(30, ContinueLimit.take(items, 3).size)
        assertEquals(listOf(1, 2, 3), ContinueLimit.take(listOf(1, 2, 3), 0))
        assertEquals(listOf(1, 2, 3), ContinueLimit.take(listOf(1, 2, 3), 3))
        assertEquals(emptyList<Int>(), ContinueLimit.take(emptyList<Int>(), 1))
        // 非法档位回退默认 12 条截取
        assertEquals(12, ContinueLimit.take(items, 99).size)
    }
}
