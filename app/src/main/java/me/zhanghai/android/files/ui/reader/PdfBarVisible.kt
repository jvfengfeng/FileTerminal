package me.zhanghai.android.files.ui.reader

/** PDF 页码信息栏显示开关纯逻辑：缺键默认开，next 取反，label「页码栏显示开/关」。
 * 关闭口径（调用方）：顶栏页码文案（当前/总数 · 剩余/完成率 · 预计时长整串，随页码一并隐藏）与底部页码滑杆栏均不渲染；
 * 顶栏标题与设置齿轮、页面滑动/缩放、书签/大纲入口保留，恢复方式为打开顶栏设置对话框重新开启本开关（页面无点击临时唤出）。
 * 档位由调用方持久化到 pdf_prefs 新可选键 bar_visible。 */
object PdfBarVisible {
    const val PREF_KEY = "bar_visible"
    const val DEFAULT_ENABLED = true
    fun restore(hasValue: Boolean, stored: Boolean): Boolean = if (hasValue) stored else DEFAULT_ENABLED
    fun next(enabled: Boolean): Boolean = !enabled
    fun shouldShow(enabled: Boolean): Boolean = enabled
    fun label(enabled: Boolean): String = if (enabled) "页码栏开" else "页码栏关"
}
