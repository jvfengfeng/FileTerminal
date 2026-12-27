package me.zhanghai.android.files.ui.player

import java.util.Locale

/** 外挂字幕延迟微调纯逻辑（第 63 批）：-5s~+5s，0.5s 步进，按视频条目隔离记忆。
 *  存储：player_progress 的 __subtitle_delay__ 加 scopeKey 键存毫秒（Long），
 *  scopeKey 由 keyOf 提供（f:绝对路径 / v:nodeId），本地与保险箱天然隔离；缺键/非法回退 0。
 *  偏移语义：正时字幕整体延后显示（字幕时间 +delay），实际实现见 SubtitleTimeShift（仅本地外挂 shifted 副本）。 */
object SubtitleDelay {
    const val MIN_MS = -5000
    const val MAX_MS = 5000
    const val STEP_MS = 500
    const val DEFAULT_MS = 0
    const val PREF_PREFIX = "__subtitle_delay__"

    fun prefKey(scopeKey: String): String = PREF_PREFIX + scopeKey

    fun clamp(valueMs: Int): Int = valueMs.coerceIn(MIN_MS, MAX_MS)

    fun isOnGrid(valueMs: Int): Boolean = valueMs % STEP_MS == 0

    fun snap(valueMs: Int): Int {
        val clamped = clamp(valueMs)
        val steps = clamped / STEP_MS
        return clamp(steps * STEP_MS)
    }

    fun step(currentMs: Int, deltaSteps: Int): Int = snap(snap(currentMs) + deltaSteps * STEP_MS)

    fun restore(hasValue: Boolean, storedMs: Long): Int =
        if (!hasValue) DEFAULT_MS else snap(storedMs.coerceIn(MIN_MS.toLong(), MAX_MS.toLong()).toInt())

    fun label(valueMs: Int): String {
        val snapped = snap(valueMs)
        return when {
            snapped == 0 -> "字幕延迟 0s"
            snapped > 0 -> String.format(Locale.ROOT, "字幕延迟 +%.1fs", snapped / 1000f)
            else -> String.format(Locale.ROOT, "字幕延迟 %.1fs", snapped / 1000f)
        }
    }

    fun resetLabel(): String = "重置延迟"

    fun isAdjustable(hasExternalSubtitle: Boolean): Boolean = hasExternalSubtitle
}