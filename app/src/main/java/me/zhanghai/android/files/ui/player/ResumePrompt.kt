package me.zhanghai.android.files.ui.player

/** 视频续播选择的纯逻辑：有进度时是否提示「继续播放 / 从头播放」，及提示时的续播位置。 */
object ResumePrompt {
    /** 进度小于此值视为“从头”（与既有续播保存阈值一致）。 */
    const val MIN_RESUME_MS = 1000L
    /** 距结尾小于此值视为已播完，不提示、直接从头（与既有保存逻辑的结尾阈值一致）。 */
    const val END_MARGIN_MS = 1000L

    /** 是否需要弹出续播选择：续播位置为 0/未知或已接近结尾（距结尾不足 1 秒）时不提示。 */
    fun shouldPrompt(savedPositionMs: Long, durationMs: Long): Boolean {
        if (savedPositionMs <= MIN_RESUME_MS) return false
        if (durationMs <= 0L) return false
        return savedPositionMs < durationMs - END_MARGIN_MS
    }

    /** 选择“继续播放”后实际 seek 的位置（钳制到 [0, duration]，总长未知时原样返回非负值）。 */
    fun resumePosition(savedPositionMs: Long, durationMs: Long): Long {
        val pos = savedPositionMs.coerceAtLeast(0L)
        return if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
    }

    /** 选择“从头播放”的位置恒为 0（播放器内部直接 seek(0)，此处只精确表意）。 */
    const val RESTART_POSITION_MS = 0L
}
