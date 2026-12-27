package me.zhanghai.android.files.ui.player

/** 视频片尾跳过秒数档位纯逻辑：播放临近片尾阈值且连播开启时自动切下一集，避开片尾演职员表。
 *  档位 0/15/30/60/90 秒，默认 0（不跳，保持播完由播放器自然过渡口径）；非法档位回退默认档，step 钳制不回绕。
 *  持久化键 __outro_skip_index__ 存 player_progress（可选新键，旧数据回退默认 0）。
 *  触发判定 shouldAdvance：档位秒数>0、剩余毫秒（总时长-当前 positioned 钳制，position 越界按 0..duration 钳）
 *  <= 档位秒数×1000、存在下一集（currentIndex < itemCount-1）、播放模式为 AUTO_NEXT（连播开且单曲循环关，
 *  见 VideoAutoNext.effectiveMode），四条件同时满足才切集；单集（无下一集）/循环模式/连播关恒不触发。
 *  防抖口径（调用方）：仅在播放中（isPlaying）且非用户拖动（userSeeking==false）时、每集只触发一次
 *  （切集后切下一集本项即关闭本集守卫，手动拖到片尾区松手后 userSeeking 复位、若仍在阈值内才可能
 *  在下一轮轮询触发，故拖动中不误触发；切回本集重播阈值内位置仍可再次触发，属「拖到片尾即切集」语义）。
 *  纯判定与计算，不直接控制播放器。 */
object OutroSkip {
    const val PREF_KEY = "__outro_skip_index__"
    val VALUES_SEC = listOf(0, 15, 30, 60, 90)
    const val DEFAULT_INDEX = 0
    val DEFAULT_SEC: Int = VALUES_SEC[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in VALUES_SEC.indices) raw else DEFAULT_INDEX

    fun secondsOf(index: Int): Int = VALUES_SEC[restoreIndex(index)]

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(VALUES_SEC.indices)

    fun label(index: Int): String = "跳片尾 " + secondsOf(index) + "秒"

    /** 剩余毫秒：duration-position；position 钳到 0..duration，duration<=0 时为 0（不触发，见 shouldAdvance 的总长校验）。 */
    fun remainingMs(positionMs: Long, durationMs: Long): Long {
        val dur = durationMs.coerceAtLeast(0L)
        if (dur <= 0L) return 0L
        val pos = positionMs.coerceIn(0L, dur)
        return dur - pos
    }

    /** 是否在片尾阈值内触发下一集：档位>0、总长>0、剩余<=档位秒数、存在下一集、模式 AUTO_NEXT。 */
    fun shouldAdvance(index: Int, positionMs: Long, durationMs: Long, currentIndex: Int, itemCount: Int, mode: VideoPlayMode): Boolean {
        val sec = secondsOf(index)
        if (sec <= 0) return false
        if (durationMs <= 0L) return false
        if (mode != VideoPlayMode.AUTO_NEXT) return false
        if (!(currentIndex >= 0 && currentIndex < itemCount - 1)) return false
        return remainingMs(positionMs, durationMs) <= sec.toLong() * 1000L
    }
}
