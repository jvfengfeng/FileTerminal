package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch366PlayerMenuTest {

    private fun track(selected: Boolean, language: String = "zh", label: String = "", kind: Int = MediaTracks.KIND_AUDIO, external: Boolean = false) =
        MediaTracks.TrackInfo(kind = kind, groupIndex = 0, trackIndex = 0, language = language, label = label, roleFlags = 0, channelCount = 2, sampleMimeType = "", isExternal = external, isSelected = selected, isSupported = true)

    @Test fun menuMutualExclusion() {
        val none = PlayerControlLayout.MENU_NONE366
        val speed = PlayerControlLayout.MENU_SPEED366
        val track = PlayerControlLayout.MENU_TRACK366
        assertTrue(PlayerControlLayout.isMenuExpanded366(speed, speed))
        assertFalse(PlayerControlLayout.isMenuExpanded366(track, speed))
        assertFalse(PlayerControlLayout.isMenuExpanded366(none, none))
        assertFalse(PlayerControlLayout.isMenuExpanded366(speed, none))
        assertEquals(none, PlayerControlLayout.dismissMenu366(speed, speed))
        assertEquals(track, PlayerControlLayout.dismissMenu366(speed, track))
        assertEquals(none, PlayerControlLayout.dismissMenu366(none, none))
    }

    @Test fun menuTextPrefixCheckedAndSource() {
        assertEquals("\u2713 \u97f3\u8f68 zh \u00b7 \u53cc\u58f0\u9053", MediaTracks.menuText366(track(true), 0, true))
        assertEquals("\u97f3\u8f68 zh \u00b7 \u53cc\u58f0\u9053", MediaTracks.menuText366(track(false), 0, false))
        assertEquals("\u2713 \u5b57\u5e55\u8f68 zh \u00b7 \u5185\u5d4c", MediaTracks.menuText366(track(true, kind = MediaTracks.KIND_TEXT), 0, true))
        assertEquals("\u5b57\u5e55\u8f68 zh \u00b7 \u5185\u5d4c", MediaTracks.menuText366(track(false, kind = MediaTracks.KIND_TEXT), 0, false))
        assertEquals("\u5b57\u5e55\u8f68 zh \u00b7 \u5916\u6302", MediaTracks.menuText366(track(false, kind = MediaTracks.KIND_TEXT, external = true), 0, false))
    }

    @Test fun externalMenuTextAndDelayRegression() {
        assertEquals("\u2713 \u5916\u6302\u5b57\u5e55", MediaTracks.externalMenuText366(SubtitleSourceMode.MODE_EXTERNAL))
        assertEquals("\u5916\u6302\u5b57\u5e55", MediaTracks.externalMenuText366(SubtitleSourceMode.MODE_EMBEDDED))
        assertEquals("\u5916\u6302\u5b57\u5e55", MediaTracks.externalMenuText366(SubtitleSourceMode.MODE_NONE))
        assertTrue(SubtitleDelay.isAdjustable(SubtitleSourceMode.isDelayAdjustableExternalLoaded(true)))
        assertFalse(SubtitleDelay.isAdjustable(SubtitleSourceMode.isDelayAdjustableExternalLoaded(false)))
    }
}
