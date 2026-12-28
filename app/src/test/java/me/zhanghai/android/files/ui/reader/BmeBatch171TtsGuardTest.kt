package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第 171 批：TtsPlaybackGuard 决策口径手工复算（停/提示分离、五类事件、同章不误停、按钮口径）。
// 纯逻辑无 Android 依赖，不需要 Robolectric。
class BmeBatch171TtsGuardTest {

    @Test fun unavailableHintsOnlyWhenAttempted() {
        // 无引擎：未尝试时不打扰，点听书尝试后提示且不停（本就没在读）
        assertFalse(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.ENGINE_UNAVAILABLE, false))
        assertFalse(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.ENGINE_UNAVAILABLE, true))
        assertEquals("", TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.ENGINE_UNAVAILABLE, false, false))
        assertTrue(TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.ENGINE_UNAVAILABLE, false, true).contains("不可用"))
        val d = TtsPlaybackGuard.decide(TtsPlaybackGuard.Event.ENGINE_UNAVAILABLE, false, true)
        assertFalse(d.shouldStop)
        assertTrue(d.showHint)
        assertEquals("engine_unavailable", d.hintKey)
    }

    @Test fun focusLossStopsAndHintsOnlyWhileSpeaking() {
        // 焦点永久/暂时丢失：朗读中停并提示，未朗读时两者皆否（不重复动作不打扰）
        assertTrue(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST, true))
        assertTrue(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST_TRANSIENT, true))
        assertFalse(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST, false))
        assertFalse(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST_TRANSIENT, false))
        assertTrue(TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST, true, false).contains("停止"))
        assertTrue(TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST_TRANSIENT, true, false).contains("打断"))
        assertEquals("", TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST, false, false))
    }

    @Test fun deviceAndBackgroundStopWhileSpeaking() {
        assertTrue(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.AUDIO_DEVICE_DISCONNECTED, true))
        assertTrue(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.APP_BACKGROUND, true))
        assertFalse(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.AUDIO_DEVICE_DISCONNECTED, false))
        assertFalse(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.APP_BACKGROUND, false))
        assertTrue(TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.AUDIO_DEVICE_DISCONNECTED, true, false).contains("拔出"))
        assertTrue(TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.APP_BACKGROUND, true, false).contains("后台"))
        assertEquals("app_background", TtsPlaybackGuard.decide(TtsPlaybackGuard.Event.APP_BACKGROUND, true, false).hintKey)
    }

    @Test fun chapterChangeStopsOnlyOnRealSwitch() {
        assertTrue(TtsPlaybackGuard.shouldStopOnChapterChange(2, 3, true))
        assertTrue(TtsPlaybackGuard.shouldStopOnChapterChange(3, 2, true))
        assertFalse(TtsPlaybackGuard.shouldStopOnChapterChange(2, 2, true))
        assertFalse(TtsPlaybackGuard.shouldStopOnChapterChange(2, 3, false))
    }

    @Test fun speakButtonAndActionGates() {
        // 未就绪未朗读：按钮禁用且动作为不可用提示；就绪未朗读：可用且开始；朗读中：可用且停止
        assertFalse(TtsPlaybackGuard.isSpeakButtonEnabled(engineReady = false, speaking = false))
        assertTrue(TtsPlaybackGuard.isSpeakButtonEnabled(engineReady = true, speaking = false))
        assertTrue(TtsPlaybackGuard.isSpeakButtonEnabled(engineReady = false, speaking = true))
        assertEquals(TtsPlaybackGuard.SpeakAction.ENGINE_UNAVAILABLE, TtsPlaybackGuard.speakAction(false, false))
        assertEquals(TtsPlaybackGuard.SpeakAction.START, TtsPlaybackGuard.speakAction(true, false))
        assertEquals(TtsPlaybackGuard.SpeakAction.STOP, TtsPlaybackGuard.speakAction(true, true))
        assertEquals(TtsPlaybackGuard.SpeakAction.STOP, TtsPlaybackGuard.speakAction(false, true))
    }
}
