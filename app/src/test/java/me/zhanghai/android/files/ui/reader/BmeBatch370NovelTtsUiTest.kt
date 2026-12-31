package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch370NovelTtsUiTest {

    @Test fun bottomCountGate() {
        assertFalse(NovelTopInfo.shouldShowBottomChapterCount370(true))
        assertTrue(NovelTopInfo.shouldShowBottomChapterCount370(false))
    }

    @Test fun rateLabelsDistinct() {
        assertEquals("语速 1.00x", TtsPlaybackGuard.speechRateLabel370(1.0f))
        assertEquals("语速 0.75x", TtsPlaybackGuard.speechRateLabel370(0.75f))
        assertEquals("语速 2.00x", TtsPlaybackGuard.speechRateLabel370(2.0f))
        assertEquals("音调 1.00x", TtsPlaybackGuard.pitchLabel370(1.0f))
        assertEquals("音调 0.50x", TtsPlaybackGuard.pitchLabel370(0.5f))
        assertEquals("音调 1.50x", TtsPlaybackGuard.pitchLabel370(1.5f))
    }

    @Test fun ttsGuardRegression() {
        assertEquals(TtsPlaybackGuard.SpeakAction.START, TtsPlaybackGuard.speakAction(true, false))
        assertEquals(TtsPlaybackGuard.SpeakAction.STOP, TtsPlaybackGuard.speakAction(true, true))
        assertEquals(TtsPlaybackGuard.SpeakAction.ENGINE_UNAVAILABLE, TtsPlaybackGuard.speakAction(false, false))
        assertTrue(TtsPlaybackGuard.shouldStopOnChapterChange(2, 3, true))
        assertFalse(TtsPlaybackGuard.shouldStopOnChapterChange(2, 2, true))
        assertTrue(TtsPlaybackGuard.isSpeakButtonEnabled(true, false))
        assertFalse(TtsPlaybackGuard.isSpeakButtonEnabled(false, false))
    }

    @Test fun ttsSettingsClampRegression() {
        assertEquals(1.0f, TtsSettings.restoreSpeechRate(1.0f))
        assertEquals(2.0f, TtsSettings.restoreSpeechRate(9f))
        assertEquals(0.5f, TtsSettings.restorePitch(0.1f))
    }
}
