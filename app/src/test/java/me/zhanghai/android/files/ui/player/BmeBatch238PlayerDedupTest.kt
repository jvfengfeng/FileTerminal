package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch238PlayerDedupTest {

    @Test fun subtitlePaddingByRowHeight() {
        // 关闭或画中画恒 0（与旧双参口径一致）
        assertEquals(0, PlayerControlLayout.subtitleBottomPaddingDp(false, false, 44))
        assertEquals(0, PlayerControlLayout.subtitleBottomPaddingDp(true, true, 44))
        assertEquals(0, PlayerControlLayout.subtitleBottomPaddingDp(false, true, 0))
        // 打开非画中画：48 + 行高档位 + 8 + 8；紧凑 36 -> 100；标准 44 -> 108；宽松 52 -> 116
        assertEquals(100, PlayerControlLayout.subtitleBottomPaddingDp(true, false, 36))
        assertEquals(108, PlayerControlLayout.subtitleBottomPaddingDp(true, false, 44))
        assertEquals(116, PlayerControlLayout.subtitleBottomPaddingDp(true, false, 52))
        // 行高为 0 -> 64（仅滑条与内边距）；负数钳 0 同 64
        assertEquals(64, PlayerControlLayout.subtitleBottomPaddingDp(true, false, 0))
        assertEquals(64, PlayerControlLayout.subtitleBottomPaddingDp(true, false, -10))
        // 既有双参口径复核
        assertEquals(96, PlayerControlLayout.subtitleBottomPaddingDp(true, false))
    }

    @Test fun centerPlayButtonGate() {
        assertTrue(PlayerControlLayout.shouldShowCenterPlayButton(false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(true, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(false, true))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(true, true))
    }
}
