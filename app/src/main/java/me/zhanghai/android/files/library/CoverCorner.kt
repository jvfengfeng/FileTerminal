package me.zhanghai.android.files.library

/** 媒体库封面圆角档位纯逻辑：直角/小/中/大四档 dp（0/4/8/16），默认中档 8dp 与旧版固定口径一致。供双向统一套用：网格卡片封面走 MediaThumbnail(cornerRadius)，分组拼贴走外层容器 clip——两处同一档位同一半径，避免网格与拼贴圆角不一致。
 * 档位由调用方持久化到 library_ui 新可选键 cover_corner（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object CoverCorner {
    const val PREF_KEY = "cover_corner"
    val LABELS = listOf("直角", "小", "中", "大")
    val VALUES_DP = listOf(0, 4, 8, 16)
    const val DEFAULT_INDEX = 2
    val DEFAULT_DP: Int = VALUES_DP[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun dpOf(index: Int): Int = VALUES_DP[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
