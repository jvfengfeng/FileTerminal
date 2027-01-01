package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// B431 speed menu leading check, track button hint and delay label regression. Hand computed from implementation.
class BmeBatch431PlayerMenuUiTest {

    private fun track(kind: Int, selected: Boolean, language: String = "zh", label: String = "") =
        MediaTracks.TrackInfo(
            kind = kind, groupIndex = 0, trackIndex = 0, language = language, label = label,
            roleFlags = 0, channelCount = 2, sampleMimeType = "", isExternal = false,
            isSelected = selected, isSupported = true)

    @Test fun speedMenuLeadingCheck() {
        assertEquals("✓ 1.0x（正常）", PlaybackSpeed.menuText431(1.0f, true))
        assertEquals("1.0x（正常）", PlaybackSpeed.menuText431(1.0f, false))
        assertEquals("✓ 0.5x", PlaybackSpeed.menuText431(0.5f, true))
        assertEquals("1.5x", PlaybackSpeed.menuText431(1.5f, false))
        assertEquals("✓ 2.0x", PlaybackSpeed.menuText431(2.0f, true))
        assertTrue(PlaybackSpeed.menuText431(1.0f, true).startsWith("✓ "))
    }

    @Test fun trackButtonHint() {
        val tracks = listOf(
            track(MediaTracks.KIND_AUDIO, false, "en"),
            track(MediaTracks.KIND_AUDIO, true, "zh"),
            track(MediaTracks.KIND_TEXT, true, "zh")
        )
        assertEquals("字幕 zh", MediaTracks.trackButtonHint431(tracks, SubtitleSourceMode.MODE_EMBEDDED))
        assertEquals("外挂字幕", MediaTracks.trackButtonHint431(tracks, SubtitleSourceMode.MODE_EXTERNAL))
        assertEquals("音轨 zh", MediaTracks.trackButtonHint431(tracks, SubtitleSourceMode.MODE_NONE))
        assertEquals("轨道", MediaTracks.trackButtonHint431(emptyList(), SubtitleSourceMode.MODE_NONE))
        val blankLang = listOf(track(MediaTracks.KIND_AUDIO, true, "  "))
        assertEquals("音轨 轨", MediaTracks.trackButtonHint431(blankLang, SubtitleSourceMode.MODE_NONE))
    }

    @Test fun regression329366394() {
        assertEquals("音轨 zh · 双声道  ✓", MediaTracks.menuItemText(track(MediaTracks.KIND_AUDIO, true), 0))
        assertEquals("✓ 音轨 zh · 双声道", MediaTracks.menuText366(track(MediaTracks.KIND_AUDIO, true), 0, true))
        assertEquals("✓ 关闭字幕", MediaTracks.closeMenuText385(SubtitleSourceMode.MODE_NONE))
        assertEquals("字幕延迟 0s", SubtitleDelay.label(0))
        assertEquals("字幕延迟 +0.5s", SubtitleDelay.label(500))
        assertEquals("字幕延迟 -1.0s", SubtitleDelay.label(-1000))
        assertEquals("倍速", PlaybackSpeed.buttonText(1.0f, false))
        assertEquals("1.5x", PlaybackSpeed.buttonText(1.5f, true))
        assertEquals("已选中", SleepTimer.menuStateDescription394(true))
    }
}
