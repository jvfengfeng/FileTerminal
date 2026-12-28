package me.zhanghai.android.files.ui.player

/** 视频画中画纯判定逻辑：系统允许的宽高比窗口约 0.42~2.39（Android 文档 PictureInPictureParams.Rational 限制），
 *  实际宽高拿不到时回退 16:9；是否可进 PiP 需同时满足：API 26+、设备支持 PiP、播放器正在播放；尺寸无效不是进入门槛（clampRatio 内部兜底 16:9）；
 * 无 Android 依赖，可单测。 */
object PictureInPictureSupport {
    const val MIN_RATIO = 0.42
    const val MAX_RATIO = 2.39
    const val DEFAULT_WIDTH = 16
    const val DEFAULT_HEIGHT = 9
    const val MIN_API_PIP = 26

    fun clampRatio(width: Int, height: Int): Pair<Int, Int> {
        val w = if (width > 0) width else DEFAULT_WIDTH
        val h = if (height > 0) height else DEFAULT_HEIGHT
        val ratio = w.toDouble() / h.toDouble()
        val clamped = ratio.coerceIn(MIN_RATIO, MAX_RATIO)
        // 保持整数宽高：钳到上界时把高度抬到 >= width/MAX，下界时把宽度抬到 >= MIN*height；
        // 避免近似 Rational 在某些系统上因比值贴边被拒。
        return if (clamped >= MAX_RATIO && w.toDouble() / h.toDouble() > MAX_RATIO) {
            val newH = (w / MAX_RATIO).toInt() + 1
            Pair(w, newH.coerceAtLeast(1))
        } else if (clamped <= MIN_RATIO && w.toDouble() / h.toDouble() < MIN_RATIO) {
            val newW = (h * MIN_RATIO).toInt() + 1
            Pair(newW.coerceAtLeast(1), h)
        } else {
            Pair(w, h)
        }
    }

    fun canEnterPip(
        sdkInt: Int,
        deviceSupportsPip: Boolean,
        isPlaying: Boolean
    ): Boolean = sdkInt >= MIN_API_PIP && deviceSupportsPip && isPlaying

    fun shouldEnterOnUserLeave(isPlaying: Boolean): Boolean = isPlaying

    // 进入画中画时中央提示是否应隐藏（纯判定）：错误提示、进度预览与操作提示在小窗均应隐藏，
    // 仅保留视频画面本身；普通态三者照常显示（判定由调用方传入三者可见性，与现有中央 when 同口径）。
    fun shouldShowCenterHintInPip(hasError: Boolean, hasSeekPreview: Boolean, hasHint: Boolean, inPip: Boolean): Boolean =
        !inPip && (hasError || hasSeekPreview || hasHint)
}
