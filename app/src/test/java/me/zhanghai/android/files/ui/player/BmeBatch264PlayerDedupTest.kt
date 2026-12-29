package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch264PlayerDedupTest {

    @Test fun centerPlayButtonHiddenWhileBuffering() {
        // 手工核算：三参全假才显示；缓冲、提示或拖动预览任一为真即隐藏
        assertTrue(PlayerControlLayout.shouldShowCenterPlayButton(false, false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(false, false, true))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(true, false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(false, true, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(true, true, true))
    }

    @Test fun centerPlayButtonTwoArgLegacyUnchanged() {
        // 既有双参口径复核（第238批）：提示或预览任一为真隐藏，全假显示
        assertTrue(PlayerControlLayout.shouldShowCenterPlayButton(false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(true, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(false, true))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(true, true))
    }
}
