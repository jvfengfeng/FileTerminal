package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch104BackLevelTest {

    @Test fun vaultSearchBeatsSelectionAndParent() {
        assertEquals(BackLevel.VaultAction.CLEAR_SEARCH, BackLevel.vaultAction(true, true, true))
        assertEquals(BackLevel.VaultAction.CLEAR_SEARCH, BackLevel.vaultAction(true, false, false))
    }

    @Test fun vaultSelectionBeatsParent() {
        assertEquals(BackLevel.VaultAction.EXIT_SELECTION, BackLevel.vaultAction(false, true, true))
        assertEquals(BackLevel.VaultAction.EXIT_SELECTION, BackLevel.vaultAction(false, true, false))
    }

    @Test fun vaultParentThenExit() {
        assertEquals(BackLevel.VaultAction.GO_PARENT, BackLevel.vaultAction(false, false, true))
        assertEquals(BackLevel.VaultAction.EXIT, BackLevel.vaultAction(false, false, false))
    }

    @Test fun overviewMultiBeatsQuery() {
        assertEquals(BackLevel.OverviewAction.EXIT_MULTISELECT, BackLevel.overviewAction(true, true))
        assertEquals(BackLevel.OverviewAction.EXIT_MULTISELECT, BackLevel.overviewAction(true, false))
        assertEquals(BackLevel.OverviewAction.CLEAR_QUERY, BackLevel.overviewAction(false, true))
        assertEquals(BackLevel.OverviewAction.NONE, BackLevel.overviewAction(false, false))
    }

    @Test fun libraryOrder() {
        assertEquals(BackLevel.LibraryAction.CLOSE_GLOBAL_SEARCH, BackLevel.libraryAction(true, true, true))
        assertEquals(BackLevel.LibraryAction.EXIT_SMART, BackLevel.libraryAction(false, true, true))
        assertEquals(BackLevel.LibraryAction.EXIT_GROUP, BackLevel.libraryAction(false, false, true))
        assertEquals(BackLevel.LibraryAction.EXIT, BackLevel.libraryAction(false, false, false))
    }
}
