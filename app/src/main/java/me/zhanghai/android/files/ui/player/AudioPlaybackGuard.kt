package me.zhanghai.android.files.ui.player

/**
 * 音频播放边界纯逻辑（第 152 批）：进度拖动钳制与保险箱锁定时暂停判定，不触 Android，便于单测。
 * 音频焦点与耳机拔出由 PlayerActivity 的 Media3/系统广播链处理（见该文件第 152 批注释），
 * 此处仅集中可复算的数值与状态口径。
 */
object AudioPlaybackGuard {

    /**
     * 进度滑杆拖动目标钳制（纯逻辑）：
     * 时长未知（totalMs 小于等于 0）时恒返回当前播放位置（不产生越界 seek），调用方据此不调用 seekTo；
     * 时长已知时把目标钳到 0..totalMs（复用 PlayerSeekScrub 同口径的区间钳制）。
     * 入参 currentMs 为拖动前播放器位置（已由调用方钳非负），targetMs 为滑杆值转 Long。
     */
    fun seekTargetMs(targetMs: Long, totalMs: Long, currentMs: Long): Long {
        if (totalMs <= 0L) return currentMs.coerceAtLeast(0L)
        return targetMs.coerceIn(0L, totalMs)
    }

    /** 时长未知时滑杆是否可交互（纯判定）：未知时长下拖动无意义且会越界，返回 false 禁用。 */
    fun isSeekEnabled(totalMs: Long): Boolean = totalMs > 0L

    /**
     * 锁定时是否应暂停（保险箱播放专用，纯判定）：保险箱条目在锁定时不应继续出声，
     * 故 isVault 且未解锁时返回 true 示意暂停；本地条目与解锁态均返回 false 不干预播放。
     */
    fun shouldPauseWhenLocked(isVault: Boolean, unlocked: Boolean): Boolean =
        isVault && !unlocked

    // 保险箱锁定时是否应释放播放器（纯判定）：命中锁定时暂停的保险箱条目除暂停外释放播放器，
    // 使明文块引用随播放器一并释放、界面随上锁退出；本地条目与解锁态不释放。
    fun shouldReleaseWhenLocked(isVault: Boolean, unlocked: Boolean): Boolean =
        shouldPauseWhenLocked(isVault, unlocked)

    // 第224批：播完写「已播完」进度前的完成判定（纯逻辑）。收口 saveProgress 与 STATE_ENDED
    // 两段口径：时长未知或零时长损坏不写（避免未知总长误标已读完）；位置在结尾 1 秒内或已 ENDED
    // 视为完成（saveProgress 不再把已播完条目写回中间进度）。从头不存门槛仍在 saveProgress 处保留。
    fun isCompletedForProgress(positionMs: Long, durationMs: Long, playbackStateEnded: Boolean): Boolean {
        if (playbackStateEnded) return true
        if (durationMs <= 0L) return false
        return positionMs >= durationMs - 1000L
    }

    // 拔出暂停判定（纯判定）：拔出事件到达且正在播放时暂停；未播放不干预（与无播时无异）。
    fun shouldPauseOnBecomingNoisy(isPlaying: Boolean, becameNoisy: Boolean): Boolean =
        becameNoisy && isPlaying

}
