package me.zhanghai.android.files.ui.player

/** 播放器竖滑手势（左亮度/右音量）的钳制与记忆纯逻辑。
 *  手势本身已存在（detectVerticalDragGestures）；本对象统一钳制口径并提供音量档位记忆键：
 *  音量在 [0,1]，亮度在 [0.01,1]（窗口亮度 0 会过暗）；非有限数回退默认值；档位以百分比整数存 prefs。 */
object GestureLevels {
    const val PREF_VOLUME_PERCENT = "__gesture_volume_percent__"
    const val PREF_BRIGHTNESS_PERCENT = "__gesture_brightness_percent__"
    const val DEFAULT_VOLUME = 0.7f
    const val DEFAULT_BRIGHTNESS = 0.5f
    const val MIN_BRIGHTNESS = 0.01f

    fun clampVolume(raw: Float): Float =
        if (!raw.isFinite()) DEFAULT_VOLUME else raw.coerceIn(0f, 1f)

    fun clampBrightness(raw: Float): Float =
        if (!raw.isFinite()) DEFAULT_BRIGHTNESS else raw.coerceIn(MIN_BRIGHTNESS, 1f)

    /** 记忆恢复：无记录(prefs 缺键返回哨兵 -1) 用默认；有记录按百分比换算并钳制。 */
    fun restoreVolume(storedPercent: Int, hasValue: Boolean): Float =
        if (!hasValue) DEFAULT_VOLUME else clampVolume(storedPercent / 100f)

    // 第192批：亮度无记录时恢复跟随系统(-1)，不再强制 0.5 覆盖系统自动亮度，与三个阅读器口径一致；
    // 有记录按百分比换算并钳制（用户在播放器竖滑过的亮度记忆不变）。
    fun restoreBrightness(storedPercent: Int, hasValue: Boolean): Float =
        if (!hasValue) exitValue() else clampBrightness(storedPercent / 100f)

    /** 退出播放器时恢复跟随系统的窗口亮度（-1），与阅读器 exitValue 同口径。 */
    fun exitValue(): Float = -1f

    /** 竖滑起点当前亮度：窗口已设值(>=0)取该值并钳制；跟随系统(-1)时从默认 0.5 起滑。 */
    fun dragStartBrightness(currentValue: Float): Float =
        if (currentValue >= 0f) clampBrightness(currentValue) else DEFAULT_BRIGHTNESS

    fun toPercent(level: Float, isBrightness: Boolean): Int {
        val v = if (isBrightness) clampBrightness(level) else clampVolume(level)
        return (v * 100f).toInt().coerceIn(0, 100)
    }

    /** 一次拖动增量后的新档位：start + delta（delta 已由调用方按比例换算），钳制。 */
    fun afterDrag(start: Float, delta: Float, isBrightness: Boolean): Float {
        val s = if (isBrightness) clampBrightness(start) else clampVolume(start)
        val d = if (delta.isFinite()) delta else 0f
        return if (isBrightness) clampBrightness(s + d) else clampVolume(s + d)
    }

    fun percentText(level: Float, isBrightness: Boolean): String = "${toPercent(level, isBrightness)}%"
}
