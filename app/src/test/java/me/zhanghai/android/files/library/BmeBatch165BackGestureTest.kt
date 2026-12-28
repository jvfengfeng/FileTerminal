package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch165BackGestureTest {

    @Test fun vaultOrderSearchSelectionParentExit() {
        assertEquals(BackLevel.VaultAction.CLEAR_SEARCH, BackLevel.vaultAction(true, true, true))
        assertEquals(BackLevel.VaultAction.EXIT_SELECTION, BackLevel.vaultAction(false, true, true))
        assertEquals(BackLevel.VaultAction.GO_PARENT, BackLevel.vaultAction(false, false, true))
        assertEquals(BackLevel.VaultAction.EXIT, BackLevel.vaultAction(false, false, false))
    }

    @Test fun libraryOverviewAndTopOrder() {
        assertEquals(BackLevel.OverviewAction.EXIT_MULTISELECT, BackLevel.overviewAction(true, true))
        assertEquals(BackLevel.OverviewAction.CLEAR_QUERY, BackLevel.overviewAction(false, true))
        assertEquals(BackLevel.OverviewAction.NONE, BackLevel.overviewAction(false, false))
        assertEquals(BackLevel.LibraryAction.CLOSE_GLOBAL_SEARCH, BackLevel.libraryAction(true, true, true))
        assertEquals(BackLevel.LibraryAction.EXIT_SMART, BackLevel.libraryAction(false, true, true))
        assertEquals(BackLevel.LibraryAction.EXIT_GROUP, BackLevel.libraryAction(false, false, true))
        assertEquals(BackLevel.LibraryAction.EXIT, BackLevel.libraryAction(false, false, false))
    }

    @Test fun drawerOpenFirstElseFallthrough() {
        assertEquals(BackLevel.DrawerAction.CLOSE_DRAWER, BackLevel.drawerAction(true))
        assertEquals(BackLevel.DrawerAction.FALLTHROUGH, BackLevel.drawerAction(false))
    }

    @Test fun playerHideControlsBeforeExit() {
        assertEquals(BackLevel.PlayerAction.HIDE_CONTROLS, BackLevel.playerAction(true, false))
        assertEquals(BackLevel.PlayerAction.EXIT, BackLevel.playerAction(true, true)) // 画中画无控制栏直接退
        assertEquals(BackLevel.PlayerAction.EXIT, BackLevel.playerAction(false, false))
        assertEquals(BackLevel.PlayerAction.EXIT, BackLevel.playerAction(false, true))
    }

    @Test fun readerHideBarsBeforeExit() {
        assertEquals(BackLevel.ReaderAction.HIDE_BARS, BackLevel.readerAction(false, true))
        assertEquals(BackLevel.ReaderAction.EXIT, BackLevel.readerAction(true, true)) // 面板开着先关面板由调用方前分支处理
        assertEquals(BackLevel.ReaderAction.EXIT, BackLevel.readerAction(false, false)) // 已沉浸直接退
        assertEquals(BackLevel.ReaderAction.EXIT, BackLevel.readerAction(true, false))
        assertTrue(BackLevel.readerAction(false, true) != BackLevel.readerAction(false, false))
    }
}
