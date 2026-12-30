package me.zhanghai.android.files.library

import me.zhanghai.android.files.fileproperties.FilePropertiesText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch316DetailHashDuplicateTest {

    @Test fun folderContributionIgnoresDirectories() {
        assertEquals(0L, FilePropertiesText.folderFileSizeContribution(true, 4096L))
        assertEquals(1024L, FilePropertiesText.folderFileSizeContribution(false, 1024L))
        assertEquals(0L, FilePropertiesText.folderFileSizeContribution(false, 0L))
        assertEquals(0L, FilePropertiesText.folderFileSizeContribution(false, -7L))
        assertEquals(0L, FilePropertiesText.folderFileSizeContribution(true, 0L))
    }

    @Test fun failedEntriesExcludedAndNoted() {
        assertTrue(FilePropertiesText.countsAsContents(false))
        assertFalse(FilePropertiesText.countsAsContents(true))
        assertEquals("", FilePropertiesText.failedNote(0))
        assertEquals("", FilePropertiesText.failedNote(-3))
        assertEquals("\uFF082 \u9879\u65E0\u6CD5\u8BBF\u95EE\uFF0C\u672A\u8BA1\u5165\uFF09", FilePropertiesText.failedNote(2))
    }

    @Test fun zeroReadGuardBounded() {
        assertFalse(DuplicateFiles.shouldAbortZeroReads(0))
        assertFalse(DuplicateFiles.shouldAbortZeroReads(1000))
        assertTrue(DuplicateFiles.shouldAbortZeroReads(1001))
        assertTrue(DuplicateFiles.shouldAbortZeroReads(5000))
    }

    @Test fun hashZeroReadStreamStillAbortsViaFileHash() {
        val zeroStream = object : java.io.InputStream() {
            override fun read(): Int = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int = 0
        }
        var threw = false
        try {
            FileHash.computeSha256(zeroStream)
        } catch (e: java.io.IOException) {
            threw = true
        }
        assertTrue(threw)
    }
}
