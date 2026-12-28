package me.zhanghai.android.files.library

// 第187批：字体缩放与系统显示纯逻辑（不作 Android 调用）：行高随系统字号放大、密度触控下限、深色主题建议。
object DisplayScaleRules {

    /** 系统字号缩放钳制下限：小于 1.0 不缩小（防极小字号看不清），大于上限钳上限防面板溢出。 */
    const val MIN_FONT_SCALE = 1.0f
    const val MAX_FONT_SCALE = 2.0f

    /** 触控目标下限 dp（无障碍口径 48）。 */
    const val MIN_TOUCH_TARGET_DP = 48

    /** 字体缩放归一：NaN/Inf/零负回 1.0；小于 1.0 回 1.0；大于 2.0 钳 2.0；其余原样。 */
    fun normalizeFontScale(rawFontScale: Float): Float =
        if (rawFontScale.isNaN() || rawFontScale.isInfinite() || rawFontScale < MIN_FONT_SCALE) MIN_FONT_SCALE
        else minOf(rawFontScale, MAX_FONT_SCALE)

    /** 有效行高（dp）：存档行高乘归一字体缩放并向上取整钳到下限；字体未放大量级不变。例：44dp 与缩放 1.3 得 58（57.2 上取整）。 */
    fun effectiveRowHeightDp(storedDp: Int, fontScale: Float): Int {
        val base = storedDp.coerceAtLeast(1)
        val scaled = (base.toFloat() * normalizeFontScale(fontScale) + 0.999f).toInt()
        return scaled.coerceAtLeast(base)
    }

    /** 触控尺寸下限：请求值钳到不小于 48dp（密度极端值下图标按钮不小于可达下限）。 */
    fun touchTargetDp(requestedDp: Int): Int =
        if (requestedDp < MIN_TOUCH_TARGET_DP) MIN_TOUCH_TARGET_DP else requestedDp

    /** 是否达标：边长不小于 48dp。 */
    fun isTouchTargetOk(sizeDp: Int): Boolean = sizeDp >= MIN_TOUCH_TARGET_DP

    /** 深色模式下亮底阅读主题是否应建议切夜间：当前主题为亮底档（纸白/护眼/羊皮纸）且系统深色时建议；夜间/纯黑与浅色模式不建议。 */
    fun suggestsDarkReaderTheme(systemDark: Boolean, isDarkReaderTheme: Boolean): Boolean =
        systemDark && !isDarkReaderTheme
}
