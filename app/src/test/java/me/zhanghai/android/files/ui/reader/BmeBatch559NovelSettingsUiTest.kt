
package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第559批：小说阅读器排版设置界面 UI 复查纯逻辑（手工核算）。
// 1) TtsSettings 语速/音调端点判定559：至端禁用对应步进钮（与460批指数步进口径一致）。
// 2) AutoScrollSettings 速度端点判定559：至端禁用慢/快钮且不再回绕跳档。
// 既有口径回归：460 指数端点与开关状态、395 选项勾选、416 自动滚动三态、453 选中色。
class BmeBatch559NovelSettingsUiTest {

    @Test fun ttsEndpoint559() {
        // 语速档位 0.5..2.0 步0.25：端点真、次档假；超限经 restore 钳端后判端
        assertTrue(TtsSettings.speechRateAtMin559(0.5f))
        assertTrue(TtsSettings.speechRateAtMax559(2.0f))
        assertFalse(TtsSettings.speechRateAtMin559(0.75f))
        assertFalse(TtsSettings.speechRateAtMax559(1.75f))
        assertFalse(TtsSettings.speechRateAtMin559(1.0f))
        assertFalse(TtsSettings.speechRateAtMax559(1.0f))
        assertTrue(TtsSettings.speechRateAtMin559(0.1f))
        assertTrue(TtsSettings.speechRateAtMax559(9f))
        // 音调档位 0.5..1.5
        assertTrue(TtsSettings.pitchAtMin559(0.5f))
        assertTrue(TtsSettings.pitchAtMax559(1.5f))
        assertFalse(TtsSettings.pitchAtMin559(0.75f))
        assertFalse(TtsSettings.pitchAtMax559(1.25f))
        assertFalse(TtsSettings.pitchAtMin559(1.0f))
        assertFalse(TtsSettings.pitchAtMax559(1.0f))
        assertTrue(TtsSettings.pitchAtMax559(3f))
        // 非有限经 clamp 回落默认1.0，两端皆假
        assertFalse(TtsSettings.speechRateAtMin559(Float.NaN))
        assertFalse(TtsSettings.speechRateAtMax559(Float.NaN))
        assertFalse(TtsSettings.pitchAtMin559(Float.POSITIVE_INFINITY))
    }

    @Test fun autoScrollEndpoint559() {
        // 速度档位 [20,40,60,90,120,180,240,300]：首尾真、中间假；超限 restore 最近档后判端
        assertTrue(AutoScrollSettings.speedAtMin559(20))
        assertTrue(AutoScrollSettings.speedAtMax559(300))
        assertFalse(AutoScrollSettings.speedAtMin559(40))
        assertFalse(AutoScrollSettings.speedAtMax559(240))
        assertFalse(AutoScrollSettings.speedAtMin559(60))
        assertFalse(AutoScrollSettings.speedAtMax559(60))
        assertTrue(AutoScrollSettings.speedAtMin559(5))
        assertTrue(AutoScrollSettings.speedAtMax559(999))
        assertFalse(AutoScrollSettings.speedAtMin559(25))
        assertFalse(AutoScrollSettings.speedAtMax559(290))
        // restore 最近档口径不变（559 只判端点不改档位选择）
        assertEquals(40, AutoScrollSettings.restoreSpeed(35))
        assertEquals(20, AutoScrollSettings.restoreSpeed(10))
        assertEquals(300, AutoScrollSettings.restoreSpeed(400))
    }

    @Test fun regression460_395_416_453() {
        // 460：指数步进端点（总数非正恒假、钳后判端）与开关状态描述不变
        assertTrue(NovelTopInfo.stepIndexIsMin460(0, 5))
        assertTrue(NovelTopInfo.stepIndexIsMax460(4, 5))
        assertFalse(NovelTopInfo.stepIndexIsMin460(2, 5))
        assertFalse(NovelTopInfo.stepIndexIsMax460(2, 5))
        assertFalse(NovelTopInfo.stepIndexIsMin460(0, 0))
        assertEquals("已选中", NovelTopInfo.toggleStateDescription460(true))
        assertEquals("未选中", NovelTopInfo.toggleStateDescription460(false))
        // 395：选项行首勾与状态描述不变
        assertEquals("✓ 慢速", NovelTopInfo.optionText395("慢速", true))
        assertEquals("慢速", NovelTopInfo.optionText395("慢速", false))
        assertEquals("已选中", NovelTopInfo.optionStateDescription395(true))
        assertEquals("未选中", NovelTopInfo.optionStateDescription395(false))
        // 416：自动滚动三态文案不变（559 只补速度钮端点禁用）
        assertEquals("开启自动滚动", AutoScrollSettings.iconDescription416(false, false))
        assertEquals("恢复自动滚动", AutoScrollSettings.iconDescription416(true, true))
        assertEquals("暂停自动滚动", AutoScrollSettings.iconDescription416(true, false))
        assertEquals("已开启", AutoScrollSettings.toggleLabel416(true, false))
        assertEquals("关闭", AutoScrollSettings.toggleLabel416(false, true))
        // 453：选中色口径布尔位恒等不变
        assertTrue(NovelTopInfo.useTitleColorForSelected453(true))
        assertFalse(NovelTopInfo.useTitleColorForSelected453(false))
    }
}
