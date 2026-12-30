package me.zhanghai.android.files.ui.player

/** 视频片头跳过秒数档位纯逻辑：新打开且无续播进度时自动跳到片头秒数，避开常见片头。
 *  档位 0/30/60/90/120 秒，默认 0（不跳，保持旧版从头行为）；非法档位回退默认档，step 钳制不回绕。
 *  持久化键 __intro_skip_index__ 存 player_progress（可选新键，旧数据回退默认 0）。
 *  跳过判定：条目无续播位置（saved<=MIN_RESUME_MS，与 ResumePrompt 口径一致）且档位秒数>0 时才跳；
 *  有续播进度（需弹窗询问或直接续播）恒不跳。跳点钳制：不超过总时长-5 秒（END_MARGIN_MS=5000，
 *  避免短视频被跳到结尾之外），总时长未知/≤0 时不跳返回 0。手动拖回开头不重复跳由调用方一次性
 *  守卫（仅 STATE_READY 首次就绪时判定一次）保证，本对象只做纯判定与计算。 */
object IntroSkip {
    const val PREF_KEY = "__intro_skip_index__"
    val VALUES_SEC = listOf(0, 30, 60, 90, 120)
    const val DEFAULT_INDEX = 0
    const val END_MARGIN_MS: Long = 5_000L
    val DEFAULT_SEC: Int = VALUES_SEC[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in VALUES_SEC.indices) raw else DEFAULT_INDEX

    fun secondsOf(index: Int): Int = VALUES_SEC[restoreIndex(index)]

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(VALUES_SEC.indices)

    fun label(index: Int): String = "跳片头 " + secondsOf(index) + "秒"

    /** 是否应跳片头：档位秒数>0 且无续播进度（saved<=MIN_RESUME_MS 从头口径）；有续播进度恒不跳。 */
    fun shouldSkip(index: Int, savedPositionMs: Long): Boolean =
        secondsOf(index) > 0 && savedPositionMs <= ResumePrompt.MIN_RESUME_MS

    /** Batch 320: per-item intro-skip trigger. Only the first-ready item of a fresh
     *  session (isFirstItem) may skip; auto-next / manual switches into later items
     *  never re-apply the intro skip, so a resumed or freshly-entered later episode
     *  is not forced past its opening. Remaining conditions mirror shouldSkip. */
    fun shouldSkipForItem(index: Int, savedPositionMs: Long, isFirstItem: Boolean): Boolean =
        isFirstItem && shouldSkip(index, savedPositionMs)

    /** 跳点位置毫秒：档位秒数×1000，钳制到不超过总时长-END_MARGIN_MS；档位为 0 或总长未知（≤0）时为 0。 */
    fun skipPositionMs(index: Int, durationMs: Long): Long {
        val target = secondsOf(index).coerceAtLeast(0).toLong() * 1000L
        if (target <= 0L || durationMs <= 0L) return 0L
        val maxPos = durationMs - END_MARGIN_MS
        return if (maxPos <= 0L) 0L else target.coerceAtMost(maxPos)
    }
}
