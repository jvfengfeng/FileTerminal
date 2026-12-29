package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第222批：自动上锁与解锁节流复查纯逻辑单测（断言手工复算）。
// 单调剩余：锚点为 0 或 delay 为 0 时为 0；墙钟回拨时单调差仍前进取大；
// 前跳墙钟越过到期而单调未满时有效剩余取单调下限；重启锚点归零靠墙钟口径；
// 自动上锁启动判定四条件与既有档位回归。纯逻辑无 Robolectric，UnlockThrottle 为 internal 同包可测。
class BmeBatch222AutoLockThrottleTest {

    @Test fun monotonicRemainingGuardsRollbackAndJump() {
        // 手工复算：锚点 5000、delay 4000；单调到 7000 已过 2000 剩 2000；到 9000 恰满剩 0；到 11000 过满钳 0
        assertEquals(2000L, UnlockThrottle.monotonicRemainingMs(5_000L, 7_000L, 4_000L))
        assertEquals(0L, UnlockThrottle.monotonicRemainingMs(5_000L, 9_000L, 4_000L))
        assertEquals(0L, UnlockThrottle.monotonicRemainingMs(5_000L, 11_000L, 4_000L))
        // 锚点归零（重启或自由试错期）单调剩余恒 0；单调回绕（now 小于锚点）按已过 0 计满 delay
        assertEquals(0L, UnlockThrottle.monotonicRemainingMs(0L, 7_000L, 4_000L))
        assertEquals(0L, UnlockThrottle.monotonicRemainingMs(5_000L, 7_000L, 0L))
        assertEquals(4_000L, UnlockThrottle.monotonicRemainingMs(5_000L, 4_000L, 4_000L))
        // 是否记锚点：仅正退避记
        assertFalse(UnlockThrottle.shouldAnchorMonotonic(0L))
        assertTrue(UnlockThrottle.shouldAnchorMonotonic(1L))
    }

    @Test fun effectiveRemainingTakesMaxOfWallAndMonotonic() {
        // 手工复算一（墙钟回拨）：到期 103000、高水位 100000、墙钟回拨到 90000，
        // 墙钟剩余 = 103000 - max(100000,90000) = 3000；单调锚点 5000 到 6000 delay 4000 剩 3000；有效取大 3000
        assertEquals(3_000L, UnlockThrottle.effectiveRemainingMs(103_000L, 90_000L, 100_000L, 5_000L, 6_000L, 4_000L))
        // 手工复算二（墙钟前跳）：墙钟跳到 200000 已过到期墙钟剩余 0，
        // 单调仅过 1000 剩 3000，有效取大 3000 不被前跳跳过
        assertEquals(3_000L, UnlockThrottle.effectiveRemainingMs(103_000L, 200_000L, 100_000L, 5_000L, 6_000L, 4_000L))
        // 手工复算三（重启锚点归零）：单调剩 0，到期 103000 墙钟 100500 高水位 100000 有效时刻 100500 剩 2500，靠墙钟继续节流
        assertEquals(2_500L, UnlockThrottle.effectiveRemainingMs(103_000L, 100_500L, 100_000L, 0L, 6_000L, 4_000L))
        // 两口径皆到期：墙钟过到期且单调满，剩 0
        assertEquals(0L, UnlockThrottle.effectiveRemainingMs(103_000L, 200_000L, 100_000L, 5_000L, 20_000L, 4_000L))
        // 自由试错期 delay 0 且到期 0：剩 0
        assertEquals(0L, UnlockThrottle.effectiveRemainingMs(0L, 100_000L, 100_000L, 0L, 6_000L, 0L))
    }

    @Test fun autoLockScheduleRequiresAllConditions() {
        // 手工复算：已解锁、无导入、计数为零、档位非 0（60 秒档）四者齐才启动
        assertTrue(VaultAutoLock.shouldScheduleLock(60L, unlocked = true, ingestRunning = false, vaultUiCount = 0))
        // 锁定时、导入中、任一保险箱界面在屏（计数大于 0，含阅读器）、0 档不自动四种均不启动
        assertFalse(VaultAutoLock.shouldScheduleLock(60L, unlocked = false, ingestRunning = false, vaultUiCount = 0))
        assertFalse(VaultAutoLock.shouldScheduleLock(60L, unlocked = true, ingestRunning = true, vaultUiCount = 0))
        assertFalse(VaultAutoLock.shouldScheduleLock(60L, unlocked = true, ingestRunning = false, vaultUiCount = 1))
        assertFalse(VaultAutoLock.shouldScheduleLock(0L, unlocked = true, ingestRunning = false, vaultUiCount = 0))
        // 未知档位回退默认 60 秒档仍可自动锁定（与 delayMsFor 既有口径一致）
        assertTrue(VaultAutoLock.shouldScheduleLock(999L, unlocked = true, ingestRunning = false, vaultUiCount = 0))
        // 暗码下限与档位回归锁定
        assertEquals(6, PasscodeChange.MIN_LENGTH)
        assertEquals(60L, VaultAutoLock.normalize(60L))
        assertEquals(null, VaultAutoLock.delayMsFor(0L))
    }
}
