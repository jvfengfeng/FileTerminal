package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalOrderTest {
    @Test fun numericAwareSorting() {
        val input = listOf("page10.png", "page2.png", "page1.png", "page20.png", "page3.png")
        assertEquals(
            listOf("page1.png", "page2.png", "page3.png", "page10.png", "page20.png"),
            input.sortedWith(NaturalOrder)
        )
    }

    @Test fun leadingZerosCompareEqual() {
        // 第135批：前导零数值相等不再返回 0（同全段相等以原始串决胜，短串先）-> a02(3) 在 a2(2) 后
        assertTrue(NaturalOrder.compare("a02", "a2") > 0)
        assertTrue(NaturalOrder.compare("a2", "a02") < 0)
        assertTrue(NaturalOrder.compare("a02", "a10") < 0)
    }

    @Test fun plainLexicographicFallback() {
        assertTrue(NaturalOrder.compare("abc", "abd") < 0)
        assertTrue(NaturalOrder.compare("abd", "abc") > 0)
        assertEquals(0, NaturalOrder.compare("same", "same"))
        assertTrue(NaturalOrder.compare("ab", "abc") < 0)
    }
}
