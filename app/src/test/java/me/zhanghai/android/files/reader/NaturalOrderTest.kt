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
        assertEquals(0, NaturalOrder.compare("a02", "a2"))
        assertTrue(NaturalOrder.compare("a02", "a10") < 0)
    }

    @Test fun plainLexicographicFallback() {
        assertTrue(NaturalOrder.compare("abc", "abd") < 0)
        assertTrue(NaturalOrder.compare("abd", "abc") > 0)
        assertEquals(0, NaturalOrder.compare("same", "same"))
        assertTrue(NaturalOrder.compare("ab", "abc") < 0)
    }
}
