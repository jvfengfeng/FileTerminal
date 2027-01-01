package me.zhanghai.android.files.provider.archive

import me.zhanghai.android.files.filejob.FileJobNotificationRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B428 archive browse empty state, entry count and size lines, kind mark. Hand computed from implementation.
class BmeBatch428ArchiveBrowseUiTest {

    @Test fun entryCountLine() {
        // 0 -> empty archive wording; positive -> count items; negative clamped to 0
        assertEquals("空压缩包", ArchiveLimits.entryCountLine428(0))
        assertEquals("空压缩包", ArchiveLimits.entryCountLine428(-3))
        assertEquals("共 1 项", ArchiveLimits.entryCountLine428(1))
        assertEquals("共 42 项", ArchiveLimits.entryCountLine428(42))
        assertEquals("共 50000 项", ArchiveLimits.entryCountLine428(50000))
    }

    @Test fun entrySizeLine() {
        // bytes > 0 and text non blank -> prefixed size; zero or blank -> empty
        assertEquals("大小 1.0 KB", ArchiveLimits.entrySizeLine428(1024L, " 1.0 KB "))
        assertEquals("大小 5 B", ArchiveLimits.entrySizeLine428(5L, "5 B"))
        assertEquals("", ArchiveLimits.entrySizeLine428(0L, "0 B"))
        assertEquals("", ArchiveLimits.entrySizeLine428(-1L, "x"))
        assertEquals("", ArchiveLimits.entrySizeLine428(100L, null))
        assertEquals("", ArchiveLimits.entrySizeLine428(100L, "   "))
    }

    @Test fun entryKindMark() {
        assertEquals("文件夹", ArchiveLimits.entryKindMark428(true))
        assertEquals("文件", ArchiveLimits.entryKindMark428(false))
    }

    @Test fun regression243338391() {
        assertEquals("photo.jpg", ArchiveLimits.displayEntryName("DCIM/photo.jpg"))
        assertEquals("sub", ArchiveLimits.displayEntryName("a/b/sub/"))
        assertEquals("ok.txt", ArchiveLimits.truncateEntryName("  ok.txt  ", 28))
        assertEquals("", ArchiveLimits.directoryDescription391(false))
        assertEquals("加密", ArchiveLimits.directoryDescription391(true))
        assertEquals("t · 1 KB · 加密", ArchiveLimits.fileDescription("t", "1 KB", " · ", true))
        assertEquals("photo.jpg", FileJobNotificationRules.extractProgressText("DCIM/photo.jpg"))
        assertFalse(ArchiveLimits.entryCountLine428(3).contains("大小"))
        assertTrue(ArchiveLimits.entrySizeLine428(10L, "10 B").startsWith("大小 "))
    }
}
