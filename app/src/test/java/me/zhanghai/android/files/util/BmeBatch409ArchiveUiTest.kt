package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch409ArchiveUiTest {
    @Test fun stripKnownArchiveSuffix409() {
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack.zip"))
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack.ZIP"))
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack.tar.xz"))
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack.7z"))
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack.tar.gz"))
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack.tgz"))
        // 纯后缀整体（剥离须留非空主名）与未知扩展原样
        assertEquals(".zip", FileNameRules.stripKnownArchiveSuffix409(".zip"))
        assertEquals("photo.jpg", FileNameRules.stripKnownArchiveSuffix409("photo.jpg"))
        assertEquals("pack.tar", FileNameRules.stripKnownArchiveSuffix409("pack.tar"))
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack"))
    }
    @Test fun withArchiveSuffix409Dedupes() {
        assertEquals("pack.zip", FileNameRules.withArchiveSuffix409("pack.zip", "zip"))
        assertEquals("pack.tar.xz", FileNameRules.withArchiveSuffix409("pack.zip", "tar.xz"))
        assertEquals("pack.7z", FileNameRules.withArchiveSuffix409("pack.tar.xz", "7z"))
        assertEquals("pack.zip", FileNameRules.withArchiveSuffix409("pack", "zip"))
        assertEquals("photo.jpg.zip", FileNameRules.withArchiveSuffix409("photo.jpg", "zip"))
        assertEquals("", FileNameRules.withArchiveSuffix409("", "zip"))
        // 第405批既有口径回归
        assertEquals("pack.zip", FileNameRules.withArchiveSuffix405("pack", "zip"))
        assertEquals("", FileNameRules.withArchiveSuffix405("", "zip"))
    }
    @Test fun archivePasswordMismatch409() {
        assertFalse(FileNameRules.archivePasswordMismatch409("", ""))
        assertFalse(FileNameRules.archivePasswordMismatch409("secret", "secret"))
        assertFalse(FileNameRules.archivePasswordMismatch409("", null))
        assertTrue(FileNameRules.archivePasswordMismatch409("secret", "secre1"))
        assertTrue(FileNameRules.archivePasswordMismatch409("secret", ""))
        assertTrue(FileNameRules.archivePasswordMismatch409("secret", null))
        assertTrue(FileNameRules.archivePasswordMismatch409("", "x"))
    }
}
