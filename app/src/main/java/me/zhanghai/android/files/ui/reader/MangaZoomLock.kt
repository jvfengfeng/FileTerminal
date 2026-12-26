package me.zhanghai.android.files.ui.reader

/** 漫画双击缩放与「锁定缩放比例」的纯逻辑：
 *  双击在 1.0 与双击倍率之间切换；倍率钳制到 [MIN_SCALE, MAX_SCALE]。
 *  锁定开启时，翻页保持当前缩放比例（新页以同一倍率显示，并由调用方恢复同一偏移）；关闭时翻页回 1.0。
 *  档位由调用方持久化（manga_prefs 的 zoom_lock 开关，键见 PREF_KEY_ZOOM_LOCK）。 */
object MangaZoomLock {
    const val MIN_SCALE = 1.0f
    const val MAX_SCALE = 4.0f
    const val DOUBLE_TAP_SCALE = 2.0f
    const val PREF_KEY_ZOOM_LOCK = "zoom_lock"

    /** 把任意倍率钳到合法范围；非有限数回退 MIN_SCALE。 */
    fun clamp(scale: Float): Float =
        if (!scale.isFinite()) MIN_SCALE else scale.coerceIn(MIN_SCALE, MAX_SCALE)

    /** 双击切换：当前已放大（>1.0）则回到 1.0，否则放大到双击倍率。 */
    fun toggleOnDoubleTap(currentScale: Float): Float {
        val s = clamp(currentScale)
        return if (s > MIN_SCALE + 0.001f) MIN_SCALE else clamp(DOUBLE_TAP_SCALE)
    }

    /** 翻页后的初始倍率：锁定开启保持当前倍率（钳制后），关闭回到 1.0。 */
    fun scaleOnPageChange(currentScale: Float, lockEnabled: Boolean): Float =
        if (lockEnabled) clamp(currentScale) else MIN_SCALE

    fun isZoomed(scale: Float): Boolean = clamp(scale) > MIN_SCALE + 0.001f
}
