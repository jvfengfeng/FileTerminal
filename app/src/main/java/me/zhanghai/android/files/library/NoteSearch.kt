package me.zhanghai.android.files.library

import java.util.Locale

/** 媒体库备注搜索的纯逻辑：搜索同时匹配标题与备注（本地条目）；保险箱条目（key 以 v: 开头）
 *  备注只走密文口径、内存明文不参与匹配，恒只按标题口径（与既有 scope 隔离/脱敏一致）。
 *  关键词归一化与 MediaLibraryQuery.search 既有口径一致：trim、小写 Locale.ROOT、多词分词全命中；
 *  空关键词全匹配。纯内存判定，不解密、不落盘。 */
object NoteSearch {
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    fun tokensOf(query: String?): List<String> =
        query.orEmpty().trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }

    /** 单条是否命中：空关键词恒 true；每个词须在标题（保险箱条目仅标题）或本地备注中出现。 */
    fun matches(key: String, title: String, note: String, query: String?): Boolean =
        matchesTokens(key, title, note, tokensOf(query))

    /** 同 matches 但关键词分词由调用方预先算好（批量搜索时每条目都走 matches 会重复分词/转小写）。 */
    fun matchesTokens(key: String, title: String, note: String, tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        // 第488批：保险箱锁定占位标题（与 MediaLibrary.VAULT_LOCKED_TITLE 同值）不参与标题匹配——
        // 锁定态内存标题恒为此占位值，凭占位搜「保险箱」会把全部锁定条目列出且计数泄漏条目存在性，
        // 与 LibraryGlobalSearch 第143批占位口径同源；解锁回填真实标题后恢复命中。
        val titleUsable488 = !(isVaultKey(key) && title == VAULT_LOCKED_PLACEHOLDER)
        val titleLower = if (titleUsable488) title.lowercase(Locale.ROOT) else ""
        val noteLower = if (isVaultKey(key)) "" else note.lowercase(Locale.ROOT)
        return tokens.all { it in titleLower || it in noteLower }
    }

    const val VAULT_LOCKED_PLACEHOLDER: String = "保险箱文件"
}
