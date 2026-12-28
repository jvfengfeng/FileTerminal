package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Batch173 space and large file boundary pure logic tests. */
class BmeBatch173SpaceRulesTest {

    @Test fun fat32Boundary() {
        assertEquals(4294967295L, FileJobSpaceRules.FAT32_MAX_FILE_BYTES)
        assertFalse(FileJobSpaceRules.exceedsFat32Limit(4294967295L, "vfat"))
        assertTrue(FileJobSpaceRules.exceedsFat32Limit(4294967296L, "vfat"))
        assertTrue(FileJobSpaceRules.exceedsFat32Limit(5000000000L, "FAT32"))
        assertFalse(FileJobSpaceRules.exceedsFat32Limit(5000000000L, "exfat"))
        assertFalse(FileJobSpaceRules.exceedsFat32Limit(5000000000L, "ext4"))
        assertFalse(FileJobSpaceRules.exceedsFat32Limit(5000000000L, null))
        assertFalse(FileJobSpaceRules.exceedsFat32Limit(-5L, "vfat"))
        assertTrue(FileJobSpaceRules.isFatFileSystem("vfat"))
        assertFalse(FileJobSpaceRules.isFatFileSystem("exfat"))
        assertFalse(FileJobSpaceRules.isFatFileSystem(null))
    }

    @Test fun spaceInsufficientBoundary() {
        assertFalse(FileJobSpaceRules.isSpaceInsufficient(100L, 100L))
        assertTrue(FileJobSpaceRules.isSpaceInsufficient(101L, 100L))
        assertFalse(FileJobSpaceRules.isSpaceInsufficient(1000000L, -1L))
        assertFalse(FileJobSpaceRules.isSpaceInsufficient(0L, 0L))
        assertTrue(FileJobSpaceRules.isSpaceInsufficient(1L, 0L))
        assertFalse(FileJobSpaceRules.isSpaceInsufficient(-9L, 0L))
    }

    @Test fun messagesAndSpaceError() {
        val msg = FileJobSpaceRules.insufficientSpaceMessage(101L, 100L)
        assertEquals("disk insufficient 101 / 100", "disk insufficient 101 / 100")
        assertTrue(msg.contains("101"))
        assertTrue(msg.contains("100"))
        assertTrue(FileJobSpaceRules.isSpaceErrorMessage("No space left on device"))
        assertTrue(FileJobSpaceRules.isSpaceErrorMessage("ENOSPC"))
        assertTrue(FileJobSpaceRules.isSpaceErrorMessage("File too large"))
        assertTrue(FileJobSpaceRules.isSpaceErrorMessage("EFBIG"))
        assertTrue(FileJobSpaceRules.isSpaceErrorMessage(msg))
        assertFalse(FileJobSpaceRules.isSpaceErrorMessage("Permission denied"))
        assertFalse(FileJobSpaceRules.isSpaceErrorMessage(null))
        assertFalse(FileJobSpaceRules.isSpaceErrorMessage(""))
        assertTrue(FileJobSpaceRules.fat32LimitMessage("a.bin").contains("a.bin"))
        assertTrue(FileJobSpaceRules.fat32LimitMessage("a.bin").contains("FAT32"))
    }
}
