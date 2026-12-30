package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.IOException
import java.util.zip.ZipException
import me.zhanghai.android.files.library.MediaEntry
import me.zhanghai.android.files.library.MediaItem
import me.zhanghai.android.files.library.MediaProgress
import me.zhanghai.android.files.library.MediaReadState
import me.zhanghai.android.files.library.PdfReadingStats

class BmeBatch303PdfProgressTest {

    @Test fun lastPageSavesTotalAndResumesOnLastPage() {
        // 手工核算：10 页最后一页下标 9 落盘为总量 10；恢复 saved 等于总量钳末页 9；中间页 4 原样；单页书下标 0 落盘 1；空书 0
        assertEquals(10L, ReaderBounds.pdfProgressValueForSave(9, 10))
        assertEquals(9, ReaderBounds.pdfRestorePageIndex(10L, 10))
        assertEquals(4L, ReaderBounds.pdfProgressValueForSave(4, 10))
        assertEquals(4, ReaderBounds.pdfRestorePageIndex(4L, 10))
        assertEquals(1L, ReaderBounds.pdfProgressValueForSave(0, 1))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(1L, 1))
        assertEquals(0L, ReaderBounds.pdfProgressValueForSave(0, 0))
        assertEquals(0L, ReaderBounds.pdfProgressValueForSave(-2, 10))
        assertEquals(9, ReaderBounds.pdfRestorePageIndex(99L, 10))
        val entry = MediaEntry(MediaItem(key = "f:/a.pdf", type = "pdf", title = "a", addedAt = 0L), MediaProgress(key = "f:/a.pdf", type = "pdf", title = "a", value = ReaderBounds.pdfProgressValueForSave(9, 10), extra = null, updatedAt = 0L, total = 10L))
        assertEquals(100, entry.percent)
        assertEquals(MediaReadState.FINISHED, entry.readState)
        assertEquals(true, PdfReadingStats.isFinished(9, 10))
        assertEquals(false, PdfReadingStats.isFinished(8, 10))
        assertEquals(0, PdfReadingStats.remainingPages(9, 10))
    }

    @Test fun openErrorClassifiedWithoutRawDetail() {
        // 手工核算：密码类优先、损坏类次之、未知回落通用句；detail 一律不透出（不含路径与原始串）
        assertEquals("无法打开 PDF：文件可能已加密或需要密码，无法直接打开。", ReaderBounds.pdfOpenErrorLine(IOException("Password required")))
        assertEquals("无法打开 PDF：文件可能已加密或需要密码，无法直接打开。", ReaderBounds.pdfOpenErrorLine(IOException("needs password and corrupt")))
        assertEquals("无法打开 PDF：文件可能已损坏或格式不支持，无法读取页面。", ReaderBounds.pdfOpenErrorLine(IOException("wrapper", ZipException("bad zip"))))
        assertEquals("无法打开 PDF：文件可能已损坏或格式不支持，无法读取页面。", ReaderBounds.pdfOpenErrorLine(IOException("invalid pdf")))
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。", ReaderBounds.pdfOpenErrorLine(IllegalStateException("boom")))
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。", ReaderBounds.pdfOpenErrorLine(null))
        assertEquals("无法打开 PDF：无法读取文件，请确认文件完整后重试。", ReaderBounds.pdfOpenErrorLine(IllegalStateException("无法解密该文件")))
        val withPath = ReaderBounds.pdfOpenErrorLine(IOException("failed /sdcard/Download/secret.pdf corrupt"))
        assertEquals("无法打开 PDF：文件可能已损坏或格式不支持，无法读取页面。", withPath)
        assertFalse(withPath.contains("/sdcard"))
    }
}
