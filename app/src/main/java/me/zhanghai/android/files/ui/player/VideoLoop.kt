package me.zhanghai.android.files.ui.player

/** 单曲循环开关纯逻辑：开时 ExoPlayer.repeatMode=REPEAT_MODE_ONE（当前条目播完自动重播），
 *  关时=REPEAT_MODE_OFF。与倍速/画面比例同存 player_progress，键见 PREF_KEY；
 *  本地与保险箱视频共用，开关本身不含任何条目信息。 */
object VideoLoop {
    const val PREF_KEY = "__video_loop__"
    const val LABEL_ON = "单曲循环"
    const val LABEL_OFF = "循环关"

    fun restore(hasValue: Boolean, stored: Boolean): Boolean = hasValue && stored

    fun label(enabled: Boolean): String = if (enabled) LABEL_ON else LABEL_OFF

    fun next(enabled: Boolean): Boolean = !enabled

    /** 循环开时：播完自动重播当前条目（seekTo(0)+play 的语义等价）；关时交由播放器连播/结束逻辑。 */
    fun shouldReplayOnEnded(enabled: Boolean): Boolean = enabled
}
