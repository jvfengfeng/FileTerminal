package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch369PlayerGestureTest {

    @Test fun verticalDragClearsOnlyOwnHint() {
        assertNull(PlayerControlLayout.hintAfterVerticalDrag369("亮度 62%"))
        assertNull(PlayerControlLayout.hintAfterVerticalDrag369("音量 40%"))
        assertNull(PlayerControlLayout.hintAfterVerticalDrag369(null))
        assertEquals("加速中 2.0x", PlayerControlLayout.hintAfterVerticalDrag369("加速中 2.0x"))
        assertEquals("已选内嵌字幕（外挂已停）", PlayerControlLayout.hintAfterVerticalDrag369("已选内嵌字幕（外挂已停）"))
        assertEquals("亮度", PlayerControlLayout.hintAfterVerticalDrag369("亮度"))
    }

    @Test fun seekPreviewBlocksVertical() {
        assertTrue(PlayerControlLayout.verticalGestureBlockedBySeekPreview369(true))
        assertFalse(PlayerControlLayout.verticalGestureBlockedBySeekPreview369(false))
    }

    @Test fun centerButtonHiddenWhileHintOrPreview() {
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(true, false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(false, true, false))
        assertTrue(PlayerControlLayout.shouldShowCenterPlayButton(false, false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(false, false, true))
    }

    @Test fun gestureLevelsRegression() {
        assertEquals("62%", GestureLevels.percentText(0.62f, false))
        assertEquals("1%", GestureLevels.percentText(0.01f, true))
        assertEquals(0.5f, GestureLevels.dragStartBrightness(-1f))
        assertEquals(0.9f, GestureLevels.afterDrag(0.5f, 0.4f, false))
    }
}
