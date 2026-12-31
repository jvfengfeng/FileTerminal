package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch360ZoomHintTest {

    @Test fun maxPanPxRules() {
        assertEquals(0f, MangaZoomLock.maxPanPx(1000, 1.0f), 0.0001f)
        assertEquals(500f, MangaZoomLock.maxPanPx(1000, 2.0f), 0.0001f)
        assertEquals(1500f, MangaZoomLock.maxPanPx(1000, 4.0f), 0.0001f)
        assertEquals(0f, MangaZoomLock.maxPanPx(0, 4.0f), 0.0001f)
        assertEquals(0f, MangaZoomLock.maxPanPx(-5, 4.0f), 0.0001f)
        assertEquals(0f, MangaZoomLock.maxPanPx(1000, Float.NaN), 0.0001f)
        assertEquals(0f, MangaZoomLock.maxPanPx(1000, Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(1500f, MangaZoomLock.maxPanPx(1000, 99f), 0.0001f)
    }

    @Test fun clampPanOffsetRules() {
        val a: Pair<Float, Float> = MangaZoomLock.clampPanOffset(400f, -300f, 200f, -400f, 500f, 250f)
        assertEquals(500f, a.first, 0.0001f)
        assertEquals(-250f, a.second, 0.0001f)
        val b: Pair<Float, Float> = MangaZoomLock.clampPanOffset(10f, 20f, 5f, -5f, 0f, 0f)
        assertEquals(0f, b.first, 0.0001f)
        assertEquals(0f, b.second, 0.0001f)
        val c: Pair<Float, Float> = MangaZoomLock.clampPanOffset(Float.NaN, 20f, 5f, Float.POSITIVE_INFINITY, 100f, 100f)
        assertEquals(5f, c.first, 0.0001f)
        assertEquals(20f, c.second, 0.0001f)
        val d: Pair<Float, Float> = MangaZoomLock.clampPanOffset(0f, 0f, 30f, 40f, -1f, Float.NaN)
        assertEquals(0f, d.first, 0.0001f)
        assertEquals(0f, d.second, 0.0001f)
    }

    @Test fun scaleHintTextRules() {
        assertEquals("100%", MangaZoomLock.scaleHintText(1.0f))
        assertEquals("200%", MangaZoomLock.scaleHintText(2.0f))
        assertEquals("400%", MangaZoomLock.scaleHintText(4.0f))
        assertEquals("400%", MangaZoomLock.scaleHintText(99f))
        assertEquals("100%", MangaZoomLock.scaleHintText(Float.NaN))
        assertEquals("150%", MangaZoomLock.scaleHintText(1.5f))
        assertEquals("133%", MangaZoomLock.scaleHintText(1.326f))
    }

    @Test fun maxPanAtOtherViewports() {
        val zeroAtOne: Float = MangaZoomLock.maxPanPx(800, 1.0f)
        assertTrue(zeroAtOne == 0f)
        val doubled: Float = MangaZoomLock.maxPanPx(800, 2.0f)
        assertEquals(400f, doubled, 0.0001f)
    }
}
