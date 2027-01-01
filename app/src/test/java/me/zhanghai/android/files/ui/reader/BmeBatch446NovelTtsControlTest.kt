package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

/** 第446批 小说朗读控制界面 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch446NovelTtsControlTest {

    @Test fun speakButtonDescriptionWithChapter() {
        // 在读带章号：停止朗读（第3章）9字；未读：听书（第3章）7字；章号小于一钳到一章
        val speakingLine = TtsPlaybackGuard.speakButtonDescription446(true, 3)
        assertEquals("停止朗读（第3章）", speakingLine)
        assertEquals(9, speakingLine.length)
        val idleLine = TtsPlaybackGuard.speakButtonDescription446(false, 3)
        assertEquals("听书（第3章）", idleLine)
        assertEquals(7, idleLine.length)
        assertEquals("听书（第1章）", TtsPlaybackGuard.speakButtonDescription446(false, 0))
        assertEquals(7, TtsPlaybackGuard.speakButtonDescription446(false, 0).length)
    }

    @Test fun speakStateDescription() {
        // 三态：朗读中3字、未朗读3字、引擎未就绪5字；朗读中优先于就绪
        assertEquals("朗读中", TtsPlaybackGuard.speakStateDescription446(true, true))
        assertEquals(3, TtsPlaybackGuard.speakStateDescription446(true, true).length)
        assertEquals("朗读中", TtsPlaybackGuard.speakStateDescription446(true, false))
        assertEquals("未朗读", TtsPlaybackGuard.speakStateDescription446(false, true))
        assertEquals(3, TtsPlaybackGuard.speakStateDescription446(false, true).length)
        assertEquals("引擎未就绪", TtsPlaybackGuard.speakStateDescription446(false, false))
        assertEquals(5, TtsPlaybackGuard.speakStateDescription446(false, false).length)
    }

    @Test fun startFailureHint() {
        // 空章8字与启动失败10字分开；此前两路均静默无反应
        val emptyHint = TtsPlaybackGuard.startFailureHint446(true)
        assertEquals("本章无可朗读内容", emptyHint)
        assertEquals(8, emptyHint.length)
        val failedHint = TtsPlaybackGuard.startFailureHint446(false)
        assertEquals("朗读启动失败，请重试", failedHint)
        assertEquals(10, failedHint.length)
    }

    @Test fun speakActionRegression370() {
        // 第370批回归：三态动作与章切停口径不变
        assertEquals(TtsPlaybackGuard.SpeakAction.START, TtsPlaybackGuard.speakAction(true, false))
        assertEquals(TtsPlaybackGuard.SpeakAction.STOP, TtsPlaybackGuard.speakAction(true, true))
        assertEquals(TtsPlaybackGuard.SpeakAction.ENGINE_UNAVAILABLE, TtsPlaybackGuard.speakAction(false, false))
        assertEquals("语速 1.00x", TtsPlaybackGuard.speechRateLabel370(1.0f))
    }
}
