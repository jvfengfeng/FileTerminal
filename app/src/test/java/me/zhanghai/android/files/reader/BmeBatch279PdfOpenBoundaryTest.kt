package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.util.zip.ZipException

// 第279批口径随第303批收紧：detail 不再透出原始异常串，只留归类句
class BmeBatch279PdfOpenBoundaryTest {

    @Test fun restorePageClampsLongAndNegative() {
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(-5L, 10))
        assertEquals(9, ReaderBounds.pdfRestorePageIndex(9999999999L, 10))
        assertEquals(19, ReaderBounds.pdfRestorePageIndex(19L, 20))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(5L, 0))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(null, 10))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(0L, 0))
    }

    @Test fun openErrorPasswordCategory() {
        assertEquals("无法打开 PDF：文件可能已加密或需要密码，无法直接打开。", ReaderBounds.pdfOpenErrorLine(IOException("Password required")))
        assertEquals("无法打开 PDF：文件可能已加密或需要密码，无法直接打开。", ReaderBounds.pdfOpenErrorLine(IOException("needs password and corrupt")))
    }

    @Test fun openErrorCorruptCategoryViaCauseChain() {
        assertEquals("无法打开 PDF：文件可能已损坏或格式不支持，无法读取页面。", ReaderBounds.pdfOpenErrorLine(IOException("wrapper", ZipException("bad zip"))))
        assertEquals("无法打开 PDF：文件可能已损坏或格式不支持，无法读取页面。", ReaderBounds.pdfOpenErrorLine(IOException("invalid pdf")))
    }

    @Test fun openErrorUnknownAndNull() {
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。", ReaderBounds.pdfOpenErrorLine(IllegalStateException("boom")))
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。", ReaderBounds.pdfOpenErrorLine(null))
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。", ReaderBounds.pdfOpenErrorLine(IllegalStateException("无法解密该文件")))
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
        assertEquals(true, ReaderBounds.pdfThumbShouldShowFailure(false, once, 3))
        assertEquals(false, ReaderBounds.pdfThumbShouldShowFailure(true, once, 3))
        assertEquals(false, ReaderBounds.pdfThumbShouldShowFailure(false, once, 4))
    }
}
