package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch291FileHashDuplicateBoundaryTest {

    @Test fun displayHexTruncatesLongAndKeepsShort() {
        val hex64 = "0123456789abcdef".repeat(4)
        assertEquals(64, hex64.length)
        assertEquals(33, FileHash.displayHex(hex64).length)
        assertEquals("abc", FileHash.displayHex("abc"))
        assertEquals("", FileHash.displayHex(null))
    }

    @Test fun copyHexAlwaysFull() {
        val hex64 = "b".repeat(64)
        assertEquals(hex64, FileHash.copyHex(hex64))
        assertEquals("", FileHash.copyHex(null))
    }

    @Test fun duplicateGroupsRequireDominantSameSize() {
        val e1 = DuplicateFiles.Entry("/a/f.txt", "f.txt", 100L, 10L, "h1")
        val e2 = DuplicateFiles.Entry("/b/f.txt", "f.txt", 100L, 20L, "h1")
        val e3 = DuplicateFiles.Entry("/c/f.txt", "f.txt", 999L, 5L, "h1")
        val groups1 = DuplicateFiles.groups(listOf(e1, e2, e3))
        assertEquals(1, groups1.size)
        assertEquals(2, groups1[0].count)
        assertEquals(100L, groups1[0].reclaimableBytes)
        assertEquals(0, DuplicateFiles.groups(listOf(e1, e3)).size)
        assertEquals(FileHash.Compare.MATCH, FileHash.compare("AB12", " ab12 "))
        assertEquals(50, FileHash.progressPercent(50L, 100L))
    }
}
