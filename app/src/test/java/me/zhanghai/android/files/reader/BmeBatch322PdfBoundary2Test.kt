package me.zhanghai.android.files.reader

import me.zhanghai.android.files.ui.reader.PdfBrightness
import me.zhanghai.android.files.ui.reader.PdfPageJump
import me.zhanghai.android.files.ui.reader.PdfReaderPrefsLogic
import me.zhanghai.android.files.ui.reader.PdfReaderSettings
import me.zhanghai.android.files.ui.reader.PdfScrollDirection
import me.zhanghai.android.files.ui.reader.PdfThumbnails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BmeBatch322PdfBoundary2Test {

    @Test fun oversizeErrorLineClassified() {
        assertEquals("无法打开 PDF：文件过大，超过内存解密上限（128 MB），无法直接打开。", ReaderBounds.pdfOpenErrorLine(IOException("文件过大（超过 128 MB）")))
        assertEquals("无法打开 PDF：文件过大，超过内存解密上限（128 MB），无法直接打开。", ReaderBounds.pdfOpenErrorLine(IOException("wrapper", IOException("too large"))))
        // 密码类优先于超限类（同链两种标记时先归密码），与既有密码优先口径一致
        assertEquals("无法打开 PDF：文件可能已加密或需要密码，无法直接打开。", ReaderBounds.pdfOpenErrorLine(IOException("password file too large")))
        assertEquals("无法打开 PDF：文件过大，超过内存解密上限（128 MB），无法直接打开。", ReaderBounds.pdfOpenErrorLine(IOException("corrupt too large")))
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。", ReaderBounds.pdfOpenErrorLine(IOException("unreadable")))
    }

    @Test fun pageJumpAcceptsInput() {
        assertTrue(PdfPageJump.acceptsInput("5", 10))
        assertTrue(PdfPageJump.acceptsInput(" 5 ", 10))
        assertTrue(PdfPageJump.acceptsInput("0", 10))
        assertTrue(PdfPageJump.acceptsInput("999999999", 10))
        assertFalse(PdfPageJump.acceptsInput("", 10))
        assertFalse(PdfPageJump.acceptsInput("abc", 10))
        assertFalse(PdfPageJump.acceptsInput(null, 10))
        assertFalse(PdfPageJump.acceptsInput("9999999999", 10))
        assertFalse(PdfPageJump.acceptsInput("3", 0))
        assertFalse(PdfPageJump.acceptsInput("3", -1))
        assertNull(PdfPageJump.targetPage("9999999999", 10))
    }

    @Test fun scrollDirectionAndRestoreRegression() {
        assertEquals(PdfScrollDirection.Direction.VERTICAL, PdfScrollDirection.restore(false, true))
        assertEquals(PdfScrollDirection.Direction.HORIZONTAL, PdfScrollDirection.restore(true, true))
        assertEquals(PdfScrollDirection.Direction.VERTICAL, PdfScrollDirection.restore(true, false))
        assertEquals(true, PdfScrollDirection.toStored(PdfScrollDirection.Direction.HORIZONTAL))
        assertEquals(0, PdfReaderPrefsLogic.restore(PdfReaderSettings(fitPolicy = -7)).fitPolicy)
        assertEquals(2, PdfReaderPrefsLogic.restore(PdfReaderSettings(fitPolicy = 99)).fitPolicy)
        assertEquals(0, PdfReaderPrefsLogic.restore(PdfReaderSettings(spacing = -3)).spacing)
        assertEquals(32, PdfReaderPrefsLogic.restore(PdfReaderSettings(spacing = 99)).spacing)
    }

    @Test fun brightnessAndThumbHighlightRegression() {
        assertEquals(0, PdfBrightness.restoreIndex(99))
        assertEquals(-1f, PdfBrightness.valueOf(99))
        assertEquals(-1f, PdfBrightness.exitValue())
        assertEquals(1, PdfThumbnails.batchOf(30, 100))
        assertEquals(IntRange.EMPTY, PdfThumbnails.loadWindow(0, 0))
        assertEquals("第 4 页", PdfThumbnails.thumbLabel(3, true))
        assertEquals("第 4 页", PdfThumbnails.thumbLabel(3, false))
    }
}
