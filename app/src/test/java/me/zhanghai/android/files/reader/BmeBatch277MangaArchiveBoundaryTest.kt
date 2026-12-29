package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch277MangaArchiveBoundaryTest {

    @Test fun usablePageEntryRejectsEmptyAndFork() {
        assertNull(MangaBooks.pageRejectReason("001.jpg", 100L))
        assertEquals(MangaBooks.PageReject.EMPTY, MangaBooks.pageRejectReason("001.jpg", 0L))
        assertEquals(MangaBooks.PageReject.EMPTY, MangaBooks.pageRejectReason("001.jpg", -1L))
        assertEquals(MangaBooks.PageReject.RESOURCE_FORK, MangaBooks.pageRejectReason("__MACOSX/._001.jpg", 100L))
        assertEquals(MangaBooks.PageReject.RESOURCE_FORK, MangaBooks.pageRejectReason("folder/._002.png", 100L))
        assertTrue(MangaBooks.isUsablePageEntry("a/b/002.webp", 10L))
        assertFalse(MangaBooks.isUsablePageEntry("._001.jpg", 10L))
        assertFalse(MangaBooks.isUsablePageEntry("001.jpg", 0L))
    }

    @Test fun noUsablePagesMessageCategories() {
        assertEquals("压缩包内没有图片", MangaBooks.noUsablePagesMessage(0, 0, 0))
        assertEquals("压缩包内仅有资源叉条目，没有可读图片页", MangaBooks.noUsablePagesMessage(0, 2, 2))
        assertEquals("压缩包内的图片条目皆为空，没有可读图片页", MangaBooks.noUsablePagesMessage(3, 0, 3))
        assertEquals("压缩包内仅有资源叉条目，没有可读图片页", MangaBooks.noUsablePagesMessage(1, 1, 2))
        assertEquals("压缩包内没有图片", MangaBooks.noUsablePagesMessage(0, 0, 5))
    }

    @Test fun archiveDamageLabelCategories() {
        assertEquals("归档损坏", MangaBooks.archiveDamageLabel(java.util.zip.ZipException("bad header")))
        assertEquals("归档损坏", MangaBooks.archiveDamageLabel(java.io.EOFException("truncated")))
        assertEquals("归档损坏", MangaBooks.archiveDamageLabel(IllegalStateException("wrap", java.util.zip.ZipException("bad"))))
        assertEquals("无法读取", MangaBooks.archiveDamageLabel(IllegalStateException("other")))
        assertEquals("无法读取", MangaBooks.archiveDamageLabel(null))
    }
}
