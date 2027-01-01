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
    // 第413批：小窗按钮可见性纯逻辑——底栏小窗钮恒显但 enterPipIfPlaying 仅播放中生效，暂停时点不动无反馈；
    // 且纯音频条目无视频尺寸时在底栏恒显小窗会与系统自动小窗（播放中无条件进）叠出双口径误导。
    // 此口径：仅系统支持 PiP 且正在播放且当前条目有视频轨（三门槛齐备）才显小窗钮，与手动点击生效门槛同源。
    fun shouldShowPipButton413(pipSupported: Boolean, isPlaying: Boolean, hasVideoTrack: Boolean): Boolean =
        pipSupported && isPlaying && hasVideoTrack

    // 第413批：按 Home 切后台是否自动进小窗纯逻辑——isVault 恒不进 PiP 不走 onStop 的自动上锁口径与本判定正交：
    // 本口径仅本地视频播放中自动进；保险箱视频播放中保留自动进但不走 onStop 故会话计数不递减（既有设计不变），
    // 本函数只判是否应进小窗，不判会话计数。参数 isVault 预留供回归锁定：保险箱同样可进、纯音频不可进。
    fun shouldAutoEnterPipOnLeave413(isPlaying: Boolean, hasVideoTrack: Boolean, isVault: Boolean): Boolean =
        isPlaying && hasVideoTrack

    fun shouldShowCenterHintInPip(hasError: Boolean, hasSeekPreview: Boolean, hasHint: Boolean, inPip: Boolean): Boolean =
        !inPip && (hasError || hasSeekPreview || hasHint)
}
