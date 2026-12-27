package me.zhanghai.android.files.ui.reader

/** 漫画底栏显示开关纯逻辑：缺键默认开，next 取反，label「底栏显示开/关」。
 * 关闭口径（调用方）：底部栏（进度滑杆 + 上下页按钮 + 页码/剩余/预计时长整行）不渲染；顶栏（含阅读设置齿轮）与页面点击 toggleBars 保留，
 * 恢复方式为点页面唤出顶栏后打开设置面板重新开启本开关（设置面板入口保留）。与 barsVisible 临时显隐正交：本开关关时点页面也不显示底栏。
 * 档位由调用方持久化到 manga_prefs 新可选键 bar_visible。 */
object MangaBarVisible {
    const val PREF_KEY = "bar_visible"
    const val DEFAULT_ENABLED = true
    fun restore(hasValue: Boolean, stored: Boolean): Boolean = if (hasValue) stored else DEFAULT_ENABLED
    fun next(enabled: Boolean): Boolean = !enabled
    fun shouldShow(enabled: Boolean): Boolean = enabled
    fun label(enabled: Boolean): String = if (enabled) "底栏显示开" else "底栏显示关"
}
