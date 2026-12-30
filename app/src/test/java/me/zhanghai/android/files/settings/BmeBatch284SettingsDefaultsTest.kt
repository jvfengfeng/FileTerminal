package me.zhanghai.android.files.settings

import me.zhanghai.android.files.vault.VaultAutoLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 第284批：手工复算枚举默认序数钳制与自动上锁旧延迟归一，与新增纯逻辑逐字对账（纯逻辑无需 Robolectric）
class BmeBatch284SettingsDefaultsTest {

    @Test fun enumDefaultOrdinalClamped() {
        // 手工核算（复用第213批口径）：合法原样、非数字回默认、越界回默认、默认越界钳 0、count 0 回钳后默认
        assertEquals(1, SettingValueRules.restoreEnumOrdinal("1", 1, 3))
        assertEquals(0, SettingValueRules.restoreEnumOrdinal("x", 0, 3))
        assertEquals(2, SettingValueRules.restoreEnumOrdinal("9", 2, 3))
        assertEquals(0, SettingValueRules.restoreEnumOrdinal("5", 5, 3))
        assertEquals(0, SettingValueRules.restoreEnumOrdinal("0", 0, 0))
    }

    @Test fun autoLockLegacyDelaysNormalized() {
        // 手工核算档位 [60,300,900,0]：合法原样；0 不自动原样 null；120 向下最近启用档 60；299->60；300->300；600->300；899->300；900->900；超大钳 900；负值回默认 60；1 秒级过小回默认 60
        assertEquals(60L, VaultAutoLock.normalize(60L))
        assertEquals(300L, VaultAutoLock.normalize(300L))
        assertEquals(900L, VaultAutoLock.normalize(900L))
        assertEquals(0L, VaultAutoLock.normalize(0L))
        assertNull(VaultAutoLock.delayMsFor(0L))
        assertEquals(60L, VaultAutoLock.normalize(120L))
        assertEquals(60L, VaultAutoLock.normalize(299L))
        assertEquals(300L, VaultAutoLock.normalize(600L))
        assertEquals(300L, VaultAutoLock.normalize(899L))
        assertEquals(900L, VaultAutoLock.normalize(99999L))
        assertEquals(60L, VaultAutoLock.normalize(-30L))
        assertEquals(60L, VaultAutoLock.normalize(1L))
        assertEquals(60_000L, VaultAutoLock.delayMsFor(120L))
        assertEquals(900_000L, VaultAutoLock.delayMsFor(99999L))
        // 判定口径不变：解锁且无导入且界面计数为零且档位启用才启动倒计时
        assertTrue(VaultAutoLock.shouldScheduleLock(120L, unlocked = true, ingestRunning = false, vaultUiCount = 0))
        assertTrue(VaultAutoLock.shouldScheduleLock(999L, unlocked = true, ingestRunning = false, vaultUiCount = 0))
    }

    @Test fun autoLock999StillSchedules() {
        // 第222批口径回归：999 历史未知值在新归一钳 900 档后仍应排倒计时（900>0 启用）
        assertEquals(900L, VaultAutoLock.normalize(999L))
        assertTrue(VaultAutoLock.shouldScheduleLock(999L, unlocked = true, ingestRunning = false, vaultUiCount = 0))
    }
}
