package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.LoadFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch382BackupProgressTest {

    @Test fun cumulativeExportProgressIsMonotonic() {
        val sizes = listOf(100L, 200L, 300L, 400L)
        val grandTotal = 1000L
        val cumulative = ArrayList<Long>()
        var base = 0L
        for (s in sizes) {
            cumulative.add(base + s / 2L)
            cumulative.add(base + s)
            base += s
        }
        assertEquals(listOf(50L, 100L, 200L, 300L, 450L, 600L, 800L, 1000L), cumulative)
        val fractions = cumulative.map { LoadFeedback.fraction(it, grandTotal) }
        assertEquals(0.05f, fractions[0]!!, 0.0001f)
        assertEquals(0.2f, fractions[2]!!, 0.0001f)
        assertEquals(0.45f, fractions[4]!!, 0.0001f)
        assertEquals(1f, fractions[7]!!, 0.0001f)
        assertTrue(fractions.zipWithNext().all { (a, b) -> a!! <= b!! })
        assertNull(LoadFeedback.fraction(0L, 0L))
        assertNull(LoadFeedback.fraction(0L, 1000L))
        assertNull(LoadFeedback.fraction(500L, 0L))
    }

    @Test fun busyTextAndImportCopyUnchanged() {
        assertEquals(9, LoadFeedback.backupProgressText341(null).length)
        assertEquals(18, LoadFeedback.backupProgressText341("b/ab.bin").length)
        val shown = LoadFeedback.backupProgressText341("b/" + "a".repeat(40) + ".bin")
        assertEquals(38, shown.length)
        assertTrue(!shown.contains(".bin"))
        val body = VaultBackupRules.importConfirmBodyText()
        assertEquals(57, body.length)
        assertTrue(!body.contains("backup-"))
        assertEquals(23, VaultBackupRules.importSuccessTipText(null).length)
        assertEquals(75, VaultBackupRules.importSuccessTipText("vault.rollback.123").length)
        assertEquals(120, VaultBackupRules.displayFailure341("X".repeat(130)).length)
        assertEquals(120, VaultBackupRules.displayFailure341("X".repeat(120)).length)
    }
}
