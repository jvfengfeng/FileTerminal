package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch123SearchPrivacyTest {

    @Test fun normalizedTrimsAndNullToEmpty() {
        assertEquals("", SearchKeywordGuard.normalized(null))
        assertEquals("", SearchKeywordGuard.normalized(""))
        assertEquals("", SearchKeywordGuard.normalized("   "))
        assertEquals("abc", SearchKeywordGuard.normalized("  abc  "))
    }

    @Test fun blankQueryCases() {
        assertTrue(SearchKeywordGuard.isBlankQuery(null))
        assertTrue(SearchKeywordGuard.isBlankQuery(""))
        assertTrue(SearchKeywordGuard.isBlankQuery("   "))
        assertFalse(SearchKeywordGuard.isBlankQuery(" x "))
        assertFalse(SearchKeywordGuard.isBlankQuery("abc"))
    }

    @Test fun clearedOnLockVaultOnly() {
        assertEquals("", SearchKeywordGuard.clearedOnLock("vault", false, "secret"))
        assertEquals("", SearchKeywordGuard.clearedOnLock("vault", false, null))
        assertEquals("secret", SearchKeywordGuard.clearedOnLock("vault", true, "  secret  "))
        assertEquals("abc", SearchKeywordGuard.clearedOnLock("local", false, "  abc "))
        assertEquals("", SearchKeywordGuard.clearedOnLock("local", false, "   "))
        assertEquals("x", SearchKeywordGuard.clearedOnLock("local", true, "x"))
    }

    @Test fun clearedAlwaysEmpty() {
        assertEquals("", SearchKeywordGuard.cleared())
    }

    @Test fun vaultSearchMatchesGuardNormalization() {
        assertEquals(VaultSearch.normalizeKeyword("  ab "), SearchKeywordGuard.normalized("  ab "))
        assertEquals("", VaultSearch.normalizeKeyword("   "))
        assertTrue(SearchKeywordGuard.isBlankQuery("   "))
    }
}
