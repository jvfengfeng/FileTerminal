package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.VideoAspect
import me.zhanghai.android.files.ui.reader.PdfPageMargin
import me.zhanghai.android.files.ui.reader.TocFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch34Test {

    @Test fun pdfPageMarginRules() {
        assertEquals("page_margin", PdfPageMargin.PREF_KEY_CHIP)
        assertEquals(listOf(0, 8, 16, 24), PdfPageMargin.LEVELS_DP)
        assertEquals(0, PdfPageMargin.DEFAULT_INDEX)
        assertEquals(0, PdfPageMargin.dpOf(0))
        assertEquals(8, PdfPageMargin.dpOf(1))
        assertEquals(16, PdfPageMargin.dpOf(2))
        assertEquals(24, PdfPageMargin.dpOf(3))
        assertEquals(0, PdfPageMargin.dpOf(99))
        assertEquals(0, PdfPageMargin.dpOf(-1))
        assertEquals(0, PdfPageMargin.restoreIndex(99))
        assertEquals(0, PdfPageMargin.step(0, -1))
        assertEquals(3, PdfPageMargin.step(3, 1))
        assertEquals(2, PdfPageMargin.step(3, -1))
        assertEquals("0dp", PdfPageMargin.label(0))
        assertEquals("8dp", PdfPageMargin.label(1))
        assertEquals("24dp", PdfPageMargin.label(3))
        assertEquals(0, PdfPageMargin.nearestIndex(4))
        assertEquals(1, PdfPageMargin.nearestIndex(5))
        assertEquals(1, PdfPageMargin.nearestIndex(12))
        assertEquals(2, PdfPageMargin.nearestIndex(13))
        assertEquals(2, PdfPageMargin.nearestIndex(20))
        assertEquals(3, PdfPageMargin.nearestIndex(21))
        assertEquals(3, PdfPageMargin.nearestIndex(100))
        assertEquals(0, PdfPageMargin.nearestIndex(-10))
        assertEquals(24, PdfPageMargin.clampDp(100))
        assertEquals(0, PdfPageMargin.clampDp(-10))
    }

    @Test fun tocFontSizeRules() {
        assertEquals(listOf("小", "中", "大", "特大"), TocFontSize.LABELS)
        assertEquals(listOf(14, 16, 18, 20), TocFontSize.SP_VALUES)
        assertEquals(1, TocFontSize.DEFAULT_INDEX)
        assertEquals(14, TocFontSize.spOf(0))
        assertEquals(16, TocFontSize.spOf(1))
        assertEquals(18, TocFontSize.spOf(2))
        assertEquals(20, TocFontSize.spOf(3))
        assertEquals(16, TocFontSize.spOf(99))
        assertEquals(1, TocFontSize.restoreIndex(99))
        assertEquals(1, TocFontSize.restoreIndex(-1))
        assertEquals(0, TocFontSize.step(0, -1))
        assertEquals(3, TocFontSize.step(3, 1))
        assertEquals(2, TocFontSize.step(1, 1))
        assertEquals("小", TocFontSize.label(0))
        assertEquals("中", TocFontSize.label(1))
        assertEquals("大", TocFontSize.label(2))
        assertEquals("特大", TocFontSize.label(3))
        assertEquals(12, TocFontSize.secondarySp(0))
        assertEquals(14, TocFontSize.secondarySp(1))
        assertEquals(16, TocFontSize.secondarySp(2))
        assertEquals(18, TocFontSize.secondarySp(3))
    }

    @Test fun videoAspectRules() {
        assertEquals("__aspect_index__", VideoAspect.PREF_KEY)
        assertEquals(listOf("适配", "填充", "16:9", "4:3"), VideoAspect.LABELS)
        assertEquals(0, VideoAspect.DEFAULT_INDEX)
        assertEquals("适配", VideoAspect.label(0))
        assertEquals("填充", VideoAspect.label(1))
        assertEquals("16:9", VideoAspect.label(2))
        assertEquals("4:3", VideoAspect.label(3))
        assertEquals("适配", VideoAspect.label(99))
        assertEquals(1, VideoAspect.next(0))
        assertEquals(2, VideoAspect.next(1))
        assertEquals(3, VideoAspect.next(2))
        assertEquals(0, VideoAspect.next(3))
        assertEquals(0, VideoAspect.restoreIndex(99))
        assertEquals(0, StatisticFallback(videoAspectIndex = 99))
        assertNull(VideoAspect.aspectRatio(0))
        assertNull(VideoAspect.aspectRatio(1))
        assertEquals(16f / 9f, VideoAspect.aspectRatio(2)!!, 0.0001f)
        assertEquals(4f / 3f, VideoAspect.aspectRatio(3)!!, 0.0001f)
        assertEquals(VideoAspect.media3Mode(0), VideoAspect.media3Mode(2))
        assertTrue(VideoAspect.media3Mode(1) != VideoAspect.media3Mode(0))
        assertTrue(VideoAspect.media3Mode(3) == VideoAspect.media3Mode(0))
    }
    private fun StatisticFallback(videoAspectIndex: Int): Int = VideoAspect.restoreIndex(videoAspectIndex)
}
