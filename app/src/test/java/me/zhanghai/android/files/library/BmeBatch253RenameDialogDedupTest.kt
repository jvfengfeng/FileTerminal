package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultBatchRename
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch253RenameDialogDedupTest {

    @Test fun conflictFooterAlwaysEmptyAndBlockingUnchanged() {
        assertEquals("", BatchRename.conflictFooterText(true))
        assertEquals("", BatchRename.conflictFooterText(false))
        val conflict = BatchRename.buildPlan(
            listOf("a.txt"), listOf("d"), mapOf("d" to setOf("a.txt", "b.txt")),
            BatchRename.Rule(BatchRename.Mode.REPLACE, findText = "a", replacementText = "b")
        )
        assertEquals(1, conflict.size)
        assertEquals(BatchRename.Issue.EXISTS_IN_DIRECTORY, conflict[0].issue)
        assertTrue(BatchRename.hasBlockingConflict(conflict))
        val unchanged = BatchRename.buildPlan(
            listOf("a.txt"), listOf("d"), mapOf("d" to setOf("a.txt")),
            BatchRename.Rule(BatchRename.Mode.REPLACE)
        )
        assertEquals(BatchRename.Issue.UNCHANGED, unchanged[0].issue)
        assertTrue(!BatchRename.hasBlockingConflict(unchanged))
    }

    @Test fun previewNameKeepsExtensionWithinLimit() {
        assertEquals("", DialogText.previewNameText(null))
        assertEquals("", DialogText.previewNameText(" "))
        assertEquals("a.txt", DialogText.previewNameText("a.txt"))
        val exact = "1234567890123456789012345678"
        assertEquals(28, exact.length)
        assertEquals(exact, DialogText.previewNameText(exact))
        val withExt = "abcdefghijklmnopqrstuvwxyz0123456789.jpg"
        assertEquals(40, withExt.length)
        val shown = DialogText.previewNameText(withExt)
        assertEquals(28, shown.length)
        assertEquals("\u2026nopqrstuvwxyz0123456789.jpg", shown)
        assertTrue(shown.endsWith(".jpg"))
        val noExt = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEF"
        assertEquals(42, noExt.length)
        assertEquals("\u2026pqrstuvwxyz0123456789ABCDEF", DialogText.previewNameText(noExt))
    }

    @Test fun vaultPreviewNewLineUnchangedOmitsRepeatedName() {
        assertEquals(
            "\uff08\u4e0d\53d8\uff09",
            VaultBatchRename.previewNewLineText("a.txt", "a.txt", VaultBatchRename.Conflict.NONE)
        )
        assertEquals(
            "\u2192 b.txt",
            VaultBatchRename.previewNewLineText("a.txt", "b.txt", VaultBatchRename.Conflict.NONE)
        )
        assertEquals(
            "\u2192 a.txt\uff08\6279\5185\91cd\540d\ff09",
            VaultBatchRename.previewNewLineText("a.txt", "a.txt", VaultBatchRename.Conflict.BATCH_DUPLICATE)
        )
        assertEquals(
            "\u2192 b.txt\uff08\65b0\540d\79f0\65e0\6548\ff09",
            VaultBatchRename.previewNewLineText("a.txt", "b.txt", VaultBatchRename.Conflict.INVALID)
        )
    }
}
