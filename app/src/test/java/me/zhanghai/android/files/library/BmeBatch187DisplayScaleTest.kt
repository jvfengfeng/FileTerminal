package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第187批：字体缩放与系统显示纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch187DisplayScaleTest {

    @Test fun fontScaleNormalizeRules() {
        // 钳 1.0..2.0：1.0 原样、0.85 回 1.0、2.5 钳 2.0、1.3 原样、NaN 与零回 1.0
        assertEquals(1.0f, DisplayScaleRules.normalizeFontScale(1.0f), 0.0001f)
        assertEquals(1.0f, DisplayScaleRules.normalizeFontScale(0.85f), 0.0001f)
        assertEquals(2.0f, DisplayScaleRules.normalizeFontScale(2.5f), 0.0001f)
        assertEquals(1.3f, DisplayScaleRules.normalizeFontScale(1.3f), 0.0001f)
        assertEquals(1.0f, DisplayScaleRules.normalizeFontScale(Float.NaN), 0.0001f)
        assertEquals(1.0f, DisplayScaleRules.normalizeFontScale(0f), 0.0001f)
        assertEquals(1.0f, DisplayScaleRules.normalizeFontScale(Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test fun effectiveRowHeightRules() {
        // 44dp 缩放 1.0 得 44；1.3 得 58（57.2 上取整）；36dp 缩放 0.8（归一 1.0）得 36 不缩小；52dp 缩放 2.5（钳 2.0）得 104；存档 0 钳 1 后缩放 1.0 得 1
        assertEquals(44, DisplayScaleRules.effectiveRowHeightDp(44, 1.0f))
        assertEquals(58, DisplayScaleRules.effectiveRowHeightDp(44, 1.3f))
        assertEquals(36, DisplayScaleRules.effectiveRowHeightDp(36, 0.8f))
        assertEquals(104, DisplayScaleRules.effectiveRowHeightDp(52, 2.5f))
        assertEquals(1, DisplayScaleRules.effectiveRowHeightDp(0, 1.0f))
        // 44dp 缩放 1.5 得 66（66.0 整，+0.999 取整仍 66）
        assertEquals(66, DisplayScaleRules.effectiveRowHeightDp(44, 1.5f))
    }

    @Test fun touchTargetAndDarkSuggestRules() {
        // 触控下限 48：36 钳 48、48 原样、64 原样；达标仅 >=48
        assertEquals(48, DisplayScaleRules.touchTargetDp(36))
        assertEquals(48, DisplayScaleRules.touchTargetDp(48))
        assertEquals(64, DisplayScaleRules.touchTargetDp(64))
        assertTrue(DisplayScaleRules.isTouchTargetOk(48))
        assertFalse(DisplayScaleRules.isTouchTargetOk(47))
        // 深色建议：系统深+亮底主题建议；系统深+夜间主题不建议；系统浅+亮底不建议
        assertTrue(DisplayScaleRules.suggestsDarkReaderTheme(true, false))
        assertFalse(DisplayScaleRules.suggestsDarkReaderTheme(true, true))
        assertFalse(DisplayScaleRules.suggestsDarkReaderTheme(false, false))
        assertFalse(DisplayScaleRules.suggestsDarkReaderTheme(false, true))
    }
}
