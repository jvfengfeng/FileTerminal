package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch163FormatSpecTest {
    @Test fun parseExplicitPositional() {
        val specs = FormatSpecRules.parse("Extracting %1\$s to %2\$s")
        assertEquals(2, specs.size)
        assertEquals(FormatSpecRules.Spec(1, 's'), specs[0])
        assertEquals(FormatSpecRules.Spec(2, 's'), specs[1])
        assertEquals(2, FormatSpecRules.requiredArgCount("Extracting %1\$s to %2\$s"))
    }
    @Test fun parseImplicitAndPercentPercent() {
        val specs = FormatSpecRules.parse("100%% done: %s of %d")
        assertEquals(2, specs.size)
        assertEquals(FormatSpecRules.Spec(1, 's'), specs[0])
        assertEquals(FormatSpecRules.Spec(2, 'd'), specs[1])
        assertEquals(2, FormatSpecRules.requiredArgCount("100%% done: %s of %d"))
    }
    @Test fun parseFlagsAndPrecision() {
        val a = FormatSpecRules.parse("%1\$,d selected")
        assertEquals(listOf(FormatSpecRules.Spec(1, 'd')), a)
        val b = FormatSpecRules.parse("f/%1\$.1f")
        assertEquals(listOf(FormatSpecRules.Spec(1, 'f')), b)
        assertEquals(1, FormatSpecRules.requiredArgCount("%1\$,d selected"))
    }
    @Test fun parseNoSpecAndTrailing() {
        assertEquals(0, FormatSpecRules.parse("no spec").size)
        assertEquals(0, FormatSpecRules.requiredArgCount("no spec"))
        assertEquals(0, FormatSpecRules.parse("trailing%").size)
        assertEquals(1, FormatSpecRules.parse("%s%").size)
    }
    @Test fun sameSpecsConsistency() {
        assertTrue(FormatSpecRules.sameSpecs("Move %1\$s to %2\$s", "M %1\$s -> %2\$s"))
        assertFalse(FormatSpecRules.sameSpecs("Move %1\$s", "M %1\$s -> %2\$s"))
        assertFalse(FormatSpecRules.sameSpecs("Count %1\$d", "N %1\$s"))
        assertEquals(2, FormatSpecRules.requiredArgCount("%2\$s %1\$s"))
    }
}
