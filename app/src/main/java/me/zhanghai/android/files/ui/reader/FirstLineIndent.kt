package me.zhanghai.android.files.ui.reader

/** 小说首行缩进开关纯逻辑：开时每段首行缩进两个全角空格（中文排版惯例）；关时不缩进。
 *  只作用于正文段落的首行，不改段文本本身、章节标题不缩进；开关存 reader_prefs 的 first_line_indent 键。 */
object FirstLineIndent {
    const val PREF_KEY = "first_line_indent"
    val PREFIX = "　　"

    fun restore(hasValue: Boolean, stored: Boolean): Boolean = hasValue && stored

    fun label(enabled: Boolean): String = if (enabled) "开" else "关"

    fun next(enabled: Boolean): Boolean = !enabled

    /** 给段落文本加上首行缩进：空段/纯空白段不加；已缩进不重复加。 */
    fun applyText(paragraph: String, enabled: Boolean): String {
        if (!enabled) return paragraph
        if (paragraph.isBlank()) return paragraph
        if (paragraph.startsWith(PREFIX)) return paragraph
        return PREFIX + paragraph
    }
}
