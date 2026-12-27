package me.zhanghai.android.files.library

/** 批量备注的纯逻辑：复用单条 EntryNotes 规范化口径（trim、至多 200 字），空规范化结果=清除备注。
 *  变更计数与 setFavorite/setRatingForKeys 一致：仅统计规范化后实际变化的条目。
 *  保险箱条目备注口径特殊（内存明文、落盘只写 noteEnc 密文，见 MediaLibrary.setNote）：
 *  批量仅作用于本地条目，保险箱条目在 MediaLibrary.setNoteForKeys 中跳过、不计数（见 isVaultKey 跳过口径）。 */
object BatchNote {
    fun normalize(raw: String?): String = EntryNotes.normalize(raw)

    fun isClear(normed: String?): Boolean = normed.isNullOrEmpty()

    fun wouldChange(currentNote: String, targetRaw: String?): Boolean =
        EntryNotes.normalize(currentNote) != normalize(targetRaw)

    /** 一批本地条目的实际变更数（保险箱条目由调用方先过滤，不计入）。 */
    fun changedCount(currentNotes: Collection<String>, targetRaw: String?): Int =
        currentNotes.count { wouldChange(it, targetRaw) }
}
