package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.PdfThumbnails
import me.zhanghai.android.files.vault.UnlockAuditLog
import me.zhanghai.android.files.vault.VaultUnlockError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch64Test {

    @Test fun thumbWindowAndBatches() {
        assertEquals(0..23, PdfThumbnails.loadWindow(0, 100).toList().let { it.first()..it.last() })
        assertEquals(24..47, PdfThumbnails.loadWindow(30, 100).toList().let { it.first()..it.last() })
        assertEquals(96..99, PdfThumbnails.loadWindow(99, 100).toList().let { it.first()..it.last() })
        assertTrue(PdfThumbnails.loadWindow(0, 0).isEmpty())
        assertEquals(5, PdfThumbnails.batchCount(100))
        assertEquals(0, PdfThumbnails.batchCount(0))
        assertEquals(5, PdfThumbnails.batchCount(97))
        assertEquals(1, PdfThumbnails.batchOf(30, 100))
        assertEquals(96..99, PdfThumbnails.nextWindow(3, 100).toList().let { it.first()..it.last() })
        assertTrue(PdfThumbnails.nextWindow(4, 100).isEmpty())
        assertTrue(PdfThumbnails.isInWindow(30, PdfThumbnails.loadWindow(30, 100)))
        assertFalse(PdfThumbnails.isInWindow(0, PdfThumbnails.loadWindow(30, 100)))
        assertTrue(PdfThumbnails.loadWindow(-5, 10).first() == 0)
        assertEquals("第 1 页", PdfThumbnails.pageLabel(0))
        assertEquals("第 5 页", PdfThumbnails.pageLabel(4))
        assertEquals("第 2/5 批 · 共 100 页", PdfThumbnails.batchLabel(1, 100))
    }

    @Test fun thumbSizeClamp() {
        // 第126批补总像素上限后手工复算：720x480=345600>60000 -> 等比 sqrt(60000/345600)=0.41666 -> (300,200)；再钳最长边<=360 不变
        assertEquals(300 to 200, PdfThumbnails.thumbSize(720, 480))
        assertEquals(100 to 200, PdfThumbnails.thumbSize(100, 200))
        assertEquals(1 to 1, PdfThumbnails.thumbSize(0, 0))
        assertEquals(1 to 1, PdfThumbnails.thumbSize(-3, 10))
        // 1000x500=500000>60000 -> sqrt(0.12)=0.34641 -> (346,173)；首边不再是 360（像素上限先行）
        assertEquals(346 to 173, PdfThumbnails.thumbSize(1000, 500))
    }

    @Test fun thumbLruEviction() {
        val sim = PdfThumbnails.LruSim(3)
        assertTrue(sim.put(0).isEmpty())
        assertTrue(sim.put(1).isEmpty())
        assertTrue(sim.put(2).isEmpty())
        assertEquals(listOf(0), sim.put(3))
        assertFalse(sim.contains(0))
        assertTrue(sim.get(1))
        assertEquals(listOf(2), sim.put(4))
        assertTrue(sim.put(1).isEmpty())
        assertEquals(listOf(3, 4, 1), sim.snapshotPages())
        assertEquals(3, sim.size())
    }

    @Test fun thumbEvictionsForWindow() {
        val cached = (0..47).toList()
        val ev = PdfThumbnails.evictionsFor(48, cached, 24..47, 48)
        // 保留窗口内页应优先留存，被淘汰的是窗口外最旧页
        assertEquals(listOf(0), ev)
        val ev2 = PdfThumbnails.evictionsFor(48, cached, 0..47, 48)
        assertEquals(listOf(0), ev2)
        val small = PdfThumbnails.evictionsFor(5, listOf(1, 2, 3), 0..2, 3)
        assertFalse(small.contains(2))
    }

    private fun ok(t: Long) = UnlockAuditLog.Record(t, UnlockAuditLog.RESULT_SUCCESS, 0)
    private fun bad(t: Long, n: Int = 1) = UnlockAuditLog.Record(t, UnlockAuditLog.RESULT_WRONG_PASSCODE, n)

    @Test fun auditAppendTrimAndClear() {
        var recs = emptyList<UnlockAuditLog.Record>()
        repeat(60) { i -> recs = UnlockAuditLog.append(recs, bad(1000L + i, i)) }
        assertEquals(UnlockAuditLog.MAX_RECORDS, recs.size)
        assertEquals(1010L, recs.first().atMs)
        assertEquals(1059L, recs.last().atMs)
        assertEquals(50, UnlockAuditLog.trim(recs).size)
        assertTrue(UnlockAuditLog.cleared().isEmpty())
        // 规范化：负时间钳 0、负失败次数钳 0、空结果归 corrupted
        val s = UnlockAuditLog.sanitize(-5L, "", -2)
        assertEquals(0L, s.atMs)
        assertEquals(0, s.consecutiveFailures)
        assertEquals(UnlockAuditLog.RESULT_CORRUPTED, s.result)
    }

    @Test fun auditFailureSinceSuccess() {
        val recs = listOf(ok(100L), bad(200L, 1), bad(300L, 2), ok(400L), bad(500L, 1))
        assertTrue(UnlockAuditLog.hasFailureSinceLastSuccess(recs))
        assertEquals(1, UnlockAuditLog.failuresSinceLastSuccess(recs))
        assertEquals(1, UnlockAuditLog.consecutiveFailures(recs))
        assertEquals(400L, UnlockAuditLog.lastSuccessAtMs(recs))
        assertEquals(500L, UnlockAuditLog.lastAttemptAtMs(recs))
        assertEquals("上次成功解锁前有 1 次失败尝试", UnlockAuditLog.anomalyHint(recs))
        // 末次为成功后无失败：不异常（提示在成功后读取，记录含本次成功在末尾）
        val recs2 = listOf(bad(100L, 1), bad(200L, 2), bad(300L, 3), ok(400L))
        assertEquals(0, UnlockAuditLog.failuresSinceLastSuccess(recs2))
        assertFalse(UnlockAuditLog.hasFailureSinceLastSuccess(recs2))
        assertEquals("", UnlockAuditLog.anomalyHint(recs2))
        // 无任何记录
        assertFalse(UnlockAuditLog.hasFailureSinceLastSuccess(emptyList()))
        assertEquals(0L, UnlockAuditLog.lastSuccessAtMs(emptyList()))
    }

    @Test fun auditAnomalyThreshold() {
        val recs = listOf(ok(100L), bad(200L, 1), bad(300L, 2))
        assertFalse(UnlockAuditLog.isAnomalous(recs, 3))
        val recs3 = listOf(ok(100L), bad(200L, 1), bad(300L, 2), bad(400L, 3))
        assertTrue(UnlockAuditLog.isAnomalous(recs3, 3))
        assertTrue(UnlockAuditLog.isAnomalous(recs3))
        assertEquals("解锁成功", UnlockAuditLog.resultLabel(UnlockAuditLog.RESULT_SUCCESS))
        assertEquals("暗码错误", UnlockAuditLog.resultLabel(UnlockAuditLog.RESULT_WRONG_PASSCODE))
        assertEquals("节流拒绝", UnlockAuditLog.resultLabel(UnlockAuditLog.RESULT_TOO_MANY_ATTEMPTS))
        assertEquals("未知结果", UnlockAuditLog.resultLabel("whatever"))
    }

    @Test fun auditResultMapping() {
        assertEquals(UnlockAuditLog.RESULT_SUCCESS, UnlockAuditLog.resultForError(VaultUnlockError.NONE))
        assertEquals(UnlockAuditLog.RESULT_WRONG_PASSCODE, UnlockAuditLog.resultForError(VaultUnlockError.WRONG_PASSCODE))
        assertEquals(UnlockAuditLog.RESULT_TOO_MANY_ATTEMPTS, UnlockAuditLog.resultForError(VaultUnlockError.TOO_MANY_ATTEMPTS))
        assertEquals(UnlockAuditLog.RESULT_CORRUPTED, UnlockAuditLog.resultForError(VaultUnlockError.CORRUPTED))
        assertEquals(UnlockAuditLog.RESULT_UNSUPPORTED, UnlockAuditLog.resultForError(VaultUnlockError.UNSUPPORTED))
        assertEquals(UnlockAuditLog.RESULT_OUT_OF_MEMORY, UnlockAuditLog.resultForError(VaultUnlockError.OUT_OF_MEMORY))
        assertTrue(UnlockAuditLog.isFailure(UnlockAuditLog.RESULT_WRONG_PASSCODE))
        assertFalse(UnlockAuditLog.isFailure(UnlockAuditLog.RESULT_SUCCESS))
        assertEquals("暗码错误 · 连续失败 2 次", UnlockAuditLog.lineOf(UnlockAuditLog.Record(1L, UnlockAuditLog.RESULT_WRONG_PASSCODE, 2)))
    }
}