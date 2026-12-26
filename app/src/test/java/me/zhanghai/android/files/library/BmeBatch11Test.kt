package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaZoomLock
import me.zhanghai.android.files.ui.reader.ParagraphCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch11Test {

    // ---- 任务 1 小说段落复制纯逻辑 ----
    @Test fun paragraphCopyRules() {
        val text = "第一段  开始\n换行续\n\n  第二段\t内容  \n\n\n第三段"
        // 按空行切分（与既有段落索引口径一致），空白折叠规范化
        assertEquals(3, ParagraphCopy.paragraphsOf(text).size)
        assertEquals("第一段 开始 换行续", ParagraphCopy.paragraphAt(text, 0))
        assertEquals("第二段 内容", ParagraphCopy.paragraphAt(text, 1))
        assertEquals("第三段", ParagraphCopy.paragraphAt(text, 99))
        assertEquals("", ParagraphCopy.paragraphAt("", 0))
        assertEquals("a b c", ParagraphCopy.normalize("  a\n\tb   c  "))
        assertEquals("", ParagraphCopy.normalize("   \n  "))
        // 本地可复制，保险箱恒禁止，空段落不可复制
        assertTrue(ParagraphCopy.canCopy("f:/b/novel.txt", "正文"))
        assertFalse(ParagraphCopy.canCopy("v:node1", "正文"))
        assertFalse(ParagraphCopy.canCopy("f:/b/novel.txt", "   "))
        assertEquals("正文", ParagraphCopy.textToCopy("f:/b/novel.txt", " 正文 "))
        assertNull(ParagraphCopy.textToCopy("v:node1", "正文"))
        assertNull(ParagraphCopy.textToCopy("f:/b/novel.txt", ""))
    }

    // ---- 任务 2 漫画缩放锁定纯逻辑 ----
    @Test fun mangaZoomLockRules() {
        // 钳制到 [1.0, 4.0]，非有限数回退 1.0
        assertEquals(1.0f, MangaZoomLock.clamp(0.5f), 0.0001f)
        assertEquals(2.5f, MangaZoomLock.clamp(2.5f), 0.0001f)
        assertEquals(4.0f, MangaZoomLock.clamp(9.0f), 0.0001f)
        assertEquals(1.0f, MangaZoomLock.clamp(Float.NaN), 0.0001f)
        // 双击在 1.0 与 2.0 间切换
        assertEquals(2.0f, MangaZoomLock.toggleOnDoubleTap(1.0f), 0.0001f)
        assertEquals(1.0f, MangaZoomLock.toggleOnDoubleTap(2.0f), 0.0001f)
        assertEquals(1.0f, MangaZoomLock.toggleOnDoubleTap(1.5f), 0.0001f)
        assertTrue(MangaZoomLock.isZoomed(2.0f))
        assertFalse(MangaZoomLock.isZoomed(1.0f))
        // 翻页：锁定保持倍率（钳制后），关闭回 1.0
        assertEquals(2.0f, MangaZoomLock.scaleOnPageChange(2.0f, true), 0.0001f)
        assertEquals(4.0f, MangaZoomLock.scaleOnPageChange(9.0f, true), 0.0001f)
        assertEquals(1.0f, MangaZoomLock.scaleOnPageChange(2.0f, false), 0.0001f)
    }

    // ---- 任务 3 条目显示名校验纯逻辑 ----
    @Test fun displayNameValidationRules() {
        // trim、超长截断到 80、空名判 EMPTY
        assertEquals("书名", DisplayNameValidation.normalize("  书名  "))
        assertEquals(80, DisplayNameValidation.normalize("a".repeat(120)).length)
        assertEquals(DisplayNameValidation.Status.EMPTY, DisplayNameValidation.validate("   ").status)
        assertEquals(DisplayNameValidation.Status.EMPTY, DisplayNameValidation.validate(null).status)
        assertEquals(DisplayNameValidation.Status.OK, DisplayNameValidation.validate(" 新名字 ").status)
        assertEquals("新名字", DisplayNameValidation.validate(" 新名字 ").normalizedName)
        // 可改名：条目须存在、校验通过；保险箱额外要求已解锁
        assertTrue(DisplayNameValidation.canRename(true, false, false, "新名字"))
        assertFalse(DisplayNameValidation.canRename(false, false, true, "新名字"))
        assertFalse(DisplayNameValidation.canRename(true, false, true, "  "))
        assertTrue(DisplayNameValidation.canRename(true, true, true, "新名字"))
        assertFalse(DisplayNameValidation.canRename(true, true, false, "新名字"))
    }
}
