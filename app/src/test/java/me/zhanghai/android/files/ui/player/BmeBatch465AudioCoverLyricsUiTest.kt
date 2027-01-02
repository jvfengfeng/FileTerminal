package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch465AudioCoverLyricsUiTest {

    @Test fun shouldShowAudioCover465() {
        assertTrue(AudioPlaybackGuard.shouldShowAudioCover465(false))
        assertFalse(AudioPlaybackGuard.shouldShowAudioCover465(true))
    }

    @Test fun audioCoverContentDescription465() {
        assertEquals("音频播放中", AudioPlaybackGuard.audioCoverContentDescription465(null))
        assertEquals("音频播放中", AudioPlaybackGuard.audioCoverContentDescription465(""))
        assertEquals("音频播放中", AudioPlaybackGuard.audioCoverContentDescription465("   "))
        assertEquals("音频播放中：my song.mp3", AudioPlaybackGuard.audioCoverContentDescription465("my song.mp3"))
        assertEquals("音频播放中：my song.mp3", AudioPlaybackGuard.audioCoverContentDescription465("  my song.mp3  "))
        assertEquals("音频播放中：歌名", AudioPlaybackGuard.audioCoverContentDescription465("歌名"))
    }

    @Test fun subtitleToggleStateDescription465() {
        assertEquals("已选中", SubtitleToggle.subtitleToggleStateDescription465(true))
        assertEquals("未选中", SubtitleToggle.subtitleToggleStateDescription465(false))
        assertEquals("字幕开", SubtitleToggle.label(true))
        assertEquals("字幕关", SubtitleToggle.label(false))
        assertTrue(SubtitleToggle.isEffective(true))
        assertFalse(SubtitleToggle.isEffective(false))
    }

    @Test fun existingSubtitleAndGuardRegression465() {
        assertTrue(SubtitleToggle.restore(false, false))
        assertTrue(SubtitleToggle.restore(true, true))
        assertFalse(SubtitleToggle.restore(true, false))
        assertTrue(SubtitleToggle.isButtonEnabled(true))
        assertFalse(SubtitleToggle.isButtonEnabled(false))
        assertTrue(AudioPlaybackGuard.isSeekEnabled(1000L))
        assertFalse(AudioPlaybackGuard.isSeekEnabled(0L))
    }
}
