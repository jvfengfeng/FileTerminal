package me.zhanghai.android.files.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第584批：设置与偏好界面 UI 复查纯逻辑（手工核算）。
// 1) summaryRowContentDescription584：动态摘要行绑定层整值读屏（trim 后原样、空回空串）。
// 2) rowContentDescription584：禁用行状态读屏（启用回整句、禁用补尾缀、单侧空回另一侧）。
// 既有回归：541 整句读屏、504 编码与主题色摘要、433 自动上锁句、239 黑色夜间开关、411 黑色夜间生效、262 去重与省略、336 标准文件夹摘要与标题、213 序数回退与类型回退。
class BmeBatch584SettingsPrefsUiTest {

    @Test fun summaryRowDesc584() {
        // 长路径摘要 trim 后原样回整（绑定层省略显示不影响读屏值）
        assertEquals(
            "/data/user/0/com.files.explorer/files/DCIM",
            SettingValueRules.summaryRowContentDescription584("  /data/user/0/com.files.explorer/files/DCIM  ")
        )
        // 短摘要同样回整（省略判定在绑定门控先行，本函数只做整值口径）
        assertEquals("下载", SettingValueRules.summaryRowContentDescription584("下载"))
        // 空与全空白回空串（绑定层空串不覆盖既有读屏口径）
        assertEquals("", SettingValueRules.summaryRowContentDescription584(null))
        assertEquals("", SettingValueRules.summaryRowContentDescription584(""))
        assertEquals("", SettingValueRules.summaryRowContentDescription584("   "))
    }

    @Test fun rowDescDisabled584() {
        // 启用态回 541 整句原样（标题，摘要同句式，单侧空回另一侧）
        assertEquals(
            "主题颜色，蓝色",
            SettingValueRules.rowContentDescription584("主题颜色", "蓝色", true, "当前不可用")
        )
        // 禁用态补尾缀：整句加逗号加尾缀（主题色依赖禁用与黑色夜间关闭禁用同口径）
        assertEquals(
            "主题颜色，Material 3 界面下使用默认配色，当前不可用",
            SettingValueRules.rowContentDescription584("主题颜色", "Material 3 界面下使用默认配色", false, "当前不可用")
        )
        assertEquals(
            "黑色夜间模式，夜间模式关闭时不生效，当前不可用",
            SettingValueRules.rowContentDescription584("黑色夜间模式", "夜间模式关闭时不生效", false, "当前不可用")
        )
        // 整句空只回尾缀；尾缀空只回整句；双空回空串
        assertEquals(
            "当前不可用",
            SettingValueRules.rowContentDescription584("", "", false, "当前不可用")
        )
        assertEquals(
            "主题颜色",
            SettingValueRules.rowContentDescription584("主题颜色", "", false, null)
        )
        assertEquals("", SettingValueRules.rowContentDescription584(null, null, false, null))
        // 尾缀首尾空白先修剪再拼
        assertEquals(
            "标题，摘要，当前不可用",
            SettingValueRules.rowContentDescription584(" 标题 ", " 摘要 ", false, "  当前不可用  ")
        )
    }

    @Test fun regression541_504_433_239_411_262_336_213() {
        // 541：整句读屏单侧空与双空逐值不变
        assertEquals(
            "存储位置，/data/user/0/com.files.explorer/files",
            SettingValueRules.rowContentDescription541("存储位置", "/data/user/0/com.files.explorer/files")
        )
        assertEquals("存储位置", SettingValueRules.rowContentDescription541("  存储位置  ", null))
        assertEquals("", SettingValueRules.rowContentDescription541(null, null))
        // 504：主题色摘要色名优先与回退序号、编码规范名逐值不变
        assertEquals("蓝色", SettingValueRules.themeColorSummary504("0", 3, false, "蓝色"))
        assertEquals("当前颜色序号 2", SettingValueRules.themeColorSummary504("2", 3, false, ""))
        assertEquals("Material 3 界面下使用默认配色", SettingValueRules.themeColorSummary504("0", 3, true, "蓝色"))
        assertEquals("UTF-8", SettingValueRules.charsetSummary504("未知编码XYZ"))
        // 433：自动上锁整句逐值不变（未知回 60 秒句、0 档带风险注）
        assertEquals("离开保险箱界面 1 分钟后自动上锁", SettingValueRules.autoLockSummary433("x"))
        assertEquals("从不自动上锁（保险箱将一直保持解锁，隐私风险自担）", SettingValueRules.autoLockSummary433("0"))
        // 239/411：黑色夜间开关可用性与生效判定不变（OFF 禁用、其余启用）
        assertFalse(SettingValueRules.blackNightSwitchEnabled("OFF"))
        assertFalse(SettingValueRules.blackNightEffective411("off"))
        assertTrue(SettingValueRules.blackNightSwitchEnabled("ON"))
        assertTrue(SettingValueRules.blackNightEffective411("FOLLOW_SYSTEM"))
        // 262：摘要重复判定与省略门控不变
        assertTrue(SettingValueRules.summaryDuplicatesEntryValues("当前值是 UTF-8", listOf("UTF-8")))
        assertFalse(SettingValueRules.summaryDuplicatesEntryValues("说明文案", listOf("UTF-8")))
        assertTrue(SettingValueRules.shouldEllipsizeRow504("x"))
        assertFalse(SettingValueRules.shouldEllipsizeRow504(""))
        // 336：标准文件夹多地址摘要与对话框标题口径不变（转引既有纯逻辑）
        assertEquals("/sdcard/DCIM", me.zhanghai.android.files.navigation.StandardDirectoryPaths.displaySummary336(listOf("/sdcard/DCIM")))
        // 213：序数回退与类型回退不变
        assertEquals(0, SettingValueRules.restoreEnumOrdinal("x", 0, 3))
        assertEquals(2, SettingValueRules.restoreEnumOrdinal("2", 0, 3))
        assertTrue(SettingValueRules.shouldFallbackForStoredType(false, "string", "string"))
        assertFalse(SettingValueRules.shouldFallbackForStoredType(true, "string", "string"))
    }
}
