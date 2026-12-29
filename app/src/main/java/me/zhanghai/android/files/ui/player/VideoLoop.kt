package me.zhanghai.android.files.ui.player

/** 视频连播与单曲循环互斥的纯逻辑：三态 OFF / AUTO_NEXT（连播）/ LOOP_ONE（单曲循环）。
 *  核查背景：此前无显式连播开关，连播靠多条目播放列表顺序自动过渡（播完下一条自动播），
 *  与上一批单曲循环共用 repeatMode 语义，天然互斥（LOOP_ONE 优先于连播）。
 *  本批补齐连播开关并记忆：三态互斥规则集中在此，避免 UI 两开关各自为政。*/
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

/** 播放模式三态：关（播完当前结束）/ 连播（自动下一集）/ 单曲循环（重播当前）。 */
enum class VideoPlayMode { OFF, AUTO_NEXT, LOOP_ONE }

object VideoAutoNext {
    const val PREF_KEY = "__video_auto_next__"
    const val LABEL_ON = "自动连播"
    const val LABEL_OFF = "连播关"
    /** 默认连播开（保持旧版同目录列表自动连播行为）；缺键时为 true。 */
    const val DEFAULT_ENABLED = true

    fun restore(hasValue: Boolean, stored: Boolean): Boolean = if (!hasValue) DEFAULT_ENABLED else stored

    /** 互斥收敛：循环开时连播视为关（effective 层）；连播开、循环关 -> AUTO_NEXT；皆关 -> OFF。 */
    fun effectiveMode(autoNext: Boolean, loopOne: Boolean): VideoPlayMode = when {
        loopOne -> VideoPlayMode.LOOP_ONE
        autoNext -> VideoPlayMode.AUTO_NEXT
        else -> VideoPlayMode.OFF
    }

    /** 开启连播时自动关闭单曲循环（返回新循环值 false）；关闭连播不影响循环。 */
    fun loopAfterEnablingAutoNext(): Boolean = false

    /** 开启单曲循环时自动关闭连播（返回新连播值 false）；关闭循环不影响连播。 */
    fun autoNextAfterEnablingLoop(): Boolean = false

    /** 播放列表播完当前条目时是否自动切下一集：仅 AUTO_NEXT 且存在下一集。 */
    fun shouldAdvanceOnEnded(mode: VideoPlayMode, currentIndex: Int, itemCount: Int): Boolean =
        mode == VideoPlayMode.AUTO_NEXT && currentIndex in 0 until itemCount - 1

    // 第242批：当前有效模式文案单口径。循环与连播两开关切换后统一以此提示结果模式，
    // 避免循环开关只报「循环关」而连播开关报完整模式、同一三态两种说法。
    fun effectiveLabel(autoNext: Boolean, loopOne: Boolean): String =
        modeLabel(effectiveMode(autoNext, loopOne))

    fun modeLabel(mode: VideoPlayMode): String = when (mode) {
        VideoPlayMode.OFF -> "播完结束"
        VideoPlayMode.AUTO_NEXT -> LABEL_ON
        VideoPlayMode.LOOP_ONE -> VideoLoop.LABEL_ON
    }
}
