package me.zhanghai.android.files.ui.player

import java.util.Locale

/** 视频倍速档位与恢复钳制（纯逻辑，无 Android 依赖）。 */
object PlaybackSpeed {
    val SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
    const val DEFAULT_SPEED = 1.0f
    const val PREF_KEY = "__playback_speed__"

    /** 把任意存量值恢复为最近的合法档位：非有限数回退默认，超出范围钳到最近端点档位。 */
    fun restore(raw: Float): Float {
        if (!raw.isFinite()) return DEFAULT_SPEED
        var best = SPEEDS[0]
        var bestDiff = Float.MAX_VALUE
        for (s in SPEEDS) {
            val d = kotlin.math.abs(s - raw)
            if (d < bestDiff) { bestDiff = d; best = s }
        }
        return best
    }

    fun isValid(value: Float): Boolean = SPEEDS.any { kotlin.math.abs(it - value) < 0.0001f }

    // 第242批：倍速数值文案纯逻辑（与播放器既有 speedLabel 同口径，整数保留一位小数、
    // 非整数两位小数去尾零）。供底栏倍速按钮与菜单、长按提示共用同一格式化来源。
    fun formatSpeedLabel(value: Float): String =
        if (value == value.toInt().toFloat()) String.format(Locale.ROOT, "%.1f", value)
        else String.format(Locale.ROOT, "%.2f", value).trimEnd('0').trimEnd('.')

    // 第242批：底栏倍速按钮文案纯逻辑。长按加速期间中央提示已显示「加速中 Nx」，
    // 底栏按钮不再重复显示加速中有效倍速，改显示松开后返回的原倍速（1.0 显示「倍速」），
    // 同一有效倍速只出现一处；未加速时按钮即原倍速本身。
    // 第340批：倍速菜单项文案纯逻辑——选中项加对勾，未选仅档位文案；1.0 档保留既有「（正常）」注记。
    fun menuItemText340(value: Float, selected: Boolean): String {
        val label = if (value == 1.0f) "1.0x（正常）" else formatSpeedLabel(value) + "x"
        return if (selected) label + "  ✓" else label
    }

    // B431_MENU_TEXT431
    fun menuText431(value: Float, selected: Boolean): String {
        val label = if (value == 1.0f) "1.0x（正常）" else formatSpeedLabel(value) + "x"
        return if (selected) "✓ " + label else label
    }

    // 第526批：长按加速中央提示文案纯逻辑——原速已达加速档（>=2.0）时长按不再提速，旧口径仍报加速中同值与底栏原速双显且误报；
    // 此口径仅真实提速时回加速中文案（effective 2.0），未提速回空串不占中央位（长按手势本体与恢复口径不变）。
    fun boostHint526(baseSpeed: Float, effectiveSpeed: Float): String =
        if (LongPressSpeed.isBoosting(baseSpeed)) "加速中 " + formatSpeedLabel(effectiveSpeed) + "x" else ""
    // 第526批：底栏倍速钮无障碍状态描述纯逻辑——当前倍速仅靠按钮文字、长按加速激活态无读屏信号（与字幕钮 465 同口径）；
    // 此口径带当前原速与加速中状态（原速 1.0 显示正常），非当前/未加速逐字回当前倍速口径。
    fun buttonStateDescription526(baseSpeed: Float, boosting: Boolean): String {
        val base526 = if (baseSpeed.isFinite()) baseSpeed else DEFAULT_SPEED
        val label526 = if (base526 == 1.0f) "1.0x（正常）" else formatSpeedLabel(base526) + "x"
        return label526 + if (boosting) "，加速中" else ""
    }
    fun buttonText(baseSpeed: Float, boosting: Boolean): String {
        val base = if (baseSpeed.isFinite()) baseSpeed else DEFAULT_SPEED
        return if (base == 1.0f) "倍速" else formatSpeedLabel(base) + "x"
    }
}
