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

    // 第360批：缩放后平移上限纯逻辑。以内容中心为原点，放大 scale 倍时可平移半个溢出宽高（viewport*(scale-1)/2），
    // scale 未放大恒 0（回正中防残留偏移）；倍率非有限先钳制回 MIN_SCALE 即上限 0；viewport 非正回 0。
    fun maxPanPx(viewportPx: Int, scale: Float): Float {
        if (viewportPx <= 0) return 0f
        val s = clamp(scale)
        if (s <= MIN_SCALE) return 0f
        return viewportPx.toFloat() * (s - MIN_SCALE) / 2f
    }

    // 第360批：平移累加后钳制纯逻辑。当前偏移或增量非有限按 0 承接（防 NaN 经 graphicsLayer 污染整页），
    // 上限非有限或负数按 0；结果落在正负上限内，返回 Pair(x, y)。
    fun clampPanOffset(currentX: Float, currentY: Float, deltaX: Float, deltaY: Float, maxX: Float, maxY: Float): Pair<Float, Float> {
        val limitX = if (maxX.isFinite() && maxX > 0f) maxX else 0f
        val limitY = if (maxY.isFinite() && maxY > 0f) maxY else 0f
        val baseX = if (currentX.isFinite()) currentX else 0f
        val baseY = if (currentY.isFinite()) currentY else 0f
        val stepX = if (deltaX.isFinite()) deltaX else 0f
        val stepY = if (deltaY.isFinite()) deltaY else 0f
        return Pair((baseX + stepX).coerceIn(-limitX, limitX), (baseY + stepY).coerceIn(-limitY, limitY))
    }

    // 第360批：缩放倍率短提示文案纯逻辑。钳制后倍率乘 100 四舍五入拼百分号，
    // 顶端 4.0 显 400% 不再无声钳制，回 1.0 显 100% 与中心短暂提示同源；只回文案不判显隐。
    fun scaleHintText(scale: Float): String {
        val percent = (clamp(scale) * 100f + 0.5f).toInt()
        return percent.toString() + "%"
    }
}
