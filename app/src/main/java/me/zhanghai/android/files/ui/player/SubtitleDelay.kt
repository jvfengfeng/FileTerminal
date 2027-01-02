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

    // 第577批：字幕延迟下拉端点行纯逻辑——菜单 Prev/Next 两行此前恒 enabled，
    // 当前已是低/高端（±5s）时再点只回同一延迟值无反馈、误以为已生效；
    // 此口径减档行当前已达下端（step 结果不变）时禁用、增档行已达上端时禁用（与 519 步进端点同口径），
    // 重置行与延迟值 0 时的本行可点性不变（isAdjustable 总门仍在外层先判）。
    fun delayStepRowEnabled577(currentDelayMs: Int, deltaSteps: Int): Boolean =
        step(currentDelayMs, deltaSteps) != snap(currentDelayMs)

    // 第577批：字幕延迟钮读屏纯逻辑——底栏钮可见文案只报延迟值，长按无提示不知仅外挂字幕可调；
    // 未加载外挂时钮禁用但读屏只听延迟值听不出为何不可调，与搜索钮置灰同面分叉；
    // 此口径已加载外挂回「字幕延迟，<值>，可调整」、未加载回「字幕延迟，<值>，未加载外挂字幕时不可调整」，
    // 可见钮文案与禁用门（isAdjustable）本体不变。
    fun delayButtonContentDescription577(currentDelayMs: Int, externalLoaded: Boolean): String =
        if (isAdjustable(externalLoaded)) "字幕延迟，" + label(currentDelayMs) + "，可调整" else "字幕延迟，" + label(currentDelayMs) + "，未加载外挂字幕时不可调整"
}