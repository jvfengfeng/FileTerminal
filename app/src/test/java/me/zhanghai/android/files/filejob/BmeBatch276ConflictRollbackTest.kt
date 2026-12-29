package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch276ConflictRollbackTest {

    @Test fun conflictTitleNameTruncatesLongNameKeepingExtension() {
        assertEquals("a.txt", FileJobConflictRenameRules.conflictTitleName("a.txt"))
        assertEquals("1234567890123456789012345678", FileJobConflictRenameRules.conflictTitleName("1234567890123456789012345678"))
        assertEquals("\u2026cdefghijklmnopqrstuvwxyzabc", FileJobConflictRenameRules.conflictTitleName("abcdefghijklmnopqrstuvwxyzabc"))
        assertEquals("\u2026fghijklmnopqrstuvwxyzab.txt", FileJobConflictRenameRules.conflictTitleName("abcdefghijklmnopqrstuvwxyzab.txt"))
        assertEquals(28, FileJobConflictRenameRules.conflictTitleName("abcdefghijklmnopqrstuvwxyzab.txt").length)
    }

    @Test fun renamedTargetNameNumbering() {
        assertEquals("b.txt", FileJobConflictRenameRules.renamedTargetName("b.txt", "a.txt") { false })
        assertEquals("b (1).txt", FileJobConflictRenameRules.renamedTargetName("b.txt", "a.txt") { it == "b.txt" })
        assertEquals("b (2).txt", FileJobConflictRenameRules.renamedTargetName("b.txt", "a.txt") { it == "b.txt" || it == "b (1).txt" })
        assertEquals("b (2).txt", FileJobConflictRenameRules.renamedTargetName("b (1).txt", "a.txt") { it == "b (1).txt" })
        assertEquals("b (3).txt", FileJobConflictRenameRules.renamedTargetName("b (1).txt", "a.txt") { it == "b (1).txt" || it == "b (2).txt" })
        assertEquals("README (1)", FileJobConflictRenameRules.renamedTargetName("README", "a.txt") { it == "README" })
        assertEquals("b.txt", FileJobConflictRenameRules.renamedTargetName("../b.txt", "a.txt") { false })
        assertEquals("a (1).txt", FileJobConflictRenameRules.renamedTargetName(null, "a.txt") { it == "a.txt" })
    }

    @Test fun subtreeSkipCountsClamped() {
        assertEquals(0, FileJobConflictRenameRules.descendantNodeCount(1))
        assertEquals(4, FileJobConflictRenameRules.descendantNodeCount(5))
        assertEquals(0, FileJobConflictRenameRules.descendantNodeCount(0))
        assertEquals(7, FileJobConflictRenameRules.fileCountAfterSubtreeSkip(10, 3))
        assertEquals(0, FileJobConflictRenameRules.fileCountAfterSubtreeSkip(2, 5))
        assertEquals(5, FileJobConflictRenameRules.fileCountAfterSubtreeSkip(5, 0))
        assertEquals(700L, FileJobConflictRenameRules.sizeAfterSubtreeSkip(1000L, 300L))
        assertEquals(0L, FileJobConflictRenameRules.sizeAfterSubtreeSkip(100L, 300L))
        assertEquals(100L, FileJobConflictRenameRules.sizeAfterSubtreeSkip(100L, -5L))
    }
}
