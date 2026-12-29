package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.zip.ZipException

// 第279批：手工复算打开失败分类、恢复页码钳制、缩略图失败占位与失败记账，与 ReaderBounds 新口径逐字对账
class BmeBatch279PdfOpenBoundaryTest {

    @Test fun restorePageClampsLongAndNegative() {
        // 负值钳到首 页；超 Int 大值钳到末页；总页未知只钳下界；空值回首 页
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(-5L, 10))
        assertEquals(9, ReaderBounds.pdfRestorePageIndex(9999999999L, 10))
        assertEquals(19, ReaderBounds.pdfRestorePageIndex(19L, 20))
        assertEquals(5, ReaderBounds.pdfRestorePageIndex(5L, 0))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(null, 10))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(0L, 0))
    }

    @Test fun openErrorPasswordCategory() {
        // 密码类优先于损坏类，detail 截断附括号
        assertEquals("无法打开 PDF：文件可能已加密或需要密码，无法直接打开。(Password required)",
            ReaderBounds.pdfOpenErrorLine(IOException("Password required")))
        assertEquals("无法打开 PDF：文件可能已加密或需要密码，无法直接打开。(needs password and corrupt)",
            ReaderBounds.pdfOpenErrorLine(IOException("needs password and corrupt")))
    }

    @Test fun openErrorCorruptCategoryViaCauseChain() {
        // cause 链含 ZipException 归损坏
        assertEquals("无法打开 PDF：文件可能已损坏或格式不支持，无法读取页面。(wrapper)",
            ReaderBounds.pdfOpenErrorLine(IOException("wrapper", ZipException("bad zip"))))
        assertEquals("无法打开 PDF：文件可能已损坏或格式不支持，无法读取页面。(invalid pdf)",
            ReaderBounds.pdfOpenErrorLine(IOException("invalid pdf")))
    }

    @Test fun openErrorUnknownAndNull() {
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。(boom)",
            ReaderBounds.pdfOpenErrorLine(IllegalStateException("boom")))
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。",
            ReaderBounds.pdfOpenErrorLine(null))
        // 保险箱无法解密该文件 走通用类别（真实原因类别不误报损坏）
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。(无法解密该文件)",
            ReaderBounds.pdfOpenErrorLine(IllegalStateException("无法解密该文件")))
    }

    @Test fun thumbPlaceholderAndFailedSet() {
        assertEquals("1 页 · 暂不可用", ReaderBounds.pdfThumbPlaceholderLine(0))
        assertEquals("5 页 · 暂不可用", ReaderBounds.pdfThumbPlaceholderLine(4))
        assertEquals("1 页 · 暂不可用", ReaderBounds.pdfThumbPlaceholderLine(-3))
        val start = emptySet<Int>()
        val once = ReaderBounds.pdfThumbFailedWith(start, 3)
        assertEquals(setOf(3), once)
        assertEquals(setOf(3), ReaderBounds.pdfThumbFailedWith(once, 3))
        assertEquals(setOf(3, 4), ReaderBounds.pdfThumbFailedWith(once, 4))
        assertEquals(once, ReaderBounds.pdfThumbFailedWith(once, -1))
        assertTrue(ReaderBounds.pdfThumbShouldShowFailure(false, once, 3))
        assertFalse(ReaderBounds.pdfThumbShouldShowFailure(true, once, 3))
        assertFalse(ReaderBounds.pdfThumbShouldShowFailure(false, once, 4))
    }
}
