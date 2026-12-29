package me.zhanghai.android.files.filelist

import me.zhanghai.android.files.settings.SettingValueRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch239SettingsSearchDedupTest {

    @Test fun subtitleLineDropsDuplicateTotal() {
        // 基础计数行已含总数：无筛选时只留基础行，不再拼「共 Y 项」
        assertEquals("2 个文件夹 · 3 个文件", SearchFilter.subtitleLine("2 个文件夹 · 3 个文件", 5, 5, SearchFilter.Filter()))
        // 有筛选时补「符合 X 项」加摘要，不重复总数
        val imageFilter = SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)
        assertEquals("2 个文件夹 · 3 个文件 · 符合 1 项 · 图片", SearchFilter.subtitleLine("2 个文件夹 · 3 个文件", 1, 5, imageFilter))
        // 零命中时符合 0 项仍保留（与计数行语义一致），摘要照显
        assertEquals("2 个文件夹 · 3 个文件 · 符合 0 项 · 图片", SearchFilter.subtitleLine("2 个文件夹 · 3 个文件", 0, 5, imageFilter))
        // 大小筛选摘要用手工复算口径：1000 到 2000 字节
        val sizeFilter = SearchFilter.Filter(minBytes = 1000L, maxBytes = 2000L)
        assertEquals("1 个文件夹 · 5 个文件 · 符合 2 项 · 大小 1000\u20132000 字节", SearchFilter.subtitleLine("1 个文件夹 · 5 个文件", 2, 6, sizeFilter))
        // 基础行空时不留悬空分隔符，只剩符合与摘要
        assertEquals("符合 1 项 · 图片", SearchFilter.subtitleLine("", 1, 5, imageFilter))
        assertEquals("", SearchFilter.subtitleLine("", 0, 0, SearchFilter.Filter()))
        // shown 为负时钳 0，不出现负数文案
        assertEquals("基础 · 符合 0 项 · 图片", SearchFilter.subtitleLine("基础", -3, 5, imageFilter))
        // 既有 countLine 与 summaryLine 口径不变复核
        assertEquals("共 6 项", SearchFilter.countLine(6, 6, SearchFilter.Filter()))
        assertEquals("符合 1 / 共 6 项", SearchFilter.countLine(1, 6, imageFilter))
        assertEquals("图片", SearchFilter.summaryLine(imageFilter))
    }

    @Test fun blackNightSwitchGatedByNightMode() {
        // 夜间模式关闭（OFF）：黑色夜间不生效，开关禁用
        assertFalse(SettingValueRules.blackNightSwitchEnabled("OFF"))
        assertFalse(SettingValueRules.blackNightSwitchEnabled("off"))
        // 其余模式夜间可能生效，保持可用
        assertTrue(SettingValueRules.blackNightSwitchEnabled("ON"))
        assertTrue(SettingValueRules.blackNightSwitchEnabled("FOLLOW_SYSTEM"))
        assertTrue(SettingValueRules.blackNightSwitchEnabled("AUTO_TIME"))
        assertTrue(SettingValueRules.blackNightSwitchEnabled("AUTO_BATTERY"))
        // 空或未知模式名不禁用（避免坏值误禁），与枚举回退口径一致
        assertTrue(SettingValueRules.blackNightSwitchEnabled(null))
        assertTrue(SettingValueRules.blackNightSwitchEnabled(""))
        assertTrue(SettingValueRules.blackNightSwitchEnabled("UNKNOWN"))
    }
}
