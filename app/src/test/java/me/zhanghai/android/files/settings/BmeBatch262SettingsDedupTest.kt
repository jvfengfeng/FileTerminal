package me.zhanghai.android.files.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch262SettingsDedupTest {

    @Test fun summaryListingAllEntriesIsDuplicate() {
        // 摘要逐字列举候选值标签时与当前值摘要双显（点开 APK 默认动作旧摘要）
        assertTrue(
            SettingValueRules.summaryDuplicatesEntryValues(
                "安装 / 查看包内容 / 每次先询问",
                listOf("安装", "查看内容", "询问操作")
            )
        )
        // 长文件名显示方式旧摘要含「滚动」候选标签（英文旧摘要同理含 Marquee 口径）
        assertTrue(
            SettingValueRules.summaryDuplicatesEntryValues(
                "文件名过长放不下一行时如何截断（滚动 = 自动横向滚动）",
                listOf("省略开头", "省略中间", "省略结尾", "滚动")
            )
        )
        // 保险箱档位旧摘要含「不自动上锁」候选标签，但摘要主体「多久自动上锁」不含该标签字面以外的完整标签时不误判由下例锁定
        assertFalse(
            SettingValueRules.summaryDuplicatesEntryValues(
                "离开保险箱界面后多久自动上锁（不自动上锁 = 隐私风险自担）",
                listOf("1 分钟（默认）", "5 分钟", "15 分钟")
            )
        )
    }

    @Test fun explanatorySummaryIsNotDuplicate() {
        // 手工核算（#422）：摘要含候选标签「开启」时按子串口径判重复，黑色夜间原摘要即属此例
        assertTrue(
            SettingValueRules.summaryDuplicatesEntryValues(
                "仅夜间模式开启时生效，背景更黑更省电",
                listOf("跟随系统", "关闭", "开启", "基于时间", "基于省电模式")
            )
        )
        // 说明性摘要不含任何候选标签时保留：逐项核对 跟随系统、关闭、开启、基于时间、基于省电模式 均非子串
        assertFalse(
            SettingValueRules.summaryDuplicatesEntryValues(
                "仅夜间模式生效时背景更黑更省电",
                listOf("跟随系统", "关闭", "开启", "基于时间", "基于省电模式")
            )
        )
        // 含「应用中最常见的颜色」类说明摘要与候选标签无交集时保留
        assertFalse(
            SettingValueRules.summaryDuplicatesEntryValues(
                "应用中最常见的颜色",
                listOf("红色", "蓝色", "绿色")
            )
        )
        // 空摘要与空标签不误判
        assertFalse(SettingValueRules.summaryDuplicatesEntryValues(null, listOf("安装")))
        assertFalse(SettingValueRules.summaryDuplicatesEntryValues("  ", listOf("安装")))
        assertFalse(SettingValueRules.summaryDuplicatesEntryValues("安装 / 查看", listOf("  ")))
        // 大小写不敏感：英文摘要含标签大写变体仍判重复
        assertTrue(
            SettingValueRules.summaryDuplicatesEntryValues(
                "Install / View Contents / Ask every time",
                listOf("install", "view contents", "ask what to do")
            )
        )
    }

    @Test fun ellipsizeOnlyWhenSummaryNonEmpty() {
        // 非空摘要设单行省略（长路径），空与 null 不设
        assertTrue(SettingValueRules.shouldEllipsizeSummary("/storage/emulated/0/Download/很长的自定义默认目录路径"))
        assertFalse(SettingValueRules.shouldEllipsizeSummary(null))
        assertFalse(SettingValueRules.shouldEllipsizeSummary(""))
    }
}
