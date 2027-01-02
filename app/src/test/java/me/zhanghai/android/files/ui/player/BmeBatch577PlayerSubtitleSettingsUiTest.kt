
package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import me.zhanghai.android.files.ui.reader.ReaderPageLine

// 第577批：视频播放器字幕设置界面 UI 复查纯逻辑（手工核算）。
// 1) SubtitleDelay.delayStepRowEnabled577：延迟下拉端点行禁用（已达低/高端时减/增档行不可点）。
// 2) SubtitleDelay.delayButtonContentDescription577：延迟钮读屏说明可调性（未加载外挂不可调可达）。
// 既有口径回归：63 步进/吸附/标签本体、280 可调门与来源模式、465 开关态、519 步进端点精神、366 菜单行门。
class BmeBatch577PlayerSubtitleSettingsUiTest {

    @Test fun delayStepRowEnabled577() {
        // 低端：减档禁用、增档可用（与端点禁用同口径，重置行不在此判）
        assertFalse(SubtitleDelay.delayStepRowEnabled577(-5000, -1))
        assertTrue(SubtitleDelay.delayStepRowEnabled577(-5000, 1))
        // 高端：增档禁用、减档可用
        assertFalse(SubtitleDelay.delayStepRowEnabled577(5000, 1))
        assertTrue(SubtitleDelay.delayStepRowEnabled577(5000, -1))
        // 中间值：两向均可用，step 结果分别为 -0.5s/+0.5s 档
        assertTrue(SubtitleDelay.delayStepRowEnabled577(0, -1))
        assertTrue(SubtitleDelay.delayStepRowEnabled577(0, 1))
        assertEquals("字幕延迟 -0.5s", SubtitleDelay.label(SubtitleDelay.step(0, -1)))
        assertEquals("字幕延迟 +0.5s", SubtitleDelay.label(SubtitleDelay.step(0, 1)))
        // 越界当前值先 snap 钳后判：99999 snap 到高端，增档禁用减档可用
        assertFalse(SubtitleDelay.delayStepRowEnabled577(99999, 1))
        assertTrue(SubtitleDelay.delayStepRowEnabled577(99999, -1))
    }

    @Test fun delayButtonDesc577() {
        // 已加载外挂：可调整尾缀；未加载：不可调整尾缀直报原因（钮文案本体不变）
        assertEquals("字幕延迟，字幕延迟 +1.5s，可调整", SubtitleDelay.delayButtonContentDescription577(1500, true))
        assertEquals("字幕延迟，字幕延迟 0s，未加载外挂字幕时不可调整", SubtitleDelay.delayButtonContentDescription577(0, false))
        assertEquals("字幕延迟，字幕延迟 -5.0s，未加载外挂字幕时不可调整", SubtitleDelay.delayButtonContentDescription577(-5000, false))
        assertEquals("字幕延迟，字幕延迟 -5.0s，可调整", SubtitleDelay.delayButtonContentDescription577(-5000, true))
    }

    @Test fun regression63_280_465() {
        // 63：步进/吸附/标签本体不变（577 只给端点行加禁用门、给钮加读屏说明）
        assertEquals("字幕延迟 0s", SubtitleDelay.label(0))
        assertEquals("字幕延迟 +1.5s", SubtitleDelay.label(1500))
        assertEquals("字幕延迟 -0.5s", SubtitleDelay.label(-500))
        assertEquals("重置延迟", SubtitleDelay.resetLabel())
        assertEquals(0, SubtitleDelay.snap(200))
        assertEquals(5000, SubtitleDelay.snap(99999))
        // 280：可调门与来源模式本体不变
        assertTrue(SubtitleDelay.isAdjustable(true))
        assertFalse(SubtitleDelay.isAdjustable(false))
        assertTrue(SubtitleSourceMode.isDelayAdjustableExternalLoaded(true))
        assertFalse(SubtitleSourceMode.isDelayAdjustableExternalLoaded(false))
        assertEquals(SubtitleSourceMode.MODE_EXTERNAL, SubtitleSourceMode.closeEmbeddedMode(SubtitleSourceMode.MODE_EXTERNAL))
        // 465：字幕开关态本体不变（577 不动开关钮）
        assertEquals("已选中", SubtitleToggle.subtitleToggleStateDescription465(true))
        assertEquals("未选中", SubtitleToggle.subtitleToggleStateDescription465(false))
        assertEquals("字幕开", SubtitleToggle.label(true))
        assertEquals("字幕关", SubtitleToggle.label(false))
        // 519 精神回归：步进端点判定本体不变
        assertTrue(ReaderPageLine.mangaStepIsMin519(0, 3))
        assertTrue(ReaderPageLine.mangaStepIsMax519(2, 3))
    }
}
