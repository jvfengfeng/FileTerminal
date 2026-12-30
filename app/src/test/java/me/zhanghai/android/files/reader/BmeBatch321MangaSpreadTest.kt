package me.zhanghai.android.files.reader

import me.zhanghai.android.files.ui.reader.MangaAutoPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch321MangaSpreadTest {

    @Test fun lastSpreadFinishSavesTotal() {
        // total=5 dual coverAlone: spreads [0] [1,2] [3,4]; currentPage=3 is first of last spread -> 5
        assertEquals(5L, MangaPaging.progressValueForSpreadSave(3, 5, 2, true))
        assertEquals(5L, MangaPaging.progressValueForSpreadSave(4, 5, 2, true))
        assertEquals(1L, MangaPaging.progressValueForSpreadSave(1, 5, 2, true))
        assertEquals(0L, MangaPaging.progressValueForSpreadSave(0, 5, 2, true))
        // total=4 dual no cover: spreads [0,1] [2,3]; currentPage=2 -> 4
        assertEquals(4L, MangaPaging.progressValueForSpreadSave(2, 4, 2, false))
        assertEquals(0L, MangaPaging.progressValueForSpreadSave(0, 4, 2, false))
        // single page mode unchanged: mid page saves index, last saves total
        assertEquals(2L, MangaPaging.progressValueForSpreadSave(2, 5, 1, false))
        assertEquals(5L, MangaPaging.progressValueForSpreadSave(4, 5, 1, false))
        assertEquals(0L, MangaPaging.progressValueForSpreadSave(0, 0, 2, true))
        assertTrue(MangaPaging.spreadIsLast(3, 5, 2, true))
        assertFalse(MangaPaging.spreadIsLast(1, 5, 2, true))
    }

    @Test fun cropNearFullFrameKeepsFull() {
        // content inset by 1px on 200x100: cw=198 (99%) ch=98 (98%) -> full (no sliver trim)
        val w = 200; val h = 100
        val rows = IntArray(h); val cols = IntArray(w)
        for (y in 1..98) { rows[y] = 198; for (x in 1..198) cols[x]++ }
        for (x in 1..198) { if (cols[x] == 0) cols[x] = 98 }
        val rect = MangaAutoCrop.computeCrop(MangaAutoCrop.CropInput(w, h, rows, cols))
        assertEquals(MangaAutoCrop.CropRect(0, 0, w, h), rect)
        // meaningful margin (content 20..179 x 10..89 on 200x100) still crops
        val r2 = IntArray(h); val c2 = IntArray(w)
        for (y in 10..89) { r2[y] = 160; for (x in 20..179) c2[x]++ }
        val rect2 = MangaAutoCrop.computeCrop(MangaAutoCrop.CropInput(w, h, r2, c2))
        assertEquals(MangaAutoCrop.CropRect(20, 10, 160, 80), rect2)
    }

    @Test fun autoPageSpreadStopsAtLastSpread() {
        assertTrue(MangaAutoPage.shouldAdvanceSpread(true, 1, 0, 3, false))
        assertTrue(MangaAutoPage.shouldAdvanceSpread(true, 1, 1, 3, false))
        assertFalse(MangaAutoPage.shouldAdvanceSpread(true, 1, 2, 3, false))
        assertFalse(MangaAutoPage.shouldAdvanceSpread(true, 2, 0, 3, false))
        assertFalse(MangaAutoPage.shouldAdvanceSpread(true, 1, 0, 3, true))
        assertFalse(MangaAutoPage.shouldAdvanceSpread(false, 1, 0, 3, false))
        assertFalse(MangaAutoPage.shouldAdvanceSpread(true, 1, 0, 0, false))
        assertTrue(MangaAutoPage.shouldAdvance(true, 1, 3, 5, false))
    }

    @Test fun pagingRegression() {
        assertEquals(3, MangaPaging.spreadCount(5, 2, true))
        assertEquals(listOf(0), MangaPaging.pagesOfSpread(0, 2, 5, true))
        assertEquals(listOf(3, 4), MangaPaging.pagesOfSpread(2, 2, 5, true))
        assertEquals(2L, MangaPaging.progressValueForSave(2, 5))
        assertEquals(5L, MangaPaging.progressValueForSave(4, 5))
    }
}
