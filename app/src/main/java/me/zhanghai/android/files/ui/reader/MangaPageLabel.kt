package me.zhanghai.android.files.ui.reader

/** 漫画底栏页码显示开关纯逻辑：缺键默认开，next 取反，label「页码显示开/关」。关闭口径（调用方）：底栏中央不显示「当前/总数 · 剩余/完成率 · 预计时长」整行文字，进度滑杆与上下页按钮、点页码跳转手势均保留（关时无文字可点，跳页改由滑杆拖动）。开启恢复原拼接文案。
 * 档位由调用方持久化到 manga_prefs 新可选键 page_label。 */
object MangaPageLabel {
    const val PREF_KEY = "page_label"
    const val DEFAULT_ENABLED = true
    fun restore(hasValue: Boolean, stored: Boolean): Boolean = if (hasValue) stored else DEFAULT_ENABLED
    fun next(enabled: Boolean): Boolean = !enabled
    fun shouldShow(enabled: Boolean): Boolean = enabled
    fun label(enabled: Boolean): String = if (enabled) "页码显示开" else "页码显示关"
}
