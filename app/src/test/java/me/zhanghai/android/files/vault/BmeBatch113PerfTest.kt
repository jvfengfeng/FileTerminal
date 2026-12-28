package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch113PerfTest {

    @Test fun childCountsPure() {
        // empty input -> empty map; blank ids skipped; negative counts clamp to 0; later duplicate id wins
        assertEquals(emptyMap<String, Int>(), VaultRowInfo.childCountsOf(emptyList()))
        assertEquals(mapOf("a" to 3, "b" to 0), VaultRowInfo.childCountsOf(listOf("a" to 3, "b" to -2)))
        assertEquals(mapOf("a" to 5), VaultRowInfo.childCountsOf(listOf("" to 9, "a" to 1, "a" to 5)))
        assertTrue(VaultRowInfo.needsChildCount(true))
        assertFalse(VaultRowInfo.needsChildCount(false))
    }
}
