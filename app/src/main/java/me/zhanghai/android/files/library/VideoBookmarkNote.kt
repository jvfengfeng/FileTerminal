package me.zhanghai.android.files.library

/** 视频时间点书签备注的纯逻辑。
 *  存储口径（沿用条目备注 EntryNotes 与批量备注 BatchNote 的既有口径）：trim 后至多 200 字，空规范化结果=清除备注。
 *  保险箱视频的备注绝不新增明文落盘：既有视频书签只存时间数值、落盘不含任何备注字段；
 *  故保险箱条目（v: key）禁用视频书签备注（与批量备注对保险箱条目的跳过口径一致，不计数、不写盘）；
 *  调用方在保险箱播放时不显示备注编辑入口。本地视频备注正常经 MediaLibrary 落盘（note 可选字段，旧文件无此字段为空）。
 *  纯内存判定，不解密、不落盘。 */
object VideoBookmarkNote {
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    /** 是否允许对该条目设置视频书签备注：保险箱条目禁用，本地条目允许。 */
    fun canEdit(key: String): Boolean = !isVaultKey(key)

    fun normalize(raw: String?): String = EntryNotes.normalize(raw)

    fun isClear(normed: String?): Boolean = normed.isNullOrEmpty()

    /** 规范化后是否与当前备注不同（变更判定口径同 BatchNote：先规范化截断再比较）。 */
    fun wouldChange(currentNote: String, targetRaw: String?): Boolean =
        EntryNotes.normalize(currentNote) != normalize(targetRaw)

    /** 列表显示摘要：规范化后截断到 SUMMARY_CHARS；空备注返回空串不显示。 */
    fun summary(note: String): String = EntryNotes.summary(note)
}
