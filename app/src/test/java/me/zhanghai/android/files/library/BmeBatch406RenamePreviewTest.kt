package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultBatchRename
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch406RenamePreviewTest {
    @Test fun localUnchangedShowsMarkerOnly() {
        // 未改行新名侧只显不变标记，不与旧名列逐字重复；已改显新名；冲突保留新名（原因由右侧承载）
        assertEquals("（不变）", BatchRename.previewNewText406("a.txt", "a.txt", BatchRename.Issue.UNCHANGED))
        assertEquals("（不变）", BatchRename.previewNewText406("a.txt", "a.txt", null))
        assertEquals("b.txt", BatchRename.previewNewText406("a.txt", "b.txt", null))
        assertEquals("b.txt", BatchRename.previewNewText406("a.txt", "b.txt", BatchRename.Issue.INVALID_CHARS))
        assertEquals("b.txt", BatchRename.previewNewText406("a.txt", "b.txt", BatchRename.Issue.EXISTS_IN_DIRECTORY))
    }
    @Test fun vaultLongPreviewKeepsExtension() {
        val longWithExt = "abcdefghijklmnopqrstuvwxyz0123456789.jpg"
        assertEquals(40, longWithExt.length)
        val shown = VaultBatchRename.truncatePreviewName406(longWithExt)
        assertEquals(28, shown.length)
        assertEquals("…nopqrstuvwxyz0123456789.jpg", shown)
        assertTrue(shown.endsWith(".jpg"))
        assertEquals("a.txt", VaultBatchRename.truncatePreviewName406("a.txt"))
        // 已改行新名行走同一截断：箭头加截断新名共 30 字（箭头 1 + 空格 1 + 28）
        val line = VaultBatchRename.previewNewLineText("a.txt", longWithExt, VaultBatchRename.Conflict.NONE)
        assertEquals(30, line.length)
        assertTrue(line.startsWith("→ "))
        assertTrue(line.endsWith(".jpg"))
        // 未改行只显不变标记回归（第253批口径不变，短名不截）
        assertEquals("（不变）", VaultBatchRename.previewNewLineText("a.txt", "a.txt", VaultBatchRename.Conflict.NONE))
        assertEquals("→ b.txt", VaultBatchRename.previewNewLineText("a.txt", "b.txt", VaultBatchRename.Conflict.NONE))
        // 本地侧预览长名回归（第253批口径，本批未改 DialogText）
        assertEquals(28, DialogText.previewNameText(longWithExt).length)
    }
    @Test fun noExtLongPreviewTruncatesTail() {
        val noExt = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEF"
        assertEquals(42, noExt.length)
        val shown = VaultBatchRename.truncatePreviewName406(noExt)
        assertEquals(28, shown.length)
        assertEquals("…pqrstuvwxyz0123456789ABCDEF", shown)
        assertEquals("", VaultBatchRename.truncatePreviewName406("   "))
    }
}
