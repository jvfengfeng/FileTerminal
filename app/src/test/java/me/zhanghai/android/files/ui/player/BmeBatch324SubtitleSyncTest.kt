package me.zhanghai.android.files.ui.player

import me.zhanghai.android.files.ui.media.CoverCacheKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch324SubtitleSyncTest {

    @Test fun fractionPaddedToMillis() {
        assertEquals(500L, SubtitleSearch.fracMs("5"))
        assertEquals(500L, SubtitleSearch.fracMs("50"))
        assertEquals(500L, SubtitleSearch.fracMs("500"))
        assertEquals(50L, SubtitleSearch.fracMs("05"))
        assertEquals(120L, SubtitleTimeShift.fracMs("12"))
        assertEquals(0L, SubtitleSearch.fracMs("0"))
        assertEquals(0L, SubtitleSearch.fracMs(""))
    }

    @Test fun shortFractionTimestampsParse() {
        // SRT 一位分数：00:00:01,5 = 1500ms
        val cues = SubtitleSearch.parseCues("1\n00:00:01,5 --> 00:00:03,25\n你好\n\n2\n00:00:04,000 --> 00:00:05,000\n世界\n", false)
        assertEquals(2, cues.size)
        assertEquals(1500L, cues[0].startMs)
        assertEquals(3250L, cues[0].endMs)
        // VTT 两位分数：00:01.5 = 1500ms
        val v = SubtitleSearch.parseCues("WEBVTT\n\n00:01.5 --> 00:03.25\n你好\n", true)
        assertEquals(1, v.size)
        assertEquals(1500L, v[0].startMs)
        assertEquals(3250L, v[0].endMs)
    }

    @Test fun seekAccountsForDelay() {
        val hit = SubtitleSearch.Hit(SubtitleSearch.Cue(10000L, 13000L, "x"), 0)
        assertEquals(10000L, SubtitleSearch.seekTargetMs(hit))
        assertEquals(9500L, SubtitleSearch.seekTargetMs(hit, 500))
        assertEquals(10500L, SubtitleSearch.seekTargetMs(hit, -500))
        assertEquals(0L, SubtitleSearch.seekTargetMs(SubtitleSearch.Hit(SubtitleSearch.Cue(300L, 1000L, "x"), 0), 500))
    }

    @Test fun showingAtRespectsDelayWindow() {
        val cues = listOf(SubtitleSearch.Cue(10000L, 13000L, "x"))
        assertTrue(SubtitleSearch.isShowingAt(cues, 10000L, 0))
        assertFalse(SubtitleSearch.isShowingAt(cues, 9999L, 0))
        assertFalse(SubtitleSearch.isShowingAt(cues, 13000L, 0))
        assertTrue(SubtitleSearch.isShowingAt(cues, 9500L, 500))
        assertFalse(SubtitleSearch.isShowingAt(cues, 9499L, 500))
        assertFalse(SubtitleSearch.isShowingAt(emptyList(), 10000L, 0))
    }

    @Test fun coverAndModeRegression() {
        assertEquals(2 * 1024 * 1024L, CoverCacheKeys.MAX_EMBEDDED_PICTURE_BYTES.toLong())
        assertFalse(CoverCacheKeys.isEmbeddedPictureAcceptable(3 * 1024 * 1024))
        assertTrue(CoverCacheKeys.isEmbeddedPictureAcceptable(1024))
        assertEquals(VideoPlayMode.AUTO_NEXT, VideoAutoNext.effectiveMode(true, false))
        assertEquals(VideoPlayMode.LOOP_ONE, VideoAutoNext.effectiveMode(true, true))
        assertTrue(AudioPlaybackGuard.shouldPauseOnBecomingNoisy(true, true))
        assertFalse(AudioPlaybackGuard.shouldPauseOnBecomingNoisy(false, true))
    }
}
