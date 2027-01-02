package me.zhanghai.android.files.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第504批：通用设置界面摘要与真实偏好同源纯逻辑（手工核算）。
// 1) 主题色摘要报当前生效色名：M3 明示默认配色；未开启报色名（序数回退校验、色名空白回退序号）。
// 2) 摘要与当前值同义重复谓词：静态摘要含当前值标签则去摘要；说明摘要保留；空入参不误判。
// 3) 编码行当前值摘要：已存值规范化（合法原样、空白/未知回退 UTF-8），恢复默认口径一致。
// 4) 整屏省略门控与 411/262 既有口径一致（非空设省略，空与 null 不设）。
class BmeBatch504SettingsSummaryTest {

    @Test fun themeColorSummary504() {
        assertEquals("Material 3 界面下使用默认配色", SettingValueRules.themeColorSummary504("3", 20, true, "MATERIAL_INDIGO"))
        assertEquals("Material 3 界面下使用默认配色", SettingValueRules.themeColorSummary504(null, 20, true, null))
        assertEquals("MATERIAL_INDIGO", SettingValueRules.themeColorSummary504("3", 20, false, "MATERIAL_INDIGO"))
        assertEquals("当前颜色序号 0", SettingValueRules.themeColorSummary504("x", 20, false, null))
        assertEquals("当前颜色序号 0", SettingValueRules.themeColorSummary504("99", 20, false, ""))
        assertEquals("当前颜色序号 19", SettingValueRules.themeColorSummary504("19", 20, false, "  "))
        assertEquals("MATERIAL_RED", SettingValueRules.themeColorSummary504("1", 20, false, "  MATERIAL_RED  "))
        assertEquals("当前颜色序号 0", SettingValueRules.themeColorSummary504(null, 0, false, null))
        // 411 既有口径回归：themeColorSummary411 序数回退与行摘要构建一致
        assertEquals("当前颜色序号 3", SettingValueRules.themeColorSummary411("3", 20, false))
        assertEquals("Material 3 界面下使用默认配色", SettingValueRules.themeColorSummary504("3", 20, true, "MATERIAL_INDIGO"))
    }

    @Test fun hideStaticSummary504() {
        // 手工核算：静态摘要逐字含当前值标签判双显（去摘要只留当前值）
        assertTrue(SettingValueRules.shouldHideStaticSummary504("安装 / 查看包内容 / 每次先询问", "安装"))
        assertTrue(SettingValueRules.shouldHideStaticSummary504("开关说明含自动二字", "自动"))
        // 说明摘要不含当前值标签保留
        assertFalse(SettingValueRules.shouldHideStaticSummary504("应用中最常见的颜色", "MATERIAL_RED"))
        assertFalse(SettingValueRules.shouldHideStaticSummary504("仅夜间生效时背景更黑", "跟随系统"))
        assertFalse(SettingValueRules.shouldHideStaticSummary504(null, "安装"))
        assertFalse(SettingValueRules.shouldHideStaticSummary504("安装", null))
        assertFalse(SettingValueRules.shouldHideStaticSummary504("", "安装"))
    }

    @Test fun charsetSummary504() {
        // 手工核算：charsetOrUtf8 规范名（合法原样大写、空白/未知回退 UTF-8）
        assertEquals("UTF-8", SettingValueRules.charsetSummary504("UTF-8"))
        assertEquals("GBK", SettingValueRules.charsetSummary504("GBK"))
        assertEquals("UTF-8", SettingValueRules.charsetSummary504("  "))
        assertEquals("UTF-8", SettingValueRules.charsetSummary504(null))
        assertEquals("UTF-8", SettingValueRules.charsetSummary504("不存在的编码名XYZ"))
        assertEquals("GBK", SettingValueRules.charsetSummary504("  GBK  "))
    }

    @Test fun ellipsizeRow504Regression() {
        assertTrue(SettingValueRules.shouldEllipsizeRow504("/storage/emulated/0/很长的默认目录路径很长的默认目录"))
        assertTrue(SettingValueRules.shouldEllipsizeRow504("标题"))
        assertFalse(SettingValueRules.shouldEllipsizeRow504(""))
        assertFalse(SettingValueRules.shouldEllipsizeRow504(null))
        // 既有口径回归（262/411）
        assertTrue(SettingValueRules.shouldEllipsizeSummary("摘要"))
        assertFalse(SettingValueRules.shouldEllipsize411(""))
    }
}