package me.zhanghai.android.files.ui.reader

/** 漫画底栏字号档位纯逻辑：小/中/大三档 sp（12/14/16），默认中档 14sp 与旧版底栏 labelLarge 量级一致。
 * 仅同步缩放底栏中央文案（当前/总数 · 剩余/完成率 · 预计时长整串），设置面板行、滑杆与翻页按钮不受影响。
 * 档位由调用方持久化到 manga_prefs 新可选键 bar_font_size，非法回退默认档，step 钳制不回绕。 */
object MangaBarFontSize {
    const val PREF_KEY = "bar_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(12, 14, 16)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
