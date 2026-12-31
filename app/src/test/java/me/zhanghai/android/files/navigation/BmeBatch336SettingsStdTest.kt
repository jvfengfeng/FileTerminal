package me.zhanghai.android.files.navigation

import me.zhanghai.android.files.settings.SettingValueRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第336批 设置页与标准文件夹地址 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch336SettingsStdTest {

    @Test fun displaySummaryVariants() {
        // 单地址原样；多地址中点拼接；空白项过滤；空列表空串；长串保留尾段省略号开头共 40 字
        assertEquals("/a", StandardDirectoryPaths.displaySummary336(listOf("/a")))
        assertEquals("/a \u00b7 /b", StandardDirectoryPaths.displaySummary336(listOf("/a", "/b")))
        assertEquals("", StandardDirectoryPaths.displaySummary336(listOf("")))
        assertEquals("/x", StandardDirectoryPaths.displaySummary336(listOf("  ", "/x")))
        val longPath = "/very/long/path/that/goes/on/and/on/and/on/12345"
        val cut = StandardDirectoryPaths.displaySummary336(listOf(longPath))
        assertEquals(40, cut.length)
        assertTrue(cut.startsWith("\u2026"))
        assertTrue(cut.endsWith("12345"))
    }

    @Test fun dialogTitleVariants() {
        // 短名拼前缀；空名只显前缀；空前缀只显名；30 字长名截前 27 字加省略号
        assertEquals("\u7f16\u8f91\u5730\u5740 \u00b7 DCIM", StandardDirectoryPaths.dialogTitle336("\u7f16\u8f91\u5730\u5740", "DCIM"))
        assertEquals("\u7f16\u8f91\u5730\u5740", StandardDirectoryPaths.dialogTitle336("\u7f16\u8f91\u5730\u5740", ""))
        assertEquals("\u77ed\u540d", StandardDirectoryPaths.dialogTitle336("", "\u77ed\u540d"))
        val longName = "012345678901234567890123456789"
        assertEquals(30, longName.length)
        assertEquals("\u7f16\u8f91\u5730\u5740 \u00b7 012345678901234567890123456\u2026", StandardDirectoryPaths.dialogTitle336("\u7f16\u8f91\u5730\u5740", longName))
    }

    @Test fun baseLineRegression() {
        // 回归：摘要省略门控（第262批）与抽屉标题去重（第248批）口径不变
        assertTrue(SettingValueRules.shouldEllipsizeSummary("/storage/emulated/0/Download/long"))
        assertFalse(SettingValueRules.shouldEllipsizeSummary(""))
        assertEquals("\u76f8\u7247", BookmarkEntryRules.standardAddressTitle("\u76f8\u7247", "DCIM", 0))
        assertEquals("\u76f8\u7247 \u00b7 DCIM2", BookmarkEntryRules.standardAddressTitle("\u76f8\u7247", "DCIM2", 1))
        assertEquals(listOf("/b1", "/b2"), StandardDirectoryPaths.parse("B\t/b1\nB\t/b2")["B"])
    }
}
