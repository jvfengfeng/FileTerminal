package me.zhanghai.android.files.library

import me.zhanghai.android.files.reader.MangaAutoCrop
import me.zhanghai.android.files.ui.player.VideoSegmentLoop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch60Test {

    private fun rows(w: Int, h: Int, fill: (Int, Int) -> Int): Pair<IntArray, IntArray> {
        val r = IntArray(h)
        val c = IntArray(w)
        for (y in 0 until h) for (x in 0 until w) {
            val v = fill(x, y)
            if (v > 0) { r[y] += v; c[x] += v }
        }
        return r to c
    }

    private fun fmt(ms: Long): String {
        val s = ms / 1000
        return String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60)
    }

    @Test fun cropBasicRect() {
        val w = 200; val h = 100
        val (r, c) = rows(w, h) { x, y -> if (x in 20..179 && y in 10..89) 1 else 0 }
        val rect = MangaAutoCrop.computeCrop(MangaAutoCrop.CropInput(w, h, r, c))
        assertEquals(MangaAutoCrop.CropRect(20, 10, 160, 80), rect)
        assertFalse(MangaAutoCrop.isFullRect(rect, w, h))
        assertTrue(MangaAutoCrop.isValid(rect, w, h))
    }

    @Test fun cropBoundaries() {
        // all white page -> full
        val (r0, c0) = rows(50, 40) { _, _ -> 0 }
        val full0 = MangaAutoCrop.computeCrop(MangaAutoCrop.CropInput(50, 40, r0, c0))
        assertEquals(MangaAutoCrop.CropRect(0, 0, 50, 40), full0)
        assertTrue(MangaAutoCrop.isFullRect(full0, 50, 40))
        // tiny image (< MIN_DIM_PX) -> full even with content
        val (rt, ct) = rows(4, 4) { _, _ -> 1 }
        val fullT = MangaAutoCrop.computeCrop(MangaAutoCrop.CropInput(4, 4, rt, ct))
        assertEquals(MangaAutoCrop.CropRect(0, 0, 4, 4), fullT)
        // mismatched sample sizes -> full
        val bad = MangaAutoCrop.computeCrop(MangaAutoCrop.CropInput(50, 40, IntArray(39), IntArray(50)))
        assertEquals(MangaAutoCrop.CropRect(0, 0, 50, 40), bad)
        // colored border: every row/col has some non-blank -> full (kept, not trimmed)
        val (rb, cb) = rows(60, 50) { _, _ -> 1 }
        val fullB = MangaAutoCrop.computeCrop(MangaAutoCrop.CropInput(60, 50, rb, cb))
        assertTrue(MangaAutoCrop.isFullRect(fullB, 60, 50))
        // threshold: sparse noise below content ratio in margin rows is trimmed away
        val (rn, cn) = rows(100, 100) { x, y ->
            val inBody = x in 30..69 && y in 30..69
            val noise = y < 10 && x % 50 == 0
            if (inBody) 10 else if (noise) 1 else 0
        }
        val rectN = MangaAutoCrop.computeCrop(MangaAutoCrop.CropInput(100, 100, rn, cn, rowContentRatio = 0.05f, colContentRatio = 0.05f))
        assertEquals(30, rectN.top)
        // min keep ratio: tiny content block below 12% width/height -> fallback full
        val (rs, cs) = rows(200, 200) { x, y -> if (x in 90..109 && y in 90..109) 20 else 0 }
        val fullS = MangaAutoCrop.computeCrop(MangaAutoCrop.CropInput(200, 200, rs, cs))
        assertTrue(MangaAutoCrop.isFullRect(fullS, 200, 200))
        // switch default off + restore/next/label
        assertFalse(MangaAutoCrop.DEFAULT_ENABLED)
        assertFalse(MangaAutoCrop.restore(false, true))
        assertTrue(MangaAutoCrop.restore(true, true))
        assertEquals(false, MangaAutoCrop.next(true))
        assertTrue(MangaAutoCrop.shouldCrop(true))
        assertEquals("Whitetrim on", MangaAutoCrop.label(true))
        assertEquals("Whitetrim off", MangaAutoCrop.label(false))
        // invalid rect + cache key + fraction
        assertFalse(MangaAutoCrop.isValid(MangaAutoCrop.CropRect(90, 0, 20, 10), 100, 100))
        assertFalse(MangaAutoCrop.isValid(MangaAutoCrop.CropRect(0, 0, 0, 10), 100, 100))
        val key = MangaAutoCrop.cacheKey(3, 200, 100, MangaAutoCrop.CropRect(20, 10, 160, 80))
        assertEquals("crop-3-200x100-20,10,160x80", key)
        val frac = MangaAutoCrop.croppedFraction(MangaAutoCrop.CropRect(0, 0, 50, 100), 100, 100)
        assertEquals(0.5f, frac, 0.001f)
        assertEquals(0f, MangaAutoCrop.croppedFraction(MangaAutoCrop.CropRect(0, 0, 0, 0), 0, 0), 0.001f)
    }

    @Test fun segmentLoopLogic() {
        // unset
        assertNull(VideoSegmentLoop.activeSegment(VideoSegmentLoop.UNSET, VideoSegmentLoop.UNSET))
        assertFalse(VideoSegmentLoop.isActive(VideoSegmentLoop.UNSET, VideoSegmentLoop.UNSET))
        assertFalse(VideoSegmentLoop.reachedEnd(999999L, null))
        assertEquals(0L, VideoSegmentLoop.durationMs(null))
        // A>=B invalid
        assertNull(VideoSegmentLoop.activeSegment(5000L, 5000L))
        assertNull(VideoSegmentLoop.activeSegment(6000L, 5000L))
        assertFalse(VideoSegmentLoop.isValidSegment(5000L, 5000L))
        assertTrue(VideoSegmentLoop.isValidSegment(5000L, 5001L))
        val seg = VideoSegmentLoop.Segment(5000L, 15000L)
        assertEquals(seg, VideoSegmentLoop.activeSegment(5000L, 15000L))
        assertEquals(10000L, VideoSegmentLoop.durationMs(seg))
        // reached B / inside
        assertTrue(VideoSegmentLoop.reachedEnd(15000L, seg))
        assertTrue(VideoSegmentLoop.reachedEnd(15001L, seg))
        assertFalse(VideoSegmentLoop.reachedEnd(14999L, seg))
        assertTrue(VideoSegmentLoop.inside(5000L, seg))
        assertTrue(VideoSegmentLoop.inside(10000L, seg))
        assertFalse(VideoSegmentLoop.inside(15000L, seg))
        assertFalse(VideoSegmentLoop.inside(4999L, seg))
        assertFalse(VideoSegmentLoop.inside(10000L, null))
        // shouldLoopBack requires playing and not seeking
        assertTrue(VideoSegmentLoop.shouldLoopBack(15000L, seg, true, false))
        assertFalse(VideoSegmentLoop.shouldLoopBack(15000L, seg, false, false))
        assertFalse(VideoSegmentLoop.shouldLoopBack(15000L, seg, true, true))
        assertFalse(VideoSegmentLoop.shouldLoopBack(10000L, seg, true, false))
        assertEquals(5000L, VideoSegmentLoop.loopBackTarget(seg))
        assertEquals(0L, VideoSegmentLoop.loopBackTarget(null))
        // setting A/B acceptance
        assertEquals(VideoSegmentLoop.UNSET, VideoSegmentLoop.bAfterSettingA(15000L, 10000L))
        assertEquals(10000L, VideoSegmentLoop.bAfterSettingA(5000L, 10000L))
        assertEquals(VideoSegmentLoop.UNSET, VideoSegmentLoop.bAfterSettingA(5000L, VideoSegmentLoop.UNSET))
        assertEquals(8000L, VideoSegmentLoop.acceptedB(5000L, 8000L))
        assertEquals(VideoSegmentLoop.UNSET, VideoSegmentLoop.acceptedB(5000L, 5000L))
        assertEquals(VideoSegmentLoop.UNSET, VideoSegmentLoop.acceptedB(VideoSegmentLoop.UNSET, 8000L))
        // labels (format injected, hand-computed fmt: 5000->0:05, 15000->0:15)
        assertEquals("AB 0:05-0:15", VideoSegmentLoop.segmentLabel(5000L, 15000L, ::fmt))
        assertEquals("A 0:05", VideoSegmentLoop.segmentLabel(5000L, VideoSegmentLoop.UNSET, ::fmt))
        assertEquals("B 0:15", VideoSegmentLoop.segmentLabel(VideoSegmentLoop.UNSET, 15000L, ::fmt))
        assertEquals("AB off", VideoSegmentLoop.segmentLabel(VideoSegmentLoop.UNSET, VideoSegmentLoop.UNSET, ::fmt))
        assertEquals("loop on", VideoSegmentLoop.statusLabel(5000L, 15000L))
        assertEquals("partial", VideoSegmentLoop.statusLabel(5000L, VideoSegmentLoop.UNSET))
        assertEquals("loop off", VideoSegmentLoop.statusLabel(VideoSegmentLoop.UNSET, VideoSegmentLoop.UNSET))
    }
}
