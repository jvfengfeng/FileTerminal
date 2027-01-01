package me.zhanghai.android.files.provider.archive

import me.zhanghai.android.files.filejob.ZipArchiveRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch391ArchiveBrowseUiTest {

    @Test fun directoryDescriptionTiers() {
        assertEquals("", ArchiveLimits.directoryDescription391(false))
        assertEquals("加密", ArchiveLimits.directoryDescription391(true))
        assertEquals(2, ArchiveLimits.directoryDescription391(true).length)
        // 既有文件行口径回归
        assertEquals("", ArchiveLimits.encryptedSuffix(false))
        assertEquals(" · 加密", ArchiveLimits.encryptedSuffix(true))
        assertEquals("t · 1 KB · 加密", ArchiveLimits.fileDescription("t", "1 KB", " · ", true))
    }

    @Test fun badgeStateDescriptionTiers() {
        assertEquals("", ArchiveLimits.badgeStateDescription391(false, false, false, false))
        assertEquals("加密文件", ArchiveLimits.badgeStateDescription391(false, false, false, true))
        assertEquals("加密目录", ArchiveLimits.badgeStateDescription391(true, false, false, true))
        assertEquals("符号链接", ArchiveLimits.badgeStateDescription391(false, false, true, false))
        assertEquals("损坏的符号链接", ArchiveLimits.badgeStateDescription391(false, true, true, false))
        assertEquals(7, ArchiveLimits.badgeStateDescription391(false, true, true, false).length)
        assertEquals(4, ArchiveLimits.badgeStateDescription391(false, false, true, false).length)
        assertEquals(4, ArchiveLimits.badgeStateDescription391(false, false, false, true).length)
        assertEquals(4, ArchiveLimits.badgeStateDescription391(true, false, false, true).length)
    }

    @Test fun conflictParentTruncatesLongName() {
        assertEquals("", ZipArchiveRules.conflictParentName391(null))
        assertEquals("", ZipArchiveRules.conflictParentName391(""))
        assertEquals("下载", ZipArchiveRules.conflictParentName391("下载"))
        val longNoExt = "a".repeat(40)
        val cutNoExt = ZipArchiveRules.conflictParentName391(longNoExt)
        assertEquals(28, cutNoExt.length)
        assertTrue(cutNoExt.startsWith("\u2026"))
        val longExt = "b".repeat(30) + ".txt"
        assertEquals(34, longExt.length)
        val cutExt = ZipArchiveRules.conflictParentName391(longExt)
        assertEquals(28, cutExt.length)
        assertTrue(cutExt.endsWith(".txt"))
        assertEquals("\u2026" + "b".repeat(23) + ".txt", cutExt)
    }

    @Test fun listNameExistingRegression() {
        val longName = "a".repeat(60) + ".txt"
        assertEquals(64, longName.length)
        val shown = ArchiveLimits.displayListEntryName338("DCIM/" + longName)
        assertEquals("\u2026".plus("a".repeat(43)).plus(".txt"), shown)
        assertEquals(48, shown.length)
        assertEquals("photo.jpg", ArchiveLimits.displayListEntryName338("photo.jpg"))
        assertEquals(50000, ArchiveLimits.MAX_ENTRY_COUNT)
    }
}
