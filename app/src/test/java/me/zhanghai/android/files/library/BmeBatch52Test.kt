package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultBatchOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch52Test {

    @Test fun batchSummarizeCounts() {
        val results = listOf(
            VaultBatchOps.ItemResult("a.txt", VaultBatchOps.Outcome.SUCCESS),
            VaultBatchOps.ItemResult("b.txt", VaultBatchOps.Outcome.SUCCESS),
            VaultBatchOps.ItemResult("c.txt", VaultBatchOps.Outcome.FAILED, "导出失败"),
            VaultBatchOps.ItemResult("d.txt", VaultBatchOps.Outcome.SKIPPED_NOT_FOUND, "节点已不存在"),
            VaultBatchOps.ItemResult("e.txt", VaultBatchOps.Outcome.SKIPPED_LOCKED, "保险箱已上锁"),
        )
        val s = VaultBatchOps.summarize(results, total = 5, lockedStopped = true)
        assertEquals(2, s.success)
        assertEquals(1, s.failedCount)
        assertEquals(2, s.skippedCount)
        assertTrue(s.lockedStopped)
        assertEquals(5, s.total)
        assertEquals("删除完成：成功 2 项，失败 1 项，跳过 2 项，已上锁，剩余未处理，共 5 项", VaultBatchOps.summarize(results, 5, true).headline("删除"))
        assertEquals(listOf("c.txt：失败，导出失败", "d.txt：跳过（已不存在），节点已不存在", "e.txt：跳过（已上锁），保险箱已上锁"), s.detailLines())
    }

    @Test fun batchAllSuccessAndEmpty() {
        val ok = VaultBatchOps.summarize(listOf(VaultBatchOps.ItemResult("x", VaultBatchOps.Outcome.SUCCESS)))
        assertEquals("导出完成：成功 1 项，共 1 项", ok.headline("导出"))
        assertTrue(ok.detailLines().isEmpty())
        val empty = VaultBatchOps.summarize(emptyList())
        assertEquals("删除完成：成功 0 项", empty.headline("删除"))
    }

    @Test fun confirmTexts() {
        assertEquals("确定将选中的 3 项移入回收站吗？其中包含 1 个文件夹，将连同里面的全部子项一并移入回收站。 30 天内可在回收站恢复，逾期自动彻底删除。", VaultBatchOps.deleteConfirmText(3, 1))
        assertEquals("确定将选中的 2 项移入回收站吗？ 30 天内可在回收站恢复，逾期自动彻底删除。", VaultBatchOps.deleteConfirmText(2, 0))
        assertEquals("将把选中的 4 项导出到 Download。导出文件将以明文保存到 Download，请注意妥善保管；同名文件会自动编号，不会覆盖已有文件。", VaultBatchOps.exportConfirmText(4, "Download"))
    }

    @Test fun cacheFormatBoundaries() {
        assertEquals("0 B", CacheUsage.format(0))
        assertEquals("0 B", CacheUsage.format(-5))
        assertEquals("1 B", CacheUsage.format(1))
        assertEquals("1023 B", CacheUsage.format(1023))
        assertEquals("1.0 KB", CacheUsage.format(1024))
        assertEquals("1.5 KB", CacheUsage.format(1536))
        assertEquals("1024.0 KB", CacheUsage.format(1024 * 1024 - 1))
        assertEquals("1.0 MB", CacheUsage.format(1024 * 1024))
        assertEquals("1.0 GB", CacheUsage.format(1024L * 1024 * 1024))
        assertEquals("1.0 TB", CacheUsage.format(1024L * 1024 * 1024 * 1024))
        assertEquals("2.5 GB", CacheUsage.format((5L * 1024 * 1024 * 1024) / 2))
    }

    @Test fun cacheSummarizeCategories() {
        val stats = CacheUsage.summarize(listOf(
            Triple("manga", 2048, 3),
            Triple("manga", 1024, 1),
            Triple("open_cache", 512, 2),
            Triple("weird", 100, 5),
            Triple("", 50, 1),
        ))
        assertEquals(3, stats.size)
        assertEquals(CacheUsage.Category.MANGA, stats[0].category)
        assertEquals(3072, stats[0].bytes)
        assertEquals(4, stats[0].fileCount)
        assertEquals(CacheUsage.Category.OPEN_CACHE, stats[1].category)
        assertEquals(512, stats[1].bytes)
        assertEquals(CacheUsage.Category.OTHER, stats[2].category)
        assertEquals(150, stats[2].bytes)
        assertEquals(6, stats[2].fileCount)
        assertEquals(3734, CacheUsage.totalBytes(stats))
        assertEquals(12, CacheUsage.totalFiles(stats))
        val empty = CacheUsage.summarize(emptyList())
        assertEquals(0, CacheUsage.totalBytes(empty))
        assertEquals(3, empty.size)
    }

    @Test fun cacheScanDirCounts() {
        val dir = java.io.File.createTempFile("cachetest", "") .let { f -> f.delete(); f.mkdirs(); f }
        try {
            java.io.File(dir, "a.bin").writeBytes(ByteArray(100))
            val sub = java.io.File(dir, "sub"); sub.mkdirs()
            java.io.File(sub, "b.bin").writeBytes(ByteArray(23))
            val (bytes, count) = CacheUsage.scanDir(dir)
            assertEquals(123, bytes.toInt())
            assertEquals(2, count)
            assertEquals(0L to 0, CacheUsage.scanDir(java.io.File(dir, "nope")))
        } finally { dir.deleteRecursively() }
    }
}
