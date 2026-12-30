package me.zhanghai.android.files.util

import me.zhanghai.android.files.filejob.ZipArchiveRules
import me.zhanghai.android.files.vault.VaultBatchRename
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch109NameConflictsTest {

    @Test fun reservedAndSingleName() {
        assertTrue(FileNameRules.isReservedName("."))
        assertTrue(FileNameRules.isReservedName(".."))
        assertTrue(FileNameRules.isReservedName("...")) // 第314批尾点保留
        assertFalse(FileNameRules.isValidSingleName("."))
        assertFalse(FileNameRules.isValidSingleName(".."))
        assertFalse(FileNameRules.isValidSingleName(""))
        assertFalse(FileNameRules.isValidSingleName("a/b"))
        assertFalse(FileNameRules.isValidSingleName("a\u0000b"))
        assertFalse(FileNameRules.isValidSingleName("...")) // 第314批尾点保留
        assertTrue(FileNameRules.isValidSingleName("a b.txt"))
    }

    @Test fun vaultBatchControlCharsRejected() {
        assertFalse(VaultBatchRename.isValidName("a\u0001b"))
        assertFalse(VaultBatchRename.isValidName("a\tb"))
        assertFalse(VaultBatchRename.isValidName("a\nb"))
        assertTrue(VaultBatchRename.isValidName("a b.txt"))
        assertFalse(VaultBatchRename.isValidName(".."))
        assertFalse(VaultBatchRename.isValidName("a/b"))
    }

    @Test fun firstFreeNameNumbering() {
        val taken = setOf("a.txt", "a (1).txt")
        assertEquals("a (2).txt", ZipArchiveRules.firstFreeName("a.txt") { it in taken })
        assertEquals("b.txt", ZipArchiveRules.firstFreeName("b.txt") { it in taken })
        assertEquals("c (1).txt", ZipArchiveRules.firstFreeName("c.txt") { it == "c.txt" })
        assertEquals("d (1)/", ZipArchiveRules.firstFreeName("d/") { it == "d/" })
        assertEquals("sub/a (1).txt", ZipArchiveRules.firstFreeName("sub/a.txt") { it == "sub/a.txt" })
    }
}
