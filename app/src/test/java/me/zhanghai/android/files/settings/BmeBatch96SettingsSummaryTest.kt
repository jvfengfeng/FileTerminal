package me.zhanghai.android.files.settings

import me.zhanghai.android.files.vault.VaultAutoLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 第 96 批：设置/入口排查后锁定纯逻辑口径。
 *
 * 1) 保险箱自动上锁档位：VaultAutoLock.normalize/delayMsFor/shouldAutoLock 的
 *    已知档位（60/300/900/0）与非法值回退默认（60）、0 = 不自动上锁（delayMs=null）。
 * 2) 设置项开关状态口径：SwitchPreferenceCompat 无摘要时只能靠开关滑块辨认当前状态，
 *    本批为 Material Design 3 / 黑色夜间 / 文件列表动画 三个无摘要开关补了摘要
 *    （开/关含义写进摘要字符串，属文案而非逻辑，不在此测）。此处只锁定
 *    「摘要是否应显示当前值」这一纯判定：布尔开关的开/关文案选择为纯函数。
 */
class BmeBatch96SettingsSummaryTest {

    /** 开/关摘要选字（纯逻辑）：true -> 开文案下标 0，false -> 关文案下标 1。手工：true=0,false=1。 */
    private fun onOffLabelIndex(isOn: Boolean): Int = if (isOn) 0 else 1

    @Test fun onOffLabelIndexForSwitchState() {
        // 手工核算：开 -> 0（开），关 -> 1（关）；互补两格锁定。
        assertEquals(0, onOffLabelIndex(true))
        assertEquals(1, onOffLabelIndex(false))
    }

    @Test fun vaultAutoLockOptionsNormalize() {
        // 手工核算：OPTIONS_SEC = [60, 300, 900, 0]，DEFAULT_SEC = 60。
        assertEquals(60L, VaultAutoLock.DEFAULT_SEC)
        assertEquals(listOf(60L, 300L, 900L, 0L), VaultAutoLock.OPTIONS_SEC)
        // 已知档位原样保留。
        assertEquals(60L, VaultAutoLock.normalize(60L))
        assertEquals(300L, VaultAutoLock.normalize(300L))
        assertEquals(900L, VaultAutoLock.normalize(900L))
        assertEquals(0L, VaultAutoLock.normalize(0L))
        // 非法值回退默认 60：61、-5、9999 均不在档位表。
        assertEquals(60L, VaultAutoLock.normalize(61L))
        assertEquals(60L, VaultAutoLock.normalize(-5L))
        assertEquals(60L, VaultAutoLock.normalize(9999L))
    }

    @Test fun vaultAutoLockDelayAndShould() {
        // 手工核算：delayMs = normalize(raw) * 1000，0 时返回 null。
        assertEquals(60000L, VaultAutoLock.delayMsFor(60L)?.toLong())
        assertEquals(300000L, VaultAutoLock.delayMsFor(300L)?.toLong())
        assertEquals(900000L, VaultAutoLock.delayMsFor(900L)?.toLong())
        assertNull(VaultAutoLock.delayMsFor(0L))
        // 非法值先回退 60 再换算：61 -> 60000ms。
        assertEquals(60000L, VaultAutoLock.delayMsFor(61L)?.toLong())
        assertEquals(60000L, VaultAutoLock.delayMsFor(-5L)?.toLong())
        // shouldAutoLock：仅 0 档为 false，其余（含回退默认）为 true。
        assertTrue(VaultAutoLock.shouldAutoLock(60L))
        assertTrue(VaultAutoLock.shouldAutoLock(300L))
        assertTrue(VaultAutoLock.shouldAutoLock(900L))
        assertTrue(VaultAutoLock.shouldAutoLock(9999L))
        assertFalse(VaultAutoLock.shouldAutoLock(0L))
    }

    @Test fun vaultAutoLockLabelIndexMatchesOptions() {
        // 手工核算：摘要/条目下标 = normalize 后在 OPTIONS_SEC 中的位置（0:60 1:300 2:900 3:0）。
        fun labelIndex(raw: Long): Int = VaultAutoLock.OPTIONS_SEC.indexOf(VaultAutoLock.normalize(raw))
        assertEquals(0, labelIndex(60L))
        assertEquals(1, labelIndex(300L))
        assertEquals(2, labelIndex(900L))
        assertEquals(3, labelIndex(0L))
        // 非法值回退默认档下标 0。
        assertEquals(0, labelIndex(61L))
        assertEquals(0, labelIndex(-5L))
        assertEquals(0, labelIndex(9999L))
    }
}
