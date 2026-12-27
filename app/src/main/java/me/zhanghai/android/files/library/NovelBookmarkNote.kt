package me.zhanghai.android.files.library

/** 小说书签备注的纯逻辑。
 *  存储口径沿用漫画/PDF/视频书签备注（MangaBookmarkNote 等）与条目备注（EntryNotes）：trim 后至多 200 字，空规范化结果=清除备注。
 *  保险箱小说的既有摘录在落盘时只写 excerptEnc 密文、内存上锁清空；本批备注沿用同一条「密文落盘」口径而不新增明文落盘：
 *  保险箱条目（v: key）备注写盘只写 noteEnc 密文（VaultMetadataCiphers.seal）、内存上锁清空、解锁只经既有 open 解密恢复；
 *  无密文可用时不写明文（与摘录的「无密文不写明文」一致）。本地条目备注正常明文落盘（note 可选字段，旧文件无此字段为空）。
 *  导出清单口径不变（保险箱不导出摘录/备注明文）。纯内存判定，不解密、不落盘。 */
object NovelBookmarkNote {
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    /** 是否允许对该条目设置小说书签备注：本地走明文 note；保险箱走 noteEnc 密文（见上方注释），均允许编辑。 */
    fun canEdit(key: String): Boolean = true

    /** 保险箱条目备注是否走密文落盘（noteEnc），本地条目走明文 note。 */
    fun usesEncryptedStorage(key: String): Boolean = isVaultKey(key)

    fun normalize(raw: String?): String = EntryNotes.normalize(raw)

    fun isClear(normed: String?): Boolean = normed.isNullOrEmpty()

    /** 规范化后是否与当前备注不同（变更判定口径同漫画/PDF/视频书签备注：先规范化截断再比较）。 */
    fun wouldChange(currentNote: String, targetRaw: String?): Boolean =
        EntryNotes.normalize(currentNote) != normalize(targetRaw)

    /** 列表显示摘要：规范化后截断到 SUMMARY_CHARS；空备注返回空串不显示。 */
    fun summary(note: String): String = EntryNotes.summary(note)
}
