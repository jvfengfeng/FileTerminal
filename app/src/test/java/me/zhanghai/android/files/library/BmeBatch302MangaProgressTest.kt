package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import me.zhanghai.android.files.reader.MangaPaging
import me.zhanghai.android.files.reader.MangaBooks

class BmeBatch302MangaProgressTest {

    @Test fun lastPageSavesTotalAndResumesOnLastPage() {
        // 手工核算：10 页存最后一页下标 9 落盘为总量 10；恢复 saved 等于总量钳末页 9；中间页 4 存恢复均原样
        assertEquals(10L, MangaPaging.progressValueForSave(9, 10))
        assertEquals(9, MangaPaging.resumePageFromSaved(10L, 10))
        assertEquals(4L, MangaPaging.progressValueForSave(4, 10))
        assertEquals(4, MangaPaging.resumePageFromSaved(4L, 10))
        assertEquals(1L, MangaPaging.progressValueForSave(0, 1))
        assertEquals(0, MangaPaging.resumePageFromSaved(1L, 1))
        assertEquals(0L, MangaPaging.progressValueForSave(0, 0))
        assertEquals(0, MangaPaging.resumePageFromSaved(0L, 0))
        assertEquals(0L, MangaPaging.progressValueForSave(-2, 10))
        assertEquals(9, MangaPaging.resumePageFromSaved(99L, 10))
        val finished = MediaEntry(MediaItem(key = "f:/a.cbz", type = "manga", title = "a", addedAt = 0L), MediaProgress(key = "f:/a.cbz", type = "manga", title = "a", value = MangaPaging.progressValueForSave(9, 10), extra = null, updatedAt = 0L, total = 10L))
        assertEquals(100, finished.percent)
        assertEquals(MediaReadState.FINISHED, finished.readState)
        assertTrue(MangaPageSpeed.isFinished(finished.progress!!.value, finished.progress!!.total))
        assertEquals(0L, MangaPageSpeed.remainingPages(finished.progress!!.value, finished.progress!!.total))
    }

    @Test fun damagedPageUsesClassifiedMessageWithoutRawPath() {
        // 手工核算：损坏类关键字命中归类文案；空格不足类命中空间不足文案；技术细节截断至 60 字；详情拼接含归类句
        val corrupt = IOException("invalid zip header")
        assertEquals(ErrorMessageRules.Category.CORRUPT, ErrorMessageRules.classify(corrupt))
        val described = ErrorMessageRules.describeFailure("读取本页", null, corrupt)
        assertTrue(described.startsWith("读取本页失败"))
        assertTrue(described.contains("损坏"))
        val space = IOException("No space left on device")
        assertEquals(ErrorMessageRules.Category.NO_SPACE, ErrorMessageRules.classify(space))
        assertEquals(61, ErrorMessageRules.truncateDetail("x".repeat(90)).length)
        assertEquals("无法读取", MangaBooks.archiveDamageLabel(IOException("boom")))
        assertEquals("归档损坏", MangaBooks.archiveDamageLabel(IOException("x", java.util.zip.ZipException("bad"))))
    }
}
