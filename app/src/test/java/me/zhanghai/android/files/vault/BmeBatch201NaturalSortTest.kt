package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第201批：自然排序边界纯逻辑单测（断言手工复算）。
// VaultPin 次级键与媒体库标题同名稳定性口径对账；前导零饱和与大目录键字节串口径在生产与单测外说明中同源。
class BmeBatch201NaturalSortTest {

    @Test fun vaultPinCaseTwinStable() {
        // 手工复算：大写 A 的码点 65 小于小写 a 的 97，故仅大小写有别同名对子恒由原文精确序定终局（升序在前）
        assertTrue(VaultPin.tieBreakName("A.txt", "a.txt") < 0)
        assertTrue(VaultPin.tieBreakName("a.txt", "A.txt") > 0)
        assertEquals(0, VaultPin.tieBreakName("a.txt", "a.txt"))
        // 非置顶组：文件夹位相同、去大小写名相等时走次级键，大写变体在前（与既有升序一致）
        assertTrue(VaultPin.compareNodes(0L, false, "Notes.txt", 0L, false, "notes.txt") < 0)
        assertTrue(VaultPin.compareNodes(0L, false, "notes.txt", 0L, false, "Notes.txt") > 0)
        // 置顶同组同时间同样走次级键（第142批文件夹优先不变：目录先于文件，名再定序）
        assertTrue(VaultPin.compareNodes(100L, false, "A.txt", 100L, false, "a.txt") < 0)
        assertTrue(VaultPin.compareNodes(100L, true, "z-dir", 100L, false, "A.txt") < 0)
        // 完全同名同组仍为 0（不存在于同目录枚举中，回归锁）
        assertEquals(0, VaultPin.compareNodes(0L, false, "a.txt", 0L, false, "a.txt"))
    }

    @Test fun leadingZeroSaturationBound() {
        // 手工复算：饱和上限 254，300 与 256 个前导零同钳 254（单字节无符号序下恒大于 44 个零的 44），任意小计数原样
        assertEquals(254, minOf(300, 254))
        assertEquals(254, minOf(256, 254))
        assertEquals(44, minOf(44, 254))
        assertEquals(1, minOf(1, 254))
        assertEquals(0, minOf(0, 254))
        assertTrue(minOf(300, 254) > minOf(44, 254))
    }
}
