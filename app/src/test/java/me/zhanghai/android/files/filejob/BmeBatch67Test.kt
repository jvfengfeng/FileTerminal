package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch67Test {

    private fun fe(rel: String, size: Long = 1L) = ZipArchiveRules.PlanEntry(rel, ZipArchiveRules.EntryKind.FILE, size)
    private fun de(rel: String) = ZipArchiveRules.PlanEntry(rel, ZipArchiveRules.EntryKind.DIRECTORY, 0L)
    private fun se(rel: String) = ZipArchiveRules.PlanEntry(rel, ZipArchiveRules.EntryKind.SYMLINK_SKIP, 0L)

    @Test fun safePathsAndTraversal() {
        assertTrue(ZipArchiveRules.isSafeRelativePath("a/b.txt"))
        assertFalse(ZipArchiveRules.isSafeRelativePath("../evil.txt"))
        assertFalse(ZipArchiveRules.isSafeRelativePath("a/../../evil.txt"))
        assertFalse(ZipArchiveRules.isSafeRelativePath("/abs.txt"))
        assertFalse(ZipArchiveRules.isSafeRelativePath("C:/win.txt"))
        assertFalse(ZipArchiveRules.isSafeRelativePath(""))
        assertEquals("a/b.txt", ZipArchiveRules.safeExtractPath("a//./b.txt"))
        assertEquals("dir/", ZipArchiveRules.safeExtractPath("dir/"))
        assertNull(ZipArchiveRules.safeExtractPath("../evil"))
        assertNull(ZipArchiveRules.safeExtractPath("a/../evil"))
        assertNull(ZipArchiveRules.safeExtractPath("/abs"))
        assertNull(ZipArchiveRules.safeExtractPath("C:/x"))
        assertEquals("a/b", ZipArchiveRules.safeExtractPath("a\\b"))
    }

    @Test fun planEmptyDirSymlinkAndDupes() {
        val plan = ZipArchiveRules.buildPlan(listOf(
            de("empty"),
            fe("a.txt"), fe("a.txt"), fe("A.TXT"),
            se("link"), se("dir/link2"),
            fe("sub/b.txt"), de("sub"),
            fe("../evil.txt")
        ))
        assertEquals(3, plan.skippedSymlinks)
        assertEquals("empty/", plan.entries[0].relativePath)
        assertEquals(ZipArchiveRules.EntryKind.DIRECTORY, plan.entries[0].kind)
        val names = plan.entries.map { it.relativePath }
        assertEquals(listOf("empty/", "a.txt", "a (1).txt", "A (2).TXT", "sub/b.txt", "sub/"), names)
        assertEquals(4L, plan.totalBytes)
    }

    @Test fun uniqueNames() {
        assertEquals("a (1).zip", ZipArchiveRules.uniqueArchiveFileName("a.zip") { it == "a.zip" })
        assertEquals("a (2).zip", ZipArchiveRules.uniqueArchiveFileName("a.zip") { it == "a.zip" || it == "a (1).zip" })
        assertEquals("noext (1)", ZipArchiveRules.uniqueArchiveFileName("noext") { it == "noext" })
        assertEquals("dir/a (1).txt", ZipArchiveRules.uniqueEntryName("dir/a.txt", setOf("dir/a.txt")))
        assertEquals("d (1)/", ZipArchiveRules.uniqueEntryName("d/", setOf("d/")))
    }

    @Test fun conflictDecisions() {
        val exists: (String) -> Boolean = { it == "a.txt" }
        assertEquals(ZipArchiveRules.ConflictAction.NONE, ZipArchiveRules.conflictFor("b.txt", exists, ZipArchiveRules.ApplyAll.NONE))
        assertEquals(ZipArchiveRules.ConflictAction.SKIP, ZipArchiveRules.conflictFor("a.txt", exists, ZipArchiveRules.ApplyAll.SKIP_ALL))
        assertEquals(ZipArchiveRules.ConflictAction.REPLACE, ZipArchiveRules.conflictFor("a.txt", exists, ZipArchiveRules.ApplyAll.REPLACE_ALL))
        assertEquals(ZipArchiveRules.ConflictAction.RENAME, ZipArchiveRules.conflictFor("a.txt", exists, ZipArchiveRules.ApplyAll.RENAME_ALL))
        assertEquals(ZipArchiveRules.ConflictAction.RENAME, ZipArchiveRules.conflictFor("a.txt", exists, ZipArchiveRules.ApplyAll.NONE))
        assertEquals(ZipArchiveRules.ApplyAll.SKIP_ALL, ZipArchiveRules.applyAllFor(ZipArchiveRules.ConflictAction.SKIP, true))
        assertEquals(ZipArchiveRules.ApplyAll.NONE, ZipArchiveRules.applyAllFor(ZipArchiveRules.ConflictAction.SKIP, false))
        assertEquals("跳过 a.txt", ZipArchiveRules.conflictLabel(ZipArchiveRules.ConflictAction.SKIP, "a.txt"))
        assertEquals("a (1).txt", ZipArchiveRules.autoRenamedName("a.txt", setOf("a.txt")))
        assertEquals("a (2).txt", ZipArchiveRules.autoRenamedName("a.txt", setOf("a.txt", "a (1).txt")))
    }
}