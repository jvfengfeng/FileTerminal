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

    // 第560批：缩放提示行级读屏纯逻辑——居中短提示 Text 此前无 semantics，读屏模式用户捏合/双击后只听手势无倍率播报，操作后须切回才能知现倍率；
    // 此口径在百分比前加当前二字（与底栏页码同为当前值语境），空文案由调用方不渲染本函数不兜底；倍率钳制与 scaleHintText 同源。
    fun scaleHintA11yText560(scale: Float): String = "当前缩放 " + scaleHintText(scale)

    // 第560批：模式专属设置行适用门纯逻辑——双页中缝仅双页(mode=1)、条漫宽度/页间距仅条漫(mode=2)生效，
    // 无关模式下对应步进钮此前恒可点、改动存档却在当前模式永不生效，用户以为已改当前页排版；
    // 此口径当前模式不适用对应行时恒假（界面据此禁用两钮），适用模式同既有端点逻辑不变；mode 非法同样不适用防误启用。
    fun spreadGapRowUsable560(mode: Int): Boolean = mode == 1

    fun stripRowUsable560(mode: Int): Boolean = mode == 2

    // 第560批：模式专属行禁用时的读屏原因纯逻辑（与 519 步进钮文案同拼法）——端点禁用（519）与模式不适用（560门）须分开报：
    // 模式不适用回「仅{适用模式}可用」，适用模式内回落 519 端点口径由调用方拼；此处只出原因尾段供两钮 contentDescription 尾缀。
    fun rowModeMismatchSuffix560(applicable: Boolean): String = if (applicable) "" else "（仅对应模式可用）"

    // 第360批：缩放倍率短提示文案纯逻辑。钳制后倍率乘 100 四舍五入拼百分号，
    // 顶端 4.0 显 400% 不再无声钳制，回 1.0 显 100% 与中心短暂提示同源；只回文案不判显隐。
    fun scaleHintText(scale: Float): String {
        val percent = (clamp(scale) * 100f + 0.5f).toInt()
        return percent.toString() + "%"
    }
}
