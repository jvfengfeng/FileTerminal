package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第413批：画中画与后台播放提示纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。 */
class BmeBatch413PipBackgroundTest {
    @Test fun shouldShowPipButton413() {
        // 三门槛齐备（支持+播放中+有视频轨）才显小窗钮
        assertTrue(PictureInPictureSupport.shouldShowPipButton413(true, true, true))
        // 暂停时小窗钮不显（点不动无反馈的死钮收口）
        assertFalse(PictureInPictureSupport.shouldShowPipButton413(true, false, true))
        // 纯音频条目无视频轨时不显（与自动进小窗门控同源）
        assertFalse(PictureInPictureSupport.shouldShowPipButton413(true, true, false))
        // 设备不支持时不显，与 bottom bar 既有 residentBottomKeys(pipSupported) 口径一致
        assertFalse(PictureInPictureSupport.shouldShowPipButton413(false, true, true))
        assertFalse(PictureInPictureSupport.shouldShowPipButton413(false, false, false))
        // 旧 canEnterPip 三参口径回归不变
        assertTrue(PictureInPictureSupport.canEnterPip(26, true, true))
        assertFalse(PictureInPictureSupport.canEnterPip(25, true, true))
        assertFalse(PictureInPictureSupport.canEnterPip(26, false, true))
    }
    @Test fun shouldAutoEnterPipOnLeave413() {
        // 播放中且有视频轨才自动进（本地与保险箱同口径，isVault 不影响进小窗判定）
        assertTrue(PictureInPictureSupport.shouldAutoEnterPipOnLeave413(true, true, false))
        assertTrue(PictureInPictureSupport.shouldAutoEnterPipOnLeave413(true, true, true))
        // 暂停不自动进
        assertFalse(PictureInPictureSupport.shouldAutoEnterPipOnLeave413(false, true, false))
        // 纯音频不自动进（黑窗小窗收口）
        assertFalse(PictureInPictureSupport.shouldAutoEnterPipOnLeave413(true, false, false))
        assertFalse(PictureInPictureSupport.shouldAutoEnterPipOnLeave413(true, false, true))
        // 旧 shouldEnterOnUserLeave 一参与新口径在有视频轨时一致
        assertEquals(true, PictureInPictureSupport.shouldEnterOnUserLeave(true))
    }
    @Test fun shouldShowCenterPlayAndBottom413() {
        // PiP 内中央播控钮全隐（与顶栏第177批门控同口径）
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton413(false, false, false, true))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton413(true, true, true, true))
        // 普通态三参门控不变
        assertTrue(PlayerControlLayout.shouldShowCenterPlayButton413(false, false, false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton413(true, false, false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton413(false, true, false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton413(false, false, true, false))
        // 底栏 PiP 内整栏隐藏，普通态常驻不变（不依赖 controlsVisible，第238批口径）
        assertFalse(PlayerControlLayout.shouldShowBottomBar413(true))
        assertTrue(PlayerControlLayout.shouldShowBottomBar413(false))
        // 旧三参重载回归（第264/329/369批断言口径）
        assertTrue(PlayerControlLayout.shouldShowCenterPlayButton(false, false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(false, false, true))
    }
    @Test fun pipCenterHintRegression177() {
        assertFalse(PictureInPictureSupport.shouldShowCenterHintInPip(true, false, false, true))
        assertTrue(PictureInPictureSupport.shouldShowCenterHintInPip(false, false, true, false))
        assertFalse(PictureInPictureSupport.shouldShowCenterHintInPip(false, false, false, false))
    }
}
