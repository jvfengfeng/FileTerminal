package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第197批：未知时间判定与排序键纯逻辑（DateBoundRules），与三处行显示及列表排序接线同源。 */
class BmeBatch197TimeBoundTest {

    @Test fun knownBounds() {
        // 手工核算：上限常量 253402300799999；1ms 与上限本身为已知；0、负值、超上限 1ms 为未知。
        assertEquals(253402300799999L, DateBoundRules.MAX_KNOWN_EPOCH_MS)
        assertTrue(DateBoundRules.isKnown(1L))
        assertTrue(DateBoundRules.isKnown(253402300799999L))
        assertFalse(DateBoundRules.isKnown(0L))
        assertFalse(DateBoundRules.isKnown(-1L))
        assertFalse(DateBoundRules.isKnown(253402300800000L))
    }

    @Test fun shouldShowOnlyKnown() {
        // 手工核算：1970 前与超远未来不显示行时间；常规 2024 年毫秒 1700000000000 显示。
        assertFalse(DateBoundRules.shouldShowTime(0L))
        assertFalse(DateBoundRules.shouldShowTime(-86400000L))
        assertFalse(DateBoundRules.shouldShowTime(253402300800000L))
        assertTrue(DateBoundRules.shouldShowTime(1700000000000L))
    }

    @Test fun sortKeyUnknownFirst() {
        // 手工核算：未知钳 -1 小于任意已知正值；已知原样；超上限与 0 同为 -1。
        assertEquals(-1L, DateBoundRules.sortKey(0L))
        assertEquals(-1L, DateBoundRules.sortKey(253402300800000L))
        assertEquals(1700000000000L, DateBoundRules.sortKey(1700000000000L))
        assertTrue(DateBoundRules.sortKey(0L) < DateBoundRules.sortKey(1700000000000L))
    }

    @Test fun sortKeyTextPad20() {
        // 手工核算：-1 补 20 位为 19 个 0 加 -1 的文本长度 20；正值 1700000000000 十三位补前导 0 至 20 位且字典序小于未知否（未知在前）。
        val unknown = DateBoundRules.sortKeyText(0L)
        val known = DateBoundRules.sortKeyText(1700000000000L)
        assertEquals(20, unknown.length)
        assertEquals(20, known.length)
        assertEquals("-1", unknown.trimStart('0'))
        assertEquals("1700000000000", known.trimStart('0'))
        assertTrue(unknown < known)
    }
}
