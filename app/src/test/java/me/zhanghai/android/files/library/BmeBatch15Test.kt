package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaPageMargin
import me.zhanghai.android.files.ui.reader.PdfScrollDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch15Test {

    // ---- 任务 1 漫画页边距档位钳制纯逻辑 ----
    @Test fun mangaPageMarginRules() {
        assertEquals(MangaPageMargin.DEFAULT_INDEX, MangaPageMargin.restoreIndex(99))
        assertEquals(MangaPageMargin.DEFAULT_INDEX, MangaPageMargin.restoreIndex(-1))
        assertEquals(8, MangaPageMargin.dpOf(MangaPageMargin.DEFAULT_INDEX))
        assertEquals(0, MangaPageMargin.dpOf(0))
        assertEquals(24, MangaPageMargin.dpOf(4))
        // 步进钳到两端
        assertEquals(0, MangaPageMargin.step(0, -1))
        assertEquals(MangaPageMargin.LEVELS_DP.size - 1, MangaPageMargin.step(MangaPageMargin.LEVELS_DP.size - 1, 1))
        assertEquals(3, MangaPageMargin.step(1, 2))
        // 存量 dp 就近恢复
        assertEquals(2, MangaPageMargin.nearestIndex(9))
        assertEquals(0, MangaPageMargin.nearestIndex(-100))
        assertEquals(4, MangaPageMargin.nearestIndex(1000))
        assertEquals(8, MangaPageMargin.clampDp(9))
        assertEquals("8dp", MangaPageMargin.label(2))
        // 条漫恒 0，分页应用档位
        assertEquals(0, MangaPageMargin.effectiveDp(3, 2))
        assertEquals(16, MangaPageMargin.effectiveDp(3, 0))
        assertEquals(16, MangaPageMargin.effectiveDp(3, 1))
        assertTrue(MangaPageMargin.dpOf(99) >= 0)
    }

    // ---- 任务 2 PDF 滚动方向切换纯逻辑 ----
    @Test fun pdfScrollDirectionRules() {
        assertEquals(PdfScrollDirection.Direction.HORIZONTAL, PdfScrollDirection.fromStored(true))
        assertEquals(PdfScrollDirection.Direction.VERTICAL, PdfScrollDirection.fromStored(false))
        assertTrue(PdfScrollDirection.toStored(PdfScrollDirection.Direction.HORIZONTAL))
        assertFalse(PdfScrollDirection.toStored(PdfScrollDirection.Direction.VERTICAL))
        // 往返一致
        assertEquals(PdfScrollDirection.Direction.HORIZONTAL, PdfScrollDirection.fromStored(PdfScrollDirection.toStored(PdfScrollDirection.Direction.HORIZONTAL)))
        assertEquals(PdfScrollDirection.Direction.VERTICAL, PdfScrollDirection.fromStored(PdfScrollDirection.toStored(PdfScrollDirection.Direction.VERTICAL)))
        // toggle互翻；label 非空且互异
        assertEquals(PdfScrollDirection.Direction.HORIZONTAL, PdfScrollDirection.toggle(PdfScrollDirection.Direction.VERTICAL))
        assertEquals(PdfScrollDirection.Direction.VERTICAL, PdfScrollDirection.toggle(PdfScrollDirection.Direction.HORIZONTAL))
        assertTrue(PdfScrollDirection.label(PdfScrollDirection.Direction.VERTICAL).contains("纵"))
        assertTrue(PdfScrollDirection.label(PdfScrollDirection.Direction.HORIZONTAL).contains("横"))
        // 无存量默认纵向；有存量按布尔恢复
        assertEquals(PdfScrollDirection.Direction.VERTICAL, PdfScrollDirection.restore(false, true))
        assertEquals(PdfScrollDirection.Direction.HORIZONTAL, PdfScrollDirection.restore(true, true))
        assertEquals(PdfScrollDirection.Direction.VERTICAL, PdfScrollDirection.restore(true, false))
    }

    // ---- 任务 3 媒体库条目清单文本格式化纯逻辑 ----
    @Test fun libraryExportListRules() {
        fun item(key: String, type: String, title: String, fav: Boolean = false) =
            MediaItem(key = key, type = type, title = title, addedAt = 1L, favorite = fav)
        fun prog(key: String, type: String, value: Long, total: Long) =
            MediaProgress(key = key, type = type, title = "", value = value, extra = null, updatedAt = 1L, total = total)
        val local = item("f:/Download/某小说.txt", MediaLibrary.TYPE_NOVEL, "某小说", true)
        val vault = item("v:secret-id", MediaLibrary.TYPE_VIDEO, "保险箱视频标题不应导出")
        val entries = MediaLibraryQuery.entries(
            listOf(local, vault),
            listOf(prog(local.key, MediaLibrary.TYPE_NOVEL, 50, 100), prog(vault.key, MediaLibrary.TYPE_VIDEO, 30_000, 60_000))
        )
        val text = LibraryExportList.format(entries)
        // 本地导出标题与进度，保险箱只类型/进度不导出标题
        assertTrue(text.contains("某小说"))
        assertTrue(text.contains("50/100"))
        assertTrue(text.contains("50%"))
        assertFalse(text.contains("保险箱视频标题不应导出"))
        assertTrue(text.contains("保险箱条目"))
        assertTrue(text.contains("30000/60000"))
        assertTrue(text.startsWith("文件终端媒体库清单：共 2 项（本地 1 项，保险箱 1 项）"))
        // 标题换行被净化、空标题占位
        val weird = MediaLibraryQuery.entries(listOf(item("f:/a.txt", MediaLibrary.TYPE_NOVEL, "甲\n乙"), item("f:/b.txt", MediaLibrary.TYPE_PDF, "")), emptyList())
        val weirdText = LibraryExportList.format(weird)
        // 标题内换行已净化为单行（断言对象应为标题原文甲\\n乙，不能用乙\\n：清单行间本身以换行分隔）
        assertFalse(weirdText.contains("甲\n乙"))
        assertTrue(weirdText.contains("甲 乙"))
        assertFalse(LibraryExportList.lineOf(weird[0]).contains("\n"))
        assertTrue(weirdText.contains("（无标题）"))
        // 空列表仅统计行；无进度不输出进度段
        assertEquals("文件终端媒体库清单：共 0 项（本地 0 项，保险箱 0 项）", LibraryExportList.format(emptyList()))
        assertFalse(LibraryExportList.lineOf(weird[0]).contains("进度"))
        // 未知类型原样标签回退
        assertEquals("其他", LibraryExportList.typeLabel(""))
    }
}
