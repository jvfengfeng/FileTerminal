package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch317MediaScanStaleTest {

    @Test fun localGateWhenStorageUnmounted() {
        assertTrue(StaleLibraryItems.shouldCheckLocal(true))
        assertFalse(StaleLibraryItems.shouldCheckLocal(false))
    }

    @Test fun unmountedSkipsLocalKeepsVault() {
        val keys = listOf("f:/gone.mp4", "f:/ok.mp4", "v:n1", "v:n2")
        val d = StaleLibraryItems.detect(keys, vaultUnlocked = true,
            localExists = { it == "/ok.mp4" },
            vaultNodeExists = { it == "n1" },
            localStorageMounted = false)
        assertEquals(listOf("v:n2"), d.staleKeys)
        assertEquals(0, d.checkedLocalCount)
        assertEquals(2, d.checkedVaultCount)
        assertTrue(d.hasStale)
    }

    @Test fun mountedSameAsLegacy() {
        val keys = listOf("f:/gone.mp4", "f:/ok.mp4", "v:n1", "v:n2")
        val d = StaleLibraryItems.detect(keys, vaultUnlocked = true,
            localExists = { it == "/ok.mp4" },
            vaultNodeExists = { it == "n1" },
            localStorageMounted = true)
        assertEquals(listOf("f:/gone.mp4", "v:n2"), d.staleKeys)
        assertEquals(2, d.checkedLocalCount)
        assertEquals(2, d.checkedVaultCount)
    }

    @Test fun unmountedInScopeNoLocalStale() {
        val items = listOf(
            MediaItem("f:/gone.txt", "novel", "gone", 0L),
            MediaItem("f:/ok.txt", "novel", "ok", 0L)
        )
        val r = StaleLibraryItems.detectInScope(items, MediaLibrary.SCOPE_LOCAL, true,
            { it == "/ok.txt" }, { true }, localStorageMounted = false)
        assertEquals(0, r.stale.size)
        assertEquals(0, r.checkedLocalCount)
        assertEquals(0, r.checkedVaultCount)
    }

    @Test fun childLoopStopGate() {
        assertTrue(MediaScanDedupRules.shouldStopChildLoop(true, 0, 500))
        assertTrue(MediaScanDedupRules.shouldStopChildLoop(false, 500, 500))
        assertTrue(MediaScanDedupRules.shouldStopChildLoop(false, 501, 500))
        assertFalse(MediaScanDedupRules.shouldStopChildLoop(false, 499, 500))
        assertFalse(MediaScanDedupRules.shouldStopChildLoop(false, 0, 500))
        assertTrue(MediaScanDedupRules.shouldStopChildLoop(false, 0, 0))
    }

    @Test fun vaultKeyGateUnaffectedByStorage() {
        assertTrue(StaleLibraryItems.shouldCheckVaultKey("v:n1", true))
        assertFalse(StaleLibraryItems.shouldCheckVaultKey("v:n1", false))
        assertFalse(StaleLibraryItems.shouldCheckVaultKey("f:/x", true))
    }
}
