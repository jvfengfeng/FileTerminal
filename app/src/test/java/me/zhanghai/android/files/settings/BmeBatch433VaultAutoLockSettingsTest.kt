package me.zhanghai.android.files.settings

import me.zhanghai.android.files.vault.PasscodeInputRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B433 vault auto lock setting row summary and ellipsis gate. Hand computed from implementation.
class BmeBatch433VaultAutoLockSettingsTest {

    @Test fun autoLockSummaryPerTier() {
        assertEquals("离开保险箱界面 1 分钟后自动上锁", SettingValueRules.autoLockSummary433("60"))
        assertEquals("离开保险箱界面 5 分钟后自动上锁", SettingValueRules.autoLockSummary433("300"))
        assertEquals("离开保险箱界面 15 分钟后自动上锁", SettingValueRules.autoLockSummary433("900"))
        assertEquals("从不自动上锁（保险箱将一直保持解锁，隐私风险自担）", SettingValueRules.autoLockSummary433("0"))
    }

    @Test fun autoLockSummaryFallback() {
        assertEquals("离开保险箱界面 1 分钟后自动上锁", SettingValueRules.autoLockSummary433(null))
        assertEquals("离开保险箱界面 1 分钟后自动上锁", SettingValueRules.autoLockSummary433(""))
        assertEquals("离开保险箱界面 1 分钟后自动上锁", SettingValueRules.autoLockSummary433("abc"))
        assertEquals("离开保险箱界面 1 分钟后自动上锁", SettingValueRules.autoLockSummary433("12345"))
        assertEquals("离开保险箱界面 1 分钟后自动上锁", SettingValueRules.autoLockSummary433("-5"))
        assertEquals("离开保险箱界面 5 分钟后自动上锁", SettingValueRules.autoLockSummary433(" 300 "))
    }

    @Test fun autoLockSummaryMatches420() {
        val tiers = listOf(60L, 300L, 900L, 0L)
        for (sec in tiers) {
            assertEquals(PasscodeInputRules.autoLockSummary420(sec), SettingValueRules.autoLockSummary433(sec.toString()))
        }
        assertEquals(PasscodeInputRules.autoLockSummary420(12345L), SettingValueRules.autoLockSummary433("12345"))
        assertEquals(PasscodeInputRules.autoLockSummary420(-5L), SettingValueRules.autoLockSummary433("-5"))
    }

    @Test fun ellipsizeGate433() {
        assertTrue(SettingValueRules.shouldEllipsize433("离开保险箱界面 1 分钟后自动上锁"))
        assertFalse(SettingValueRules.shouldEllipsize433(""))
        assertFalse(SettingValueRules.shouldEllipsize433(null))
    }

    @Test fun regression262411() {
        assertFalse(
            SettingValueRules.summaryDuplicatesEntryValues(
                "离开保险箱界面后多久自动上锁（不自动上锁 = 隐私风险自担）",
                listOf("1 分钟（默认）", "5 分钟", "15 分钟")
            )
        )
        assertTrue(SettingValueRules.shouldEllipsizeSummary("摘要"))
        assertFalse(SettingValueRules.shouldEllipsizeSummary(""))
        assertEquals("Material 3 界面下使用默认配色", SettingValueRules.themeColorSummary411("3", 20, true))
        assertEquals("当前颜色序号 3", SettingValueRules.themeColorSummary411("3", 20, false))
    }
}
