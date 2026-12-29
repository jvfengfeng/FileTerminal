package me.zhanghai.android.files.reader

/**
 * 第125批：小说分章纯逻辑守卫（无 Android 依赖，供 TxtBook 分章与单测共用）。
 * 只收紧“像章节标题但其实是正文/注释”的行：以括号注释开头的行（如“（第一章…）”说明行、引用行）
 * 不是章节标题起始——真正的章节标题行不会以左括号打头。此前正则 ^[ \t\u3000]* 允许行首空白后直接命中，
 * 正文里的括号说明行会被误切成一章；收紧后这类行留在正文内，不再产生空/误分章。
 */
object ChapterSplitGuard {
    /** 行（已 trim 两端空白视角）是否疑似括号注释/引用行：首字符为左括号。 */
    fun isParenthesizedLine(rawLine: String): Boolean {
        val t = rawLine.trim()
        return t.startsWith('(') || t.startsWith('（') || t.startsWith('【')
    }

    /**
     * 章节标题行判定：非括号注释行、长度在可读标题范围内（与 TxtBook 既有 <=40 口径一致）。
     * 调用方先以正则命中候选行，再经本守卫过滤括号行，顺序不变。
     */
    /** 第203批：正文句行判定：以句末标点收尾或含句号者视为正文句（章节标题不以句号/逗号收尾），防正文句行误切成章。 */
    fun isProseSentenceLine(rawLine: String): Boolean {
        val t = rawLine.trim()
        if (t.isEmpty()) return false
        if (t.contains('。')) return true
        val last = t[t.length - 1]
        return last == '！' || last == '？' || last == '；' || last == '，' || last == '、' || last == '…' || last == '.'
    }

    fun isChapterHeadingLine(rawLine: String, maxLength: Int = 40): Boolean {
        val t = rawLine.trim()
        return t.isNotEmpty() && t.length <= maxLength && !isParenthesizedLine(t) && !isProseSentenceLine(t)
    }
}
