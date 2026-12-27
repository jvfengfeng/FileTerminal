package me.zhanghai.android.files.library

/** 图标语义纯逻辑：把「同一功能跨界面同一图标、已读/收藏/书签状态区分」收成可测口径。 */
object IconSemantics {
    enum class IconKind { BOOKMARK_LIST, BOOKMARK_ADD, BOOKMARK_TOGGLE_ON, BOOKMARK_TOGGLE_OFF, ADD_TO_GROUP, READ_DONE, READ_PENDING, FAVORITE_ON, FAVORITE_OFF, NOTE_EDIT, TAG_EDIT, RENAME_EDIT, VAULT_LIBRARY_ENTRY, LOCK_NOW }

    fun kindFor(action: String): IconKind? = when (action) {
        "bookmarkList" -> IconKind.BOOKMARK_LIST
        "bookmarkAdd" -> IconKind.BOOKMARK_ADD
        "bookmarkToggleOn" -> IconKind.BOOKMARK_TOGGLE_ON
        "bookmarkToggleOff" -> IconKind.BOOKMARK_TOGGLE_OFF
        "addToGroup" -> IconKind.ADD_TO_GROUP
        "readDone" -> IconKind.READ_DONE
        "readPending" -> IconKind.READ_PENDING
        "favoriteOn" -> IconKind.FAVORITE_ON
        "favoriteOff" -> IconKind.FAVORITE_OFF
        "noteEdit" -> IconKind.NOTE_EDIT
        "tagEdit" -> IconKind.TAG_EDIT
        "renameEdit" -> IconKind.RENAME_EDIT
        "vaultLibraryEntry" -> IconKind.VAULT_LIBRARY_ENTRY
        "lockNow" -> IconKind.LOCK_NOW
        else -> null
    }

    /** 收藏状态文案：与图标实心/空心同步，避免仅靠星形区分。 */
    fun favoriteLabel(favorite: Boolean): String = if (favorite) "取消收藏" else "收藏"

    /** 已读切换文案：已读完时动作是「标记未读」。 */
    fun readToggleLabel(finished: Boolean): String = if (finished) "标记未读" else "标记已读完"

    /** 备注编辑文案：已有备注时为「编辑备注」，否则「添加备注」。 */
    fun noteLabel(hasNote: Boolean): String = if (hasNote) "编辑备注" else "添加备注"
}
