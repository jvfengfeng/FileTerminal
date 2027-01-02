package me.zhanghai.android.files.library

import me.zhanghai.android.files.settings.SettingValueRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第541批：设置页与关于页 UI 复查纯逻辑（手工核算）。
// 1) rowContentDescription541：设置行标题/摘要拼读屏（单侧空只回另一侧、双空空串）。
// 2) versionValueContentDescription541：版本号拼标题读屏，空版本号回空串。
// 既有口径回归：411/504 外观与编码摘要、433 自动上锁句、258 版本标题显隐与仓库行去重、455 许可头行。
class BmeBatch541SettingsAboutUiTest {

    @Test fun rowContentDescription() {
        // 手工核算：标题，摘要（各自 trim），单侧空只回另一侧，双空回空串
        assertEquals(
            "存储位置，/data/user/0/com.files.explorer/files",
            SettingValueRules.rowContentDescription541("存储位置", "/data/user/0/com.files.explorer/files")
        )
        assertEquals(
            "存储位置",
            SettingValueRules.rowContentDescription541("  存储位置  ", null)
        )
        assertEquals(
            "摘要文案",
            SettingValueRules.rowContentDescription541("", "  摘要文案  ")
        )
        assertEquals("", SettingValueRules.rowContentDescription541(null, null))
        assertEquals("", SettingValueRules.rowContentDescription541("  ", "  "))
    }

    @Test fun versionValueContentDescription() {
        // 手工核算：标题，版本号；标题空只回版本号；版本号空（空白/null）回空串不回裸标题
        assertEquals(
            "版本，1.10.428 (583)",
            AboutInfoDedup.versionValueContentDescription541("版本", "1.10.428 (583)")
        )
        assertEquals(
            "1.10.428 (583)",
            AboutInfoDedup.versionValueContentDescription541("  ", " 1.10.428 (583) ")
        )
        assertEquals("", AboutInfoDedup.versionValueContentDescription541("版本", null))
        assertEquals("", AboutInfoDedup.versionValueContentDescription541("版本", "   "))
        assertEquals("", AboutInfoDedup.versionValueContentDescription541(null, ""))
    }

    @Test fun regression258_411_433_455_504() {
        // 258：版本号非空隐藏标题、空白显标题；仓库行二选一逐值不变
        assertFalse(AboutInfoDedup.shouldShowVersionTitle("1.10.428 (583)"))
        assertTrue(AboutInfoDedup.shouldShowVersionTitle(""))
        assertTrue(AboutInfoDedup.shouldShowVersionTitle("   "))
        assertFalse(AboutInfoDedup.shouldShowAuthorRepoRow(true))
        assertTrue(AboutInfoDedup.shouldShowAuthorRepoRow(false))
        // 411/504：主题色摘要——M3 开输出默认配色句、色名优先、空名回序号逐值不变
        assertEquals("Material 3 界面下使用默认配色", SettingValueRules.themeColorSummary504("0", 3, true, "蓝色"))
        assertEquals("蓝色", SettingValueRules.themeColorSummary504("0", 3, false, "蓝色"))
        assertEquals("当前颜色序号 2", SettingValueRules.themeColorSummary504("2", 3, false, ""))
        assertEquals("当前颜色序号 0", SettingValueRules.themeColorSummary504("x", 3, false, null))
        // 504：编码摘要规范名与同义重复判定逐值不变
        assertEquals("UTF-8", SettingValueRules.charsetSummary504("未知编码XYZ"))
        assertTrue(SettingValueRules.shouldHideStaticSummary504("当前值是 UTF-8", "UTF-8"))
        assertFalse(SettingValueRules.shouldHideStaticSummary504("说明文案", "UTF-8"))
        // 433：自动上锁整句逐值不变（未知回 60 秒句、0 档带风险注）
        assertEquals("离开保险箱界面 1 分钟后自动上锁", SettingValueRules.autoLockSummary433("x"))
        assertEquals("从不自动上锁（保险箱将一直保持解锁，隐私风险自担）", SettingValueRules.autoLockSummary433("0"))
        // 455：许可头行三段逐值不变
        assertEquals("Coil", AboutInfoDedup.licenseHeadName455("  Coil  "))
        assertEquals("", AboutInfoDedup.licenseHeadUrl455("Coil", ""))
        assertEquals("Copyright 1994 Oracle", AboutInfoDedup.licenseHeadCopyright455("Copyright 1994 Oracle"))
        // 239/411：黑色夜间开关可用性与省略门控不变
        assertFalse(SettingValueRules.blackNightSwitchEnabled("OFF"))
        assertTrue(SettingValueRules.blackNightSwitchEnabled("ON"))
        assertTrue(SettingValueRules.shouldEllipsizeRow504("x"))
        assertFalse(SettingValueRules.shouldEllipsizeRow504(""))
    }
}
