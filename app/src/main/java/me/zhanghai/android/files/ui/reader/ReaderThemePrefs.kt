package me.zhanghai.android.files.ui.reader

/** 小说阅读器背景/护眼主题的持久化纯逻辑：主题下标存 reader_prefs 的 "theme" 键
 *  （沿用既有键名，向后兼容），读取时把非法/越界存量钳到合法下标，避免选到不存在的主题。 */
object ReaderThemePrefs {
    const val PREF_THEME = "theme"
    const val DEFAULT_THEME = 0

    /** 主题总数以界面 READER_THEMES 为准；此处仅做与总数无关的钳制（负数回退默认）。 */
    fun normalizeIndex(raw: Int, themeCount: Int): Int {
        if (themeCount <= 0) return DEFAULT_THEME
        return raw.coerceIn(0, themeCount - 1)
    }

    fun restoreIndex(raw: Int, themeCount: Int): Int = normalizeIndex(raw, themeCount)

    fun isValidIndex(index: Int, themeCount: Int): Boolean =
        themeCount > 0 && index in 0 until themeCount

    // 第187批：是否为深色阅读主题（下标与界面 READER_THEMES 顺序一致：0 纸白 1 护眼 2 羊皮纸 3 夜间 4 纯黑，后三档为亮底前两档为暗底（3/4））
    fun isDarkTheme(index: Int): Boolean = index >= 3
}
