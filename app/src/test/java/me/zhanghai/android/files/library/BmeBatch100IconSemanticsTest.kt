package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BmeBatch100IconSemanticsTest {

    @Test fun kindForKnownActions() {
        assertEquals(IconSemantics.IconKind.BOOKMARK_LIST, IconSemantics.kindFor("bookmarkList"))
        assertEquals(IconSemantics.IconKind.BOOKMARK_ADD, IconSemantics.kindFor("bookmarkAdd"))
        assertEquals(IconSemantics.IconKind.BOOKMARK_TOGGLE_ON, IconSemantics.kindFor("bookmarkToggleOn"))
        assertEquals(IconSemantics.IconKind.BOOKMARK_TOGGLE_OFF, IconSemantics.kindFor("bookmarkToggleOff"))
        assertEquals(IconSemantics.IconKind.ADD_TO_GROUP, IconSemantics.kindFor("addToGroup"))
        assertEquals(IconSemantics.IconKind.READ_DONE, IconSemantics.kindFor("readDone"))
        assertEquals(IconSemantics.IconKind.READ_PENDING, IconSemantics.kindFor("readPending"))
        assertEquals(IconSemantics.IconKind.FAVORITE_ON, IconSemantics.kindFor("favoriteOn"))
        assertEquals(IconSemantics.IconKind.FAVORITE_OFF, IconSemantics.kindFor("favoriteOff"))
        assertEquals(IconSemantics.IconKind.NOTE_EDIT, IconSemantics.kindFor("noteEdit"))
        assertEquals(IconSemantics.IconKind.TAG_EDIT, IconSemantics.kindFor("tagEdit"))
        assertEquals(IconSemantics.IconKind.RENAME_EDIT, IconSemantics.kindFor("renameEdit"))
        assertEquals(IconSemantics.IconKind.VAULT_LIBRARY_ENTRY, IconSemantics.kindFor("vaultLibraryEntry"))
        assertEquals(IconSemantics.IconKind.LOCK_NOW, IconSemantics.kindFor("lockNow"))
    }

    @Test fun kindForUnknownIsNull() {
        assertNull(IconSemantics.kindFor(""))
        assertNull(IconSemantics.kindFor("unknownAction"))
        assertNull(IconSemantics.kindFor("BookmarkList"))
    }

    @Test fun stateLabels() {
        assertEquals("取消收藏", IconSemantics.favoriteLabel(true))
        assertEquals("收藏", IconSemantics.favoriteLabel(false))
        assertEquals("标记未读", IconSemantics.readToggleLabel(true))
        assertEquals("标记已读完", IconSemantics.readToggleLabel(false))
        assertEquals("编辑备注", IconSemantics.noteLabel(true))
        assertEquals("添加备注", IconSemantics.noteLabel(false))
    }
}
