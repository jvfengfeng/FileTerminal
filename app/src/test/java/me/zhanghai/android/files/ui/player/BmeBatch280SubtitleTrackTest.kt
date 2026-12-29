package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 第280批：手工复算多语言同名优先级、关闭内嵌模式口径、延迟可调门禁，与新增纯逻辑逐字对账
class BmeBatch280SubtitleTrackTest {

    @Test fun orderedCandidatesPreferenceFirst() {
        val siblings = listOf("movie.mp4", "movie.srt", "movie.zh.vtt", "MOVIE.EN.SRT", "movie.ja.srt")
        assertEquals(
            listOf("movie.zh.vtt", "movie.srt", "MOVIE.EN.SRT", "movie.ja.srt"),
            VideoSubtitles.orderedCandidates("movie.mp4", siblings, false, "zh")
        )
        assertEquals("movie.zh.vtt", VideoSubtitles.defaultCandidate("movie.mp4", siblings, false, "zh"))
        assertEquals(
            listOf("movie.srt", "MOVIE.EN.SRT", "movie.ja.srt", "movie.zh.vtt"),
            VideoSubtitles.orderedCandidates("movie.mp4", siblings, false, "")
        )
        assertTrue(VideoSubtitles.orderedCandidates("movie.mp4", siblings, true, "zh").isEmpty())
        assertNull(VideoSubtitles.defaultCandidate("movie.mp4", siblings, true, "zh"))
    }

    @Test fun orderedCandidatesRegionVariantMatchesBase() {
        val siblings = listOf("movie.en.srt", "movie.zh-cn.srt")
        assertEquals("movie.zh-cn.srt", VideoSubtitles.orderedCandidates("movie.mp4", siblings, false, "zh").first())
        assertEquals("movie.zh-cn.srt", VideoSubtitles.orderedCandidates("movie.mp4", siblings, false, "zh-CN").first())
        assertEquals(0, VideoSubtitles.rankOf("movie.mp4", "movie.zh-cn.srt", "zh"))
        assertEquals(1, VideoSubtitles.rankOf("movie.mp4", "movie.srt", "zh"))
        assertEquals(2, VideoSubtitles.rankOf("movie.mp4", "movie.en.srt", "zh"))
    }

    @Test fun closeEmbeddedKeepsExternalMode() {
        assertEquals(SubtitleSourceMode.MODE_EXTERNAL, SubtitleSourceMode.closeEmbeddedMode(SubtitleSourceMode.MODE_EXTERNAL))
        assertEquals(SubtitleSourceMode.MODE_NONE, SubtitleSourceMode.closeEmbeddedMode(SubtitleSourceMode.MODE_EMBEDDED))
        assertEquals(SubtitleSourceMode.MODE_NONE, SubtitleSourceMode.closeEmbeddedMode(SubtitleSourceMode.MODE_NONE))
        assertTrue(SubtitleSourceMode.isExternalActive(SubtitleSourceMode.closeEmbeddedMode(SubtitleSourceMode.MODE_EXTERNAL)))
        assertFalse(SubtitleSourceMode.isExternalActive(SubtitleSourceMode.closeEmbeddedMode(SubtitleSourceMode.MODE_EMBEDDED)))
    }

    @Test fun delayAdjustableOnlyWhenExternalLoaded() {
        assertTrue(SubtitleSourceMode.isDelayAdjustableExternalLoaded(true))
        assertFalse(SubtitleSourceMode.isDelayAdjustableExternalLoaded(false))
        assertEquals(5000, SubtitleDelay.clamp(9000))
        assertEquals(-5000, SubtitleDelay.clamp(-9000))
        assertEquals(5000, SubtitleDelay.snap(99999))
        assertEquals(0, SubtitleDelay.snap(200))
    }
}
