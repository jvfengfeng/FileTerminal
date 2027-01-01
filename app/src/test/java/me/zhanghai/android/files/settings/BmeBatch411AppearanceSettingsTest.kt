package me.zhanghai.android.files.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch411AppearanceSettingsTest {
    @Test fun themeColorSummary411() {
        // Material3 开启：明示默认配色（与资源 settings_theme_color_summary_m3 逐字一致口径）
        assertEquals("Material 3 界面下使用默认配色", SettingValueRules.themeColorSummary411("3", 20, true))
        assertEquals("Material 3 界面下使用默认配色", SettingValueRules.themeColorSummary411(null, 20, true))
        // 未开启：报已存序数回退值（非数字与越界回退 0，合法原样）
        assertEquals("当前颜色序号 3", SettingValueRules.themeColorSummary411("3", 20, false))
        assertEquals("当前颜色序号 0", SettingValueRules.themeColorSummary411("x", 20, false))
        assertEquals("当前颜色序号 0", SettingValueRules.themeColorSummary411("99", 20, false))
        assertEquals("当前颜色序号 19", SettingValueRules.themeColorSummary411("19", 20, false))
        assertEquals("当前颜色序号 0", SettingValueRules.themeColorSummary411(null, 0, false))
    }
    @Test fun blackNightEffective411() {
        assertFalse(SettingValueRules.blackNightEffective411("OFF"))
        assertFalse(SettingValueRules.blackNightEffective411("off"))
        assertTrue(SettingValueRules.blackNightEffective411("ON"))
        assertTrue(SettingValueRules.blackNightEffective411("FOLLOW_SYSTEM"))
        assertTrue(SettingValueRules.blackNightEffective411(null))
    }
    @Test fun shouldEllipsize411Regression() {
        assertTrue(SettingValueRules.shouldEllipsize411("语言名长文本"))
        assertFalse(SettingValueRules.shouldEllipsize411(""))
        assertFalse(SettingValueRules.shouldEllipsize411(null))
        // 第262批既有口径回归
        assertTrue(SettingValueRules.shouldEllipsizeSummary("摘要"))
        assertFalse(SettingValueRules.shouldEllipsizeSummary(""))
    }
    @Test fun blackNightSwitchEnabledRegression239() {
        assertFalse(SettingValueRules.blackNightSwitchEnabled("OFF"))
        assertTrue(SettingValueRules.blackNightSwitchEnabled("ON"))
        assertTrue(SettingValueRules.blackNightSwitchEnabled("AUTO_BATTERY"))
    }
}
