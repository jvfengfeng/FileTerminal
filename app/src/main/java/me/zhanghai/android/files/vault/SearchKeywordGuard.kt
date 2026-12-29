package me.zhanghai.android.files.vault

/** 第123批：搜索词隐私清理纯逻辑（三处搜索入口共用口径，不落盘）。
 *  规范化走既有 trim 口径；空/纯空格视为无查询（界面显示空状态文案、不触发搜索）；锁定或页面销毁时返回清空后的空串，
 *  调用方以返回结果覆盖状态变量，杜绝经 rememberSaveable/系统保存的 Bundle 把保险箱内搜索词带出锁定态。
 *  无历史存储：全仓无搜索历史/建议表，本批不新增强制记忆，只收紧内存态清零口径。 */
object SearchKeywordGuard {
    /** 第195批：查询字符上限（与文件名上限同值 255）。超长粘贴在此截断，避免遍历逐文件名 contains 放大与界面排版开销。 */
    const val MAX_QUERY_CHARS: Int = 255

    /** 归一：null 与纯空格归空串，两端空白去除（与 VaultSearch.normalizeKeyword / NoteSearch 口径一致）。 */
    fun normalized(raw: String?): String = (raw ?: "").trim()

    /** 第195批：搜索查询完整归一（trim、全角转半角、截断至 MAX_QUERY_CHARS）。
     *  全角转半角覆盖全角字母数字符号与全角空格（U+FF01 至 U+FF5E 减 0xFEE0，全角空格转半角空格），
     *  与 DuplicateDetection 的全半角口径同源（仅 ASCII 可见区）；其余字符原样保留。
     *  截断在全角转换后按字符计，恰 255 不截、超长按 255 截断（不按字节，界面与遍历口径一致）。 */
    fun normalizeQuery(raw: String?): String {
        val trimmedText = (raw ?: "").trim()
        val folded = StringBuilder(trimmedText.length)
        for (ch in trimmedText) {
            folded.append(toHalfWidth(ch))
        }
        val text = folded.toString().trim()
        return if (text.length > MAX_QUERY_CHARS) text.substring(0, MAX_QUERY_CHARS) else text
    }

    private fun toHalfWidth(ch: Char): Char {
        val code = ch.code
        return when {
            code == 0x3000 -> ' '
            code in 0xFF01..0xFF5E -> (code - 0xFEE0).toChar()
            else -> ch
        }
    }

    /** 是否为空查询：归一后为空即无词（纯空格不触发搜索、不显示搜不到文案）。 */
    fun isBlankQuery(raw: String?): Boolean = normalized(raw).isEmpty()

    /** 锁定清理后的状态值：保险箱作用域且未解锁恒返回空串；本地作用域或已解锁原样返回归一结果。 */
    fun clearedOnLock(scope: String, unlocked: Boolean, current: String?): String =
        if (scope == "vault" && !unlocked) "" else normalizeQuery(current)

    /** 页面销毁清理：恒返回空串（退出搜索/收起搜索框/返回上级时调用，搜索词不外带）。 */
    fun cleared(): String = ""
}
