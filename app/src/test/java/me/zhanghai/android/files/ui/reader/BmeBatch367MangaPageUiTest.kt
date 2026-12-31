package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.reader.MangaPaging
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch367MangaPageUiTest {

    @Test fun spreadStepDual() {
        // total=20 per=2 no cover: spreads [0,1] [2,3] ... [18,19]; currentPage is spread first
        assertEquals(4, MangaPaging.stepPage367(2, 20, 2, false, 1))
        assertEquals(0, MangaPaging.stepPage367(2, 20, 2, false, -1))
        // mid-spread page steps to neighbouring spread first, not same-spread page
        assertEquals(4, MangaPaging.stepPage367(3, 20, 2, false, 1))
        assertEquals(0, MangaPaging.stepPage367(3, 20, 2, false, -1))
        // last spread clamps
        assertEquals(18, MangaPaging.stepPage367(18, 20, 2, false, 1))
        assertEquals(16, MangaPaging.stepPage367(18, 20, 2, false, -1))
        // zero delta returns current spread first
        assertEquals(2, MangaPaging.stepPage367(3, 20, 2, false, 0))
    }

    @Test fun spreadStepCoverAloneAndSingle() {
        // total=5 per=2 coverAlone: spreads [0] [1,2] [3,4]
        assertEquals(1, MangaPaging.stepPage367(0, 5, 2, true, 1))
        assertEquals(3, MangaPaging.stepPage367(1, 5, 2, true, 1))
        assertEquals(3, MangaPaging.stepPage367(3, 5, 2, true, 1))
        assertEquals(1, MangaPaging.stepPage367(3, 5, 2, true, -1))
        assertEquals(0, MangaPaging.stepPage367(1, 5, 2, true, -1))
        // single page degenerates to per-page step as before
        assertEquals(3, MangaPaging.stepPage367(2, 5, 1, false, 1))
        assertEquals(1, MangaPaging.stepPage367(2, 5, 1, false, -1))
        assertEquals(4, MangaPaging.stepPage367(4, 5, 1, false, 1))
        assertEquals(0, MangaPaging.stepPage367(0, 5, 1, false, -1))
        assertEquals(0, MangaPaging.stepPage367(0, 0, 2, false, 1))
        assertEquals(0, MangaPaging.stepPage367(0, 1, 2, false, 1))
    }

    @Test fun canStepMatchesLanding() {
        assertTrue(MangaPaging.canStep367(0, 20, 2, false, 1))
        assertFalse(MangaPaging.canStep367(0, 20, 2, false, -1))
        assertFalse(MangaPaging.canStep367(18, 20, 2, false, 1))
        assertTrue(MangaPaging.canStep367(18, 20, 2, false, -1))
        assertFalse(MangaPaging.canStep367(0, 0, 2, false, 1))
        assertTrue(MangaPaging.canStep367(2, 5, 1, false, -1))
        assertFalse(MangaPaging.canStep367(4, 5, 1, false, 1))
        assertFalse(MangaPaging.canStep367(0, 1, 2, false, 1))
    }

    @Test fun spreadPageLabelDual() {
        assertEquals("3-4 / 20 · 约 10 分钟", ReaderPageLine.spreadPageLabel367(2, 20, 2, false, "还剩 16 页", "约 10 分钟"))
        assertEquals("3-4 / 20 · 还剩 16 页", ReaderPageLine.spreadPageLabel367(2, 20, 2, false, "还剩 16 页", ""))
        assertEquals("1-2 / 20", ReaderPageLine.spreadPageLabel367(0, 20, 2, false, "", ""))
        // last spread tail dropped, only range shown
        assertEquals("19-20 / 20", ReaderPageLine.spreadPageLabel367(18, 20, 2, false, "还剩 1 页", "约 1 分钟"))
        // cover alone: first spread single page falls back to merged singular
        assertEquals("1 / 5", ReaderPageLine.spreadPageLabel367(0, 5, 2, true, "", ""))
        assertEquals("2-3 / 5", ReaderPageLine.spreadPageLabel367(1, 5, 2, true, "", ""))
        // single page mode unchanged
        assertEquals("5 / 20", ReaderPageLine.spreadPageLabel367(4, 20, 1, false, "", ""))
        assertEquals("", ReaderPageLine.spreadPageLabel367(0, 0, 2, false, "剩余", "时间"))
        // odd tail spread single page falls back
        assertEquals("5 / 5", ReaderPageLine.spreadPageLabel367(4, 5, 2, false, "", ""))
    }
}
