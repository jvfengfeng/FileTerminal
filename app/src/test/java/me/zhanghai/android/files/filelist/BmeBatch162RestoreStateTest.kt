package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch162RestoreStateTest {

    @Test fun restoreVaultSelectionPrunesDeadIds() {
        val restored = RestoreStateRules.restoreVaultSelection(setOf("a", "b", "gone"), setOf("a", "b", "c"))
        assertEquals(setOf("a", "b"), restored.first)
        assertTrue(restored.second)
        val emptied = RestoreStateRules.restoreVaultSelection(setOf("gone"), setOf("a"))
        assertEquals(emptySet<String>(), emptied.first)
        assertFalse(emptied.second)
        val none = RestoreStateRules.restoreVaultSelection(emptySet(), setOf("a"))
        assertEquals(emptySet<String>(), none.first)
        assertFalse(none.second)
    }

    @Test fun restoreVaultDirIdFallsBackToRoot() {
        assertEquals(null, RestoreStateRules.restoreVaultDirId("deadDir", setOf("liveDir")))
        assertEquals("liveDir", RestoreStateRules.restoreVaultDirId("liveDir", setOf("liveDir")))
        assertEquals(null, RestoreStateRules.restoreVaultDirId(null, setOf("liveDir")))
        assertEquals(null, RestoreStateRules.restoreVaultDirId("liveDir", emptySet()))
    }

    @Test fun resolveInitialPathCases() {
        val def = "/sdcard/Download"
        assertEquals(def, RestoreStateRules.resolveInitialPath(null, def, true))
        assertEquals(def, RestoreStateRules.resolveInitialPath("", def, true))
        assertEquals(def, RestoreStateRules.resolveInitialPath("/sdcard/old", def, false))
        assertEquals("/sdcard/old", RestoreStateRules.resolveInitialPath("/sdcard/old", def, true))
    }

    @Test fun staleZipTmpMatching() {
        assertTrue(RestoreStateRules.isStaleZipTmpName("a.zip.tmp67.12345", "a.zip"))
        assertTrue(RestoreStateRules.isStaleZipTmpName("a.zip.tmp67.0", "a.zip"))
        assertFalse(RestoreStateRules.isStaleZipTmpName("a.zip.tmp67.abc", "a.zip"))
        assertFalse(RestoreStateRules.isStaleZipTmpName("a.zip.tmp67.", "a.zip"))
        assertFalse(RestoreStateRules.isStaleZipTmpName("a.zip", "a.zip"))
        assertFalse(RestoreStateRules.isStaleZipTmpName("b.zip.tmp67.123", "a.zip"))
        assertFalse(RestoreStateRules.isStaleZipTmpName("a.zip.tmp67.12a", "a.zip"))
    }

    @Test fun restoredSearchQueryByExpanded() {
        assertEquals("abc", RestoreStateRules.restoredSearchQuery(true, "abc"))
        assertEquals("", RestoreStateRules.restoredSearchQuery(false, "abc"))
        assertEquals("", RestoreStateRules.restoredSearchQuery(true, ""))
    }
}