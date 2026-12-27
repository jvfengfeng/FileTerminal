package me.zhanghai.android.files.ui.reader

/** 小说翻章提示开关纯逻辑：手动/自动翻章后显示「第 N 章 章名」短提示（经阅读器既有 hintText
 *  短提示通道，不新增 Toast）。缺键默认开（保持新装即有反馈口径，与 SubtitleToggle 同型），
 *  有存量按值恢复；next 取反、label 为「翻章提示开/关」。
 *  保险箱小说只显示「第 N 章」不显示章名明文（章名为保险箱内书籍元数据，见 messageOf 口径）；
 *  本地小说显示章名（空章名只显示章号）。键 chapter_toast 存 reader_prefs（可选新键，旧数据默认开），
 *  纯内存计算，不影响翻章、进度与自动滚动。 */
object ChapterToast {
    const val PREF_KEY = "chapter_toast"
    const val LABEL_ON = "翻章提示开"
    const val LABEL_OFF = "翻章提示关"
    const val DEFAULT_ENABLED = true

    fun restore(hasValue: Boolean, stored: Boolean): Boolean = if (!hasValue) DEFAULT_ENABLED else stored

    fun next(enabled: Boolean): Boolean = !enabled

    fun label(enabled: Boolean): String = if (enabled) LABEL_ON else LABEL_OFF

    /** 是否显示提示：开关开才显示。 */
    fun shouldShow(enabled: Boolean): Boolean = enabled

    /** 提示文案：本地「第 N 章 章名」（章名空时只章号）；保险箱只「第 N 章」，绝不拼入章名明文。 */
    fun messageOf(chapterIndex: Int, chapterTitle: String, isVault: Boolean): String {
        val no = chapterIndex.coerceAtLeast(0) + 1
        return if (isVault || chapterTitle.isBlank()) "第 $no 章" else "第 $no 章 $chapterTitle"
    }
}
