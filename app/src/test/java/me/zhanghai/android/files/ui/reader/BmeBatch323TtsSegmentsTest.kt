package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch323TtsSegmentsTest {

    @Test fun splitPrefersNewlineInSecondHalf() {
        val text = "a".repeat(60) + "\n" + "b".repeat(60)
        val parts = TtsSegments.split(text, 100)
        assertEquals(2, parts.size)
        assertEquals(text, parts.joinToString(""))
        assertEquals(61, parts[0].length)
    }

    @Test fun splitFallsBackToSentenceEndWithoutNewline() {
        // 句末在窗口后半段才被选为断点；前半段的句号不会造成过短段落，粗切口径不变
        val text = "x".repeat(60) + "他看见了。" + "x".repeat(80)
        val parts = TtsSegments.split(text, 100)
        assertEquals(text, parts.joinToString(""))
        assertEquals(65, parts[0].length)
        assertEquals("x".repeat(60) + "他看见了。", parts[0])
    }

    @Test fun splitDecimalPointIsNotSentenceEnd() {
        assertFalse(TtsSegments.isSentenceEnd("价格3.14元。", 3))
        assertTrue(TtsSegments.isSentenceEnd("价格3.14元。", 6))
        assertTrue(TtsSegments.isSentenceEnd("Hello world.", 11))
        assertFalse(TtsSegments.isSentenceEnd("abc", 9))
        val text = "3.14" + "y".repeat(120)
        val parts = TtsSegments.split(text, 100)
        assertEquals(text, parts.joinToString(""))
        assertTrue(parts.size >= 2)
    }

    @Test fun segmentIndicesAndResume() {
        val chunks = listOf("aaaa", "bbbbbb", "cc")
        assertEquals(-1, TtsSegments.segmentIndexAt(emptyList<String>(), 5))
        assertEquals(0, TtsSegments.segmentIndexAt(chunks, -3))
        assertEquals(0, TtsSegments.segmentIndexAt(chunks, 3))
        assertEquals(1, TtsSegments.segmentIndexAt(chunks, 4))
        assertEquals(1, TtsSegments.segmentIndexAt(chunks, 9))
        assertEquals(2, TtsSegments.segmentIndexAt(chunks, 10))
        assertEquals(2, TtsSegments.segmentIndexAt(chunks, 999))
        assertEquals(0, TtsSegments.resumeCharPos(chunks, 0))
        assertEquals(4, TtsSegments.resumeCharPos(chunks, 1))
        assertEquals(10, TtsSegments.resumeCharPos(chunks, 2))
        assertEquals(10, TtsSegments.resumeCharPos(chunks, 99))
        assertEquals(0, TtsSegments.resumeCharPos(emptyList<String>(), 3))
    }

    @Test fun utteranceAndFractionRegression() {
        assertEquals(2, TtsSegments.segmentIndexOfUtterance("novel-3-123456-2"))
        assertEquals(-1, TtsSegments.segmentIndexOfUtterance(null))
        assertEquals(-1, TtsSegments.segmentIndexOfUtterance("novel-x"))
        assertTrue(TtsSegments.isFinalUtterance("a-1", "a-1"))
        assertFalse(TtsSegments.isFinalUtterance("a-0", "a-1"))
        assertFalse(TtsSegments.isFinalUtterance(null, "a-1"))
        assertEquals(0.5f, TtsSegments.spokenFraction(1, 2), 0.0001f)
        assertEquals(0f, TtsSegments.spokenFraction(5, 0), 0.0001f)
        assertEquals(1f, TtsSegments.spokenFraction(99, 2), 0.0001f)
        assertFalse(TtsSegments.shouldAutoContinueNextChapter(true, false, true))
        assertTrue(TtsSegments.shouldAutoContinueNextChapter(true, true, true))
    }

    @Test fun speedAndGuardRegression() {
        assertEquals(1.25f, TtsSettings.restoreSpeechRate(1.3f))
        assertEquals(0.5f, TtsSettings.restoreSpeechRate(-9f))
        assertEquals(1.0f, TtsSettings.restorePitch(Float.NaN))
        assertTrue(TtsPlaybackGuard.shouldStopOnChapterChange(1, 2, true))
        assertFalse(TtsPlaybackGuard.shouldStopOnChapterChange(1, 1, true))
        assertEquals(TtsSleepTimer.MIN_30, TtsSleepTimer.valueOf(TtsSleepTimer.restoreIndex(30)))
    }
}
