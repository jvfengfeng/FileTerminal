package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第130批 导入导出空间不足/中断边界纯逻辑单测（手工复算）。 */
class BmeBatch130SpaceBoundaryTest {

    private fun e(id: String, name: String, size: Long, dir: Boolean = false, exists: Boolean = true) =
        VaultExportCheck.Entry(id, name, size, dir, exists)

    @Test fun exportDirSpacePrecheck() {
        // 手工复算：可用 3000；目录子树 5000 > 3000 -> NO_SPACE 跳过；恰 5000 == 可用 -> OK 并扣至 0
        val dirE = e("d1", "folder", 5000L, dir = true)
        assertEquals(VaultExportCheck.Issue.NO_SPACE, VaultExportCheck.issueOf(dirE, emptySet(), true, 3000L))
        assertEquals(VaultExportCheck.Issue.OK, VaultExportCheck.issueOf(dirE, emptySet(), true, 5000L))
        // 整批：可用 6000；文件 2000 OK 扣后 4000；目录 5000 > 4000 NO_SPACE；小目录 4000 == 4000 OK 扣后 0
        val res = VaultExportCheck.checkAll(
            listOf(e("f", "a.bin", 2000L), dirE, e("d2", "small", 4000L, dir = true)),
            emptySet(), true, 6000L, VaultExportCheck.Strategy.AUTO_RENAME
        )
        assertEquals(listOf(VaultExportCheck.Issue.OK, VaultExportCheck.Issue.NO_SPACE, VaultExportCheck.Issue.OK), res.map { it.issue })
        assertEquals(listOf(true, false, true), res.map { it.shouldExport })
        // 空目录 size=0 不判不足（Batch77 口径不变）；未知可用(-1)不判不足
        assertEquals(VaultExportCheck.Issue.OK, VaultExportCheck.issueOf(e("z", "empty-dir", 0L, dir = true), emptySet(), true, 0L))
        assertEquals(VaultExportCheck.Issue.OK, VaultExportCheck.issueOf(dirE, emptySet(), true, -1L))
        // 列表文案：目录带子树字节
        assertTrue(VaultExportCheck.lineOf(res[0]).startsWith("folder") || VaultExportCheck.lineOf(res[1]).contains("5000 字节"))
    }

    @Test fun importEncryptedSizeEstimate() {
        // 手工复算：chunk=1MiB(1048576)，每块 +28B。0->0；1->29；恰一块 1048576->1048604；1048577 两块 ->1048577+56=1048633
        assertEquals(28L, VaultImportCheck.CHUNK_OVERHEAD_BYTES)
        assertEquals(0L, VaultImportCheck.encryptedSizeBytes(0L, 1048576))
        assertEquals(29L, VaultImportCheck.encryptedSizeBytes(1L, 1048576))
        assertEquals(1048604L, VaultImportCheck.encryptedSizeBytes(1048576L, 1048576))
        assertEquals(1048633L, VaultImportCheck.encryptedSizeBytes(1048577L, 1048576))
        // 不足判定：所需>可用且可用已知才判不足；恰等不判；未知(-1)不判
        assertTrue(VaultImportCheck.isSpaceInsufficient(1048604L, 1000L))
        assertFalse(VaultImportCheck.isSpaceInsufficient(1000L, 1000L))
        assertFalse(VaultImportCheck.isSpaceInsufficient(999999999L, -1L))
    }

    @Test fun exportFailureReason() {
        // 手工复算：ENOSPC/No space -> 磁盘空间不足；其余带摘要截 60；空回泛化
        assertEquals("磁盘空间不足", VaultExportCheck.failureReason("No space left on device"))
        assertEquals("磁盘空间不足", VaultExportCheck.failureReason("write failed: ENOSPC"))
        assertEquals("导出失败", VaultExportCheck.failureReason(null))
        assertEquals("导出失败", VaultExportCheck.failureReason(""))
        assertEquals("导出失败：节点不可读", VaultExportCheck.failureReason("节点不可读"))
    }
}
