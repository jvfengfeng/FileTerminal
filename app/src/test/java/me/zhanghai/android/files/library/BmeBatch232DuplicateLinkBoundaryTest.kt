package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch232DuplicateLinkBoundaryTest {

    @Test fun sameInodeJudgment() {
        assertTrue(DuplicateFiles.isSameInode(1L, 42L, 1L, 42L))
        assertFalse(DuplicateFiles.isSameInode(1L, 42L, 2L, 42L))
        assertFalse(DuplicateFiles.isSameInode(1L, 42L, 1L, 43L))
        assertFalse(DuplicateFiles.isSameInode(0L, 0L, 0L, 0L))
        assertFalse(DuplicateFiles.isSameInode(1L, -1L, 1L, -1L))
    }

    @Test fun dedupeHardlinksKeepsFirstLexicographic() {
        fun e(path: String): DuplicateFiles.Entry = DuplicateFiles.Entry(path, path.substringAfterLast("/"), 100L, 1L, "h1")
        val keys = mapOf("/a/link1.bin" to "8:42", "/b/link2.bin" to "8:42", "/c/other.bin" to "8:43", "/d/unknown.bin" to "")
        val out = DuplicateFiles.dedupeHardlinks(listOf(e("/b/link2.bin"), e("/a/link1.bin"), e("/c/other.bin"), e("/d/unknown.bin"))) { keys[it.path].orEmpty() }
        assertEquals(listOf("/a/link1.bin", "/c/other.bin", "/d/unknown.bin"), out.map { it.path })
        assertEquals(3, out.size)
    }

    @Test fun dedupeHardlinksUnknownKeysKept() {
        fun e(path: String): DuplicateFiles.Entry = DuplicateFiles.Entry(path, path.substringAfterLast("/"), 100L, 1L, "h1")
        val out = DuplicateFiles.dedupeHardlinks(listOf(e("/a/x.bin"), e("/b/y.bin"))) { "" }
        assertEquals(2, out.size)
    }

    @Test fun entryPathStaleGatesMissing() {
        assertTrue(DuplicateFiles.isEntryPathStale("/sdcard/a.bin", false))
        assertFalse(DuplicateFiles.isEntryPathStale("/sdcard/a.bin", true))
        assertFalse(DuplicateFiles.isEntryPathStale("", false))
    }

    @Test fun shouldSkipSymlinkDirAndFile() {
        assertTrue(DuplicateFiles.shouldSkip("linkdir", true, true))
        assertTrue(DuplicateFiles.shouldSkip("linkfile", false, true))
        assertFalse(DuplicateFiles.shouldSkip("realdir", true, false))
        assertTrue(DuplicateFiles.shouldSkip(".hidden", false, false))
    }
}
