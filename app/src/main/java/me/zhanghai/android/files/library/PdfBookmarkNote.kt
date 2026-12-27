package me.zhanghai.android.files.library

/** PDF 书签备注的纯逻辑。
 *  存储口径沿用漫画书签备注（MangaBookmarkNote）、视频书签备注（VideoBookmarkNote）与条目备注（EntryNotes）：trim 后至多 200 字，空规范化结果=清除备注。
 *  保险箱 PDF 的备注绝不新增明文落盘：既有 PDF 书签只存页码/总页数/时间数字、落盘不含备注字段；
 *  故保险箱条目（v: key）禁用 PDF 书签备注（与批量备注、视频/漫画书签备注的跳过口径一致，不落盘）；
 *  调用方在保险箱阅读时不显示备注编辑入口。本地 PDF 备注经 MediaLibrary 落盘（note 可选字段，旧文件无此字段为空）。
 *  纯内存判定，不解密、不落盘。 */
object PdfBookmarkNote {
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    /** 是否允许对该条目设置 PDF 书签备注：保险箱条目禁用，本地条目允许。 */
    fun canEdit(key: String): Boolean = !isVaultKey(key)

    fun normalize(raw: String?): String = EntryNotes.normalize(raw)

    fun isClear(normed: String?): Boolean = normed.isNullOrEmpty()

    /** 规范化后是否与当前备注不同（变更判定口径同漫画/视频书签备注：先规范化截断再比较）。 */
    fun wouldChange(currentNote: String, targetRaw: String?): Boolean =
        EntryNotes.normalize(currentNote) != normalize(targetRaw)

    /** 列表显示摘要：规范化后截断到 SUMMARY_CHARS；空备注返回空串不显示。 */
    fun summary(note: String): String = EntryNotes.summary(note)
}
