
package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第565批：小说阅读器朗读TTS控制界面 UI 复查纯逻辑（手工核算）。
// 1) TtsPlaybackGuard.speechRateStepDescription565/pitchStepDescription565：步进钮讲解名（参数名+动作+当前值）。
// 2) TtsPlaybackGuard.hintContentDescription565：中央提示浮条未截断读屏（折空格、trim、空回空）。
// 既有口径回归：370 值标签、446 听书钮文案/状态/失败提示、559 步进端点、171 事件决策。
class BmeBatch565NovelTtsControlUiTest {

    @Test fun stepDescriptions565() {
        // 语速慢/快：参数名+动作+当前值（值格式同 370 两位小数加 x）
        assertEquals("调慢语速，当前 语速 1.00x", TtsPlaybackGuard.speechRateStepDescription565(true, 1.0f))
        assertEquals("调快语速，当前 语速 1.50x", TtsPlaybackGuard.speechRateStepDescription565(false, 1.5f))
        assertEquals("调慢语速，当前 语速 0.50x", TtsPlaybackGuard.speechRateStepDescription565(true, 0.5f))
        // 音调低/高：与语速讲解互不串名（同行并排不靠视觉邻接归属）
        assertEquals("调低音调，当前 音调 1.00x", TtsPlaybackGuard.pitchStepDescription565(true, 1.0f))
        assertEquals("调高音调，当前 音调 1.25x", TtsPlaybackGuard.pitchStepDescription565(false, 1.25f))
        // 值段与 370 标签同源逐字（讲解只拼前缀与值标签，不另起格式）
        assertEquals("调快语速，当前 " + TtsPlaybackGuard.speechRateLabel370(2.0f), TtsPlaybackGuard.speechRateStepDescription565(false, 2.0f))
        assertEquals("调低音调，当前 " + TtsPlaybackGuard.pitchLabel370(0.75f), TtsPlaybackGuard.pitchStepDescription565(true, 0.75f))
    }

    @Test fun hintA11y565() {
        // 空/null/纯空白回空不渲染不伪造；短句原样；首尾 trim
        assertEquals("", TtsPlaybackGuard.hintContentDescription565(null))
        assertEquals("", TtsPlaybackGuard.hintContentDescription565(""))
        assertEquals("", TtsPlaybackGuard.hintContentDescription565("   "))
        assertEquals("朗读启动失败，请重试", TtsPlaybackGuard.hintContentDescription565("朗读启动失败，请重试"))
        assertEquals("朗读启动失败，请重试", TtsPlaybackGuard.hintContentDescription565("  朗读启动失败，请重试  "))
        // 控制字符折单行空格
        assertEquals("a b c", TtsPlaybackGuard.hintContentDescription565("a\nb\tc"))
        // 长句读屏整行不截断（可见单行尾截口径不变）：引擎不可用句 171 原文逐字
        val longHint = "系统朗读引擎不可用（未安装或初始化失败），无法听书。请在系统设置中检查文字转语音引擎。"
        assertEquals(longHint, TtsPlaybackGuard.hintContentDescription565(longHint))
        assertEquals(longHint, TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.ENGINE_UNAVAILABLE, false, true))
    }

    @Test fun regression370_446_559_171() {
        // 370：值标签本体不变（565 只在钮讲解中引用其值段）
        assertEquals("语速 1.00x", TtsPlaybackGuard.speechRateLabel370(1.0f))
        assertEquals("音调 1.50x", TtsPlaybackGuard.pitchLabel370(1.5f))
        // 446：听书钮文案/状态/失败提示逐字不变
        assertEquals("听书（第3章）", TtsPlaybackGuard.speakButtonDescription446(false, 3))
        assertEquals("停止朗读（第3章）", TtsPlaybackGuard.speakButtonDescription446(true, 3))
        assertEquals("听书（第1章）", TtsPlaybackGuard.speakButtonDescription446(false, 0))
        assertEquals("朗读中", TtsPlaybackGuard.speakStateDescription446(true, false))
        assertEquals("未朗读", TtsPlaybackGuard.speakStateDescription446(false, true))
        assertEquals("引擎未就绪", TtsPlaybackGuard.speakStateDescription446(false, false))
        assertEquals("本章无可朗读内容", TtsPlaybackGuard.startFailureHint446(true))
        assertEquals("朗读启动失败，请重试", TtsPlaybackGuard.startFailureHint446(false))
        // 559：步进端点禁用口径不变（565 讲解不改门控，至端钮仍禁用）
        assertTrue(TtsSettings.speechRateAtMin559(0.5f))
        assertTrue(TtsSettings.speechRateAtMax559(2.0f))
        assertTrue(TtsSettings.pitchAtMin559(0.5f))
        assertTrue(TtsSettings.pitchAtMax559(1.5f))
        assertFalse(TtsSettings.speechRateAtMin559(1.0f))
        assertFalse(TtsSettings.pitchAtMax559(1.0f))
        // 171：事件停朗读与提示判定不变
        assertTrue(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST, true))
        assertFalse(TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.ENGINE_UNAVAILABLE, true))
        assertEquals("耳机已拔出，朗读已停止。", TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.AUDIO_DEVICE_DISCONNECTED, true, false))
        assertEquals("", TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.AUDIO_DEVICE_DISCONNECTED, false, false))
        // 定时档位本体不变（565 不触碰定时行）
        assertEquals("朗读15分钟", TtsSleepTimer.label(TtsSleepTimer.MIN_15))
        assertEquals("朗读定时关", TtsSleepTimer.label(99))
    }
}
