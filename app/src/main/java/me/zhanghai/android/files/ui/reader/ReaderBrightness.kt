package me.zhanghai.android.files.ui.reader

/** 小说阅读屏幕亮度档位纯逻辑：跟随系统 / 低 / 中 / 高 / 最亮五档，默认跟随系统（保持旧版行为）。
 *  亮度值映射到 WindowManager.LayoutParams.screenBrightness：跟随系统=-1（系统默认），其余为 0~1。
 *  仅作用于当前阅读窗口，不改系统设置、不需权限；退出阅读器恢复跟随系统（-1）。
 *  档位由调用方持久化到 reader_prefs 的 brightness 键，非法存量回退跟随系统。 */
object ReaderBrightness {
    const val PREF_KEY = "brightness"
    const val INDEX_SYSTEM = 0
    val LABELS = listOf("跟随系统", "低", "中", "高", "最亮")
    val VALUES = listOf(-1f, 0.25f, 0.5f, 0.8f, 1.0f)
    const val DEFAULT_INDEX = INDEX_SYSTEM

    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX

    fun label(index: Int): String = LABELS[restoreIndex(index)]

    /** 窗口 screenBrightness 值：跟随系统为 -1（系统默认），其余档位为对应 0~1 值。 */
    fun valueOf(index: Int): Float = VALUES[restoreIndex(index)]

    fun isSystem(index: Int): Boolean = restoreIndex(index) == INDEX_SYSTEM

    fun next(index: Int): Int = (restoreIndex(index) + 1) % LABELS.size

    /** 退出阅读器恢复值：恒跟随系统（-1），不残留窗口亮度。 */
    fun exitValue(): Float = -1f
}
