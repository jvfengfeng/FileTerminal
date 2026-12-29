package me.zhanghai.android.files.vault

/** 第167批：暗码输入边界纯逻辑。
 *  1) 暗码框禁止粘贴与自动填充（粘贴明文入框经剪贴板中转有泄露面，自动填充会把暗码存进系统填充服务）；
 *     逐字符输入与硬件键盘输入不受影响。判定：新值相对旧值的增量超过1字符视为粘贴/填充，直接拒绝整次变更（保持旧值）。
 *  2) 节流状态文件损坏时不清除已有失败计数口径：解析失败回退保留当前内存计数与到期时间（由调用方注入 parse 闭包）。 */
object PasscodeInputRules {

    /** 接受一次输入变更？增量>1字符（粘贴/填充）拒绝；删除与单字输入放行。 */
    fun acceptsChange(oldValue: String, newValue: String): Boolean {
        if (newValue.length <= oldValue.length) return true
        return newValue.length - oldValue.length == 1
    }

    // 第268批：节流提示行去重纯逻辑——等待秒数才是继续操作所需信息，括号内失败次数与错误主句同义并列双显，故提示只留秒数（计数仍照常记录与审计，仅不展示）
    fun tooManyAttemptsLine(remainingSeconds: Long): String =
        "尝试次数过多，请 " + remainingSeconds.coerceAtLeast(0L) + " 秒后再试"

    // 第275批：改暗码节流文案纯逻辑——与解锁页共用同一秒数口径（含 0 秒立即重试与负值钳制），不再用无秒数含糊句。
    fun changePasscodeThrottledLine(remainingSeconds: Long): String = tooManyAttemptsLine(remainingSeconds)

    // 第268批：新暗码标签去重纯逻辑——标签不再内嵌长度提示（长度以错误行唯一口径呈现），其余标签原样
    fun newPasscodeLabel(secret: String): String = secret
    /** 节流文件解析失败回退：保留内存计数与高水位（不静默清零绕过节流）。返回三元组（failures, nextAllowedAtMs, highWaterAtMs）。 */
    fun throttleFallbackOnParseFailure(currentFailures: Int, currentNextAllowedAtMs: Long, currentHighWaterAtMs: Long): Triple<Int, Long, Long> =
        Triple(currentFailures.coerceAtLeast(0), currentNextAllowedAtMs.coerceAtLeast(0L), currentHighWaterAtMs.coerceAtLeast(0L))
}
