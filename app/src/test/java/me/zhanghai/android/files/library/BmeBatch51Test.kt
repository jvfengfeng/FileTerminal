package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.IntegrityNodeView
import me.zhanghai.android.files.vault.VaultIntegrity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch51Test {

    @Test fun orphanDetectionRules() {
        val ok = listOf(
            IntegrityNodeView("d1", null, "文件夹", true),
            IntegrityNodeView("f1", "d1", "a.txt", false),
            IntegrityNodeView("f2", null, "根目录文件.txt", false),
        )
        assertTrue(VaultIntegrity.orphanIssues(ok).isEmpty())

        val bad = listOf(
            IntegrityNodeView("d1", null, "文件夹", true),
            IntegrityNodeView("f1", "missing", "a.txt", false),
            IntegrityNodeView("f2", "f1", "b.txt", false),
            IntegrityNodeView("d2", "d2", "自引用", true),
        )
        val issues = VaultIntegrity.orphanIssues(bad)
        assertEquals(3, issues.size)
        assertEquals(listOf("a.txt", "b.txt", "自引用"), issues.map { it.fileName })
        assertTrue(issues.all { it.kind == VaultIntegrity.Kind.ORPHAN_NODE })
        assertEquals("孤儿节点（父引用缺失）", VaultIntegrity.kindLabel(VaultIntegrity.Kind.ORPHAN_NODE))
    }

    @Test fun fileOutcomeClassificationAndSummarize() {
        assertNull(VaultIntegrity.issueOf("a.txt", VaultIntegrity.FileOutcome.Ok))
        assertEquals(VaultIntegrity.Kind.BLOB_MISSING, VaultIntegrity.issueOf("a.txt", VaultIntegrity.FileOutcome.BlobMissing)?.kind)
        assertEquals(VaultIntegrity.Kind.DECRYPT_FAILED, VaultIntegrity.issueOf("a.txt", VaultIntegrity.FileOutcome.DecryptFailed)?.kind)
        assertEquals(VaultIntegrity.Kind.SIZE_MISMATCH, VaultIntegrity.issueOf("a.txt", VaultIntegrity.FileOutcome.SizeMismatch(3L, 10L))?.kind)
        assertEquals(VaultIntegrity.FileOutcome.Ok, VaultIntegrity.sizeOutcome(10L, 10L))
        assertEquals(VaultIntegrity.FileOutcome.SizeMismatch(3L, 10L), VaultIntegrity.sizeOutcome(3L, 10L))
        assertEquals(VaultIntegrity.FileOutcome.SizeMismatch(12L, 10L), VaultIntegrity.sizeOutcome(12L, 10L))

        val orphan = listOf(VaultIntegrity.Issue("z.txt", VaultIntegrity.Kind.ORPHAN_NODE))
        val fileIssue = listOf(VaultIntegrity.Issue("a.txt", VaultIntegrity.Kind.BLOB_MISSING))
        val summary = VaultIntegrity.summarize(5, fileIssue, orphan)
        assertEquals(2, summary.issues.size)
        assertEquals(5, summary.checkedFiles)
        assertEquals("全部完好：已校验 5 个文件，未发现问题", VaultIntegrity.completeSummary(5))
        assertTrue(VaultIntegrity.summarize(0, emptyList<VaultIntegrity.Issue>(), emptyList<VaultIntegrity.Issue>()).issues.isEmpty())
        assertEquals("加密数据缺失", VaultIntegrity.kindLabel(VaultIntegrity.Kind.BLOB_MISSING))
        assertEquals("解密失败（数据损坏）", VaultIntegrity.kindLabel(VaultIntegrity.Kind.DECRYPT_FAILED))
        assertEquals("大小不一致", VaultIntegrity.kindLabel(VaultIntegrity.Kind.SIZE_MISMATCH))
    }

    @Test fun cancelledAndNotUnlockedResults() {
        val c = VaultIntegrity.Result.Cancelled(3, 10, listOf(VaultIntegrity.Issue("a.txt", VaultIntegrity.Kind.SIZE_MISMATCH)))
        assertEquals(3, c.checkedFiles)
        assertEquals(10, c.totalFiles)
        assertEquals(1, c.issues.size)
        assertTrue(VaultIntegrity.Result.NotUnlocked is VaultIntegrity.Result.NotUnlocked)
    }

    @Test fun scanProgressThrottleBoundaries() {
        assertEquals(50, ScanProgress.THROTTLE_DIRS)
        assertTrue(ScanProgress.shouldReport(0, 0, cancelled = false, finished = false))
        assertFalse(ScanProgress.shouldReport(1, 0, cancelled = false, finished = false))
        assertFalse(ScanProgress.shouldReport(49, 5, cancelled = false, finished = false))
        assertTrue(ScanProgress.shouldReport(50, 5, cancelled = false, finished = false))
        assertFalse(ScanProgress.shouldReport(51, 5, cancelled = false, finished = false))
        assertTrue(ScanProgress.shouldReport(100, 9, cancelled = false, finished = false))
        assertTrue(ScanProgress.shouldReport(7, 2, cancelled = false, finished = true))
        assertFalse(ScanProgress.shouldReport(50, 5, cancelled = true, finished = false))
        assertFalse(ScanProgress.shouldReport(50, 5, cancelled = true, finished = true))
    }

    @Test fun scanOutcomeCarriesPartialResults() {
        val partial = ScanProgress.ScanOutcome(listOf(MediaCandidate("f:/a.mp4", MediaLibrary.TYPE_VIDEO, "a", "s")), cancelled = true)
        assertTrue(partial.cancelled)
        assertEquals(1, partial.results.size)
        assertEquals("f:/a.mp4", partial.results[0].key)
        val full = ScanProgress.ScanOutcome(emptyList<MediaCandidate>(), cancelled = false)
        assertFalse(full.cancelled)
        assertTrue(full.results.isEmpty())
    }

    @Test fun cancelPredicateStopsEarliest() {
        var checks = 0
        val isCancelled = { checks++; checks >= 3 }
        var visited = 0
        val found = mutableListOf<Int>()
        while (visited < 10) {
            if (isCancelled()) break
            visited++
            found.add(visited)
        }
        assertEquals(2, visited)
        assertEquals(listOf(1, 2), found)
        assertEquals(3, checks)
    }
}
