package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch274GestureConflictTest {

    @Test fun playerSeekingBlocksLayerGestures() {
        assertFalse(GestureSwipeGate.playerDragAllowsLayerGesture(true))
        assertTrue(GestureSwipeGate.playerDragAllowsLayerGesture(false))
        assertFalse(GestureSwipeGate.playerTapAllowsToggle(true))
        assertTrue(GestureSwipeGate.playerTapAllowsToggle(false))
        assertFalse(GestureSwipeGate.playerSeekAllowsScrub(true))
        assertTrue(GestureSwipeGate.playerSeekAllowsScrub(false))
    }

    @Test fun mangaDoubleTapPendingBlocksTurn() {
        assertTrue(GestureSwipeGate.mangaTapAllowsPageTurn(false, false))
        assertFalse(GestureSwipeGate.mangaTapAllowsPageTurn(true, false))
        assertFalse(GestureSwipeGate.mangaTapAllowsPageTurn(false, true))
        assertFalse(GestureSwipeGate.mangaTapAllowsPageTurn(true, true))
        assertTrue(GestureSwipeGate.mangaEdgeTapTogglesBars(true, false))
        assertTrue(GestureSwipeGate.mangaEdgeTapTogglesBars(false, true))
        assertFalse(GestureSwipeGate.mangaEdgeTapTogglesBars(false, false))
    }

    @Test fun pagerSwipeWithDoubleTapGate() {
        assertTrue(GestureSwipeGate.allowPagerSwipeWithDoubleTap(1.0f, false))
        assertFalse(GestureSwipeGate.allowPagerSwipeWithDoubleTap(1.0f, true))
        assertFalse(GestureSwipeGate.allowPagerSwipeWithDoubleTap(2.0f, false))
        assertFalse(GestureSwipeGate.allowPagerSwipeWithDoubleTap(2.0f, true))
    }

    @Test fun allowPagerSwipeUnchanged() {
        assertTrue(GestureSwipeGate.allowPagerSwipe(1.0f))
        assertFalse(GestureSwipeGate.allowPagerSwipe(2.0f))
        assertTrue(GestureSwipeGate.allowPagerSwipe(Float.NaN))
    }
}
