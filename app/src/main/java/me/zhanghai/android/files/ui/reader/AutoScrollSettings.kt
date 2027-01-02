package me.zhanghai.android.files.ui.reader

import kotlin.math.roundToInt

/** 小说自动滚动的持久化纯逻辑：速度档位（px/s）钳制，避免非法存量值导致滚动异常。 */
object AutoScrollSettings {
    const val PREF_ENABLED = "auto_scroll_enabled"
    const val PREF_SPEED = "auto_scroll_speed"

    const val DEFAULT_SPEED_PX_PER_SEC = 60
    const val MIN_SPEED_PX_PER_SEC = 10
    const val MAX_SPEED_PX_PER_SEC = 300

    /** 速度档位（px/s），与超出区间一律钳到端点，非有限/非正数回退默认。 */
    val SPEEDS_PX_PER_SEC: List<Int> = listOf(20, 40, 60, 90, 120, 180, 240, 300)

    fun normalize(v: Int): Int =
        if (v <= 0) DEFAULT_SPEED_PX_PER_SEC else v.coerceIn(MIN_SPEED_PX_PER_SEC, MAX_SPEED_PX_PER_SEC)

    /** 把任意存量值恢复到最近的合法档位（超界钳端点）。 */
    fun restoreSpeed(v: Int): Int {
        val c = normalize(v)
        return SPEEDS_PX_PER_SEC.minByOrNull { kotlin.math.abs(it - c) } ?: DEFAULT_SPEED_PX_PER_SEC
    }

    // 第559批：自动滚动速度端点判定纯逻辑——慢/快钮至端点后旧逻辑回绕（最慢点慢跳最快、最快点快跳最慢）与步进预期相反；
    // 此口径先 restore 到合法档位再判端点，界面据此禁用对应钮，与第460批步进端点禁用同口径。
    fun speedAtMin559(v: Int): Boolean = restoreSpeed(v) <= SPEEDS_PX_PER_SEC.first()
    fun speedAtMax559(v: Int): Boolean = restoreSpeed(v) >= SPEEDS_PX_PER_SEC.last()

    fun isValidSpeed(v: Int): Boolean = SPEEDS_PX_PER_SEC.contains(v)

    /** 每帧步进（px）：按 16ms 帧率四舍五入（60px/s→1px、120px/s→2px），下限 1px 保证最低速也能动。 */
    fun stepPxPerFrame(speedPxPerSec: Int): Int =
        ((normalize(speedPxPerSec) / 1000f) * 16f).roundToInt().coerceAtLeast(1)

    // 第416批：自动滚动三态（关闭、运行、暂停）此前在顶栏钮、设置行钮与底栏提示三面各写一遍，
    // 暂停态在顶栏与关闭态同为播放图标同为正文色只靠底栏小字区分；此口径三面共用同一判定拼字。
    // 关闭优先于暂停存量（设置行关时可能残留暂停标记），恒按关闭报状态。
    fun iconDescription416(enabled: Boolean, paused: Boolean): String = when {
        !enabled -> "开启自动滚动"
        paused -> "恢复自动滚动"
        else -> "暂停自动滚动"
    }

    fun stateDescription416(enabled: Boolean, paused: Boolean): String = when {
        !enabled -> "自动滚动已关闭"
        paused -> "自动滚动已暂停"
        else -> "自动滚动已开启"
    }

    fun toggleLabel416(enabled: Boolean, paused: Boolean): String = when {
        !enabled -> "关闭"
        paused -> "已暂停"
        else -> "开启"
    }

    fun bottomHint416(enabled: Boolean, paused: Boolean): String = when {
        !enabled -> ""
        paused -> "自动滚动已暂停（点按正文恢复）"
        else -> "自动滚动中"
    }

    // 第416批：短章节正文不足一屏时滚动上限为零，旧逻辑直接退出循环致自动滚动停滞在该章永不翻页；
    // 章节切换初帧上限也可能暂为零，故须连续多帧为零才认作真短章（约半秒量级）再进下一章，末章则暂停。
    const val ZERO_MAX_FRAMES416 = 30

    fun isStalled416(maxValue: Int, zeroFrames: Int): Boolean =
        maxValue <= 0 && zeroFrames >= ZERO_MAX_FRAMES416
}
