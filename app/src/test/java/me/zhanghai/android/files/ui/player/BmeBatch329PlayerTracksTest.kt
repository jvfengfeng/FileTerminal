package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第329批 视频播放器控制栏与字幕音轨菜单 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch329PlayerTracksTest {

    private fun track(selected: Boolean, language: String = "zh", label: String = "", kind: Int = MediaTracks.KIND_AUDIO) =
        MediaTracks.TrackInfo(
            kind = kind, groupIndex = 0, trackIndex = 0, language = language, label = label,
            roleFlags = 0, channelCount = 2, sampleMimeType = "", isExternal = false,
            isSelected = selected, isSupported = true)

    @Test fun menuItemTextSelectedAndUnselected() {
        // 音轨行文案：选中追加双空格勾，未选中原样（与倍速菜单同口径）
        assertEquals("音轨 zh \u00b7 \u53cc\u58f0\u9053  \u2713", MediaTracks.menuItemText(track(true), 0))
        assertEquals("音轨 zh \u00b7 \u53cc\u58f0\u9053", MediaTracks.menuItemText(track(false), 0))
        // 描述拼装回归：语言与标签不同名时并列，声道在后
        assertEquals("\u97f3\u8f68 en \u00b7 Dolby \u00b7 6 \u58f0\u9053", MediaTracks.describe(track(false, "en", "Dolby").copy(channelCount = 6), 0))
    }

    @Test fun embeddedTextMenuCheckedGating() {
        // 内嵌有效勾：选中且内嵌模式才标；外挂模式或未选中不标
        val sel = track(true, kind = MediaTracks.KIND_TEXT)
        val unsel = track(false, kind = MediaTracks.KIND_TEXT)
        assertTrue(MediaTracks.embeddedTextMenuChecked(sel, SubtitleSourceMode.MODE_EMBEDDED))
        assertFalse(MediaTracks.embeddedTextMenuChecked(sel, SubtitleSourceMode.MODE_EXTERNAL))
        assertFalse(MediaTracks.embeddedTextMenuChecked(sel, SubtitleSourceMode.MODE_NONE))
        assertFalse(MediaTracks.embeddedTextMenuChecked(unsel, SubtitleSourceMode.MODE_EMBEDDED))
    }

    @Test fun speedButtonRegression() {
        // 第242批倍速口径回归：按钮只显原倍速，加速中不双显
        assertEquals("\u500d\u901f", PlaybackSpeed.buttonText(1.0f, false))
        assertEquals("1.5x", PlaybackSpeed.buttonText(1.5f, true))
    }

    @Test fun centerPlayButtonBufferingRegression() {
        // 第264批回归：缓冲隐藏中央钮，提示与预览门控不变
        assertTrue(PlayerControlLayout.shouldShowCenterPlayButton(false, false, false))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(false, false, true))
        assertFalse(PlayerControlLayout.shouldShowCenterPlayButton(true, false, false))
    }
}
