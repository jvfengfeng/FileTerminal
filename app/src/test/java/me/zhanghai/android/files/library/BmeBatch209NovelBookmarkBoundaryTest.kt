package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第209批：小说书签与划线笔记边界纯逻辑单测（断言手工复算）。
class BmeBatch209NovelBookmarkBoundaryTest {

    @Test fun exportFileNameSanitized() {
        // 手工复算：路径分隔符与控制符折为空格，连续空白折叠，长度上限 60，纯符号回退兜底名
        assertEquals("a b c", EntryNotes.normalizeExportFileName("a/b\\c", "兜底"))
        assertEquals("a b", EntryNotes.normalizeExportFileName("a  \n\tb", "兜底"))
        assertEquals("兜底", EntryNotes.normalizeExportFileName("///\\", "兜底"))
        assertEquals("兜底", EntryNotes.normalizeExportFileName(null, "兜底"))
        assertEquals("x".repeat(60), EntryNotes.normalizeExportFileName("x".repeat(100), "兜底"))
        assertFalse(EntryNotes.normalizeExportFileName("../evil/name", "兜底").contains('/'))
    }

    @Test fun anchoredFractionChapterReorderFallback() {
        // 手工复算：段落锚点 (para+0.5)/count 与原 fraction 取均值钳制；段落越界钳末段；无段落信息回落原 fraction
        val bm = NovelBookmark(1, 0.0f, 0, 100L, "摘录")
        // 手算：paraFrac=(0+0.5)/10=0.05 与 base 0.0 取均值 = (0.0+0.05)*0.5 = 0.025（旧断言误写 0.05=未取均值的段落分）
        assertEquals(0.025f, NovelBookmarks.anchoredFraction(bm, 10))
        // 真正得 0.05 的合法情形：base=0.05、paraFrac=0.05 均值仍 0.05
        assertEquals(0.05f, NovelBookmarks.anchoredFraction(NovelBookmark(1, 0.05f, 0, 100L, "摘录"), 10))
        val bmEnd = NovelBookmark(1, 1.0f, 99, 100L, "摘录")
        assertEquals(0.975f, NovelBookmarks.anchoredFraction(bmEnd, 10))
        val bmNoPara = NovelBookmark(1, 0.3f, -1, 100L, "摘录")
        assertEquals(0.3f, NovelBookmarks.anchoredFraction(bmNoPara, 10))
        assertEquals(0.3f, NovelBookmarks.anchoredFraction(bmNoPara, 0))
    }

    @Test fun restoreTargetClampsAfterReorder() {
        // 手工复算：章节数变少（重排/改版）后越界章钳末章、负章钳 0、fraction 钳 0..1
        assertEquals(2 to 0.4f, NovelBookmarks.restoreTarget(NovelBookmark(9, 0.4f, 0, 0L, ""), 3))
        assertEquals(0 to 0.4f, NovelBookmarks.restoreTarget(NovelBookmark(-2, 0.4f, 0, 0L, ""), 3))
        assertEquals(1 to 1f, NovelBookmarks.restoreTarget(NovelBookmark(1, 2.5f, 0, 0L, ""), 3))
        assertEquals(0 to 0f, NovelBookmarks.restoreTarget(NovelBookmark(5, -1f, 0, 0L, ""), 0))
    }

    @Test fun dedupeAndExportIntegrity() {
        // 手工复算：同位置重复不新增（保留首条摘录）；保险箱导出恒占位不含摘录/批注；本地导出超长摘录截断 80
        val b1 = NovelBookmark(0, 0.2f, 2, 100L, "第一条摘录", "注一")
        val b2 = NovelBookmark(0, 0.8f, 2, 200L, "第二条摘录")
        val list = NovelBookmarks.add(listOf(b1), b2)
        assertEquals(1, list.size)
        assertEquals("第一条摘录", list[0].excerpt)
        val vline = BookmarkExport.lineOf("v:n1", NovelBookmark(0, 0.5f, 1, 100L, "秘密摘录", "秘密批注"), "秘密章名")
        assertTrue(vline.contains(BookmarkExport.VAULT_EXCERPT_PLACEHOLDER))
        assertFalse(vline.contains("秘密"))
        val longLine = NovelHighlightNotes.exportLine("f:/a.txt", NovelBookmark(0, 0.5f, 0, 100L, "y".repeat(200), "注"), "章一")
        assertTrue(longLine.contains("y".repeat(80)))
        assertFalse(longLine.contains("y".repeat(81)))
        assertTrue(longLine.endsWith("｜批注：注"))
    }
}
