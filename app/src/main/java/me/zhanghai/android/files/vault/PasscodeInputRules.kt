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

    // 第363批：解锁结果单句口径纯逻辑。节流错误句本身已含请稍候再试语义，此前界面拼上暗码不正确组成两句同义双报；
    // 此口径节流时只回单句等待提示（秒数由 tooManyAttemptsLine 唯一承载），余分支保持一字一句原样。
    fun unlockFailureLine(unlockErrorName363: String, remainingSeconds: Long): String = when (unlockErrorName363) {
        "TOO_MANY_ATTEMPTS" -> tooManyAttemptsLine(remainingSeconds)
        "UNSUPPORTED" -> "\u4fdd\u9669\u7bb1\u7248\u672c\u6216\u52a0\u5bc6\u53c2\u6570\u4e0d\u53d7\u652f\u6301"
        "OUT_OF_MEMORY" -> "\u8bbe\u5907\u53ef\u7528\u5185\u5b58\u4e0d\u8db3\uff0c\u65e0\u6cd5\u89e3\u9501\u4fdd\u9669\u7bb1"
        "CORRUPTED" -> "\u4fdd\u9669\u7bb1\u6570\u636e\u635f\u574f\u6216\u7248\u672c\u4e0d\u652f\u6301"
        else -> "\u6697\u7801\u4e0d\u6b63\u786e"
    }

    // 第363批：确认入口去重纯逻辑。键盘 Done 与解锁按钮同为确认入口，此前键盘 Done 派发后按钮随输入清空或解锁开始可被连按触发第二次（节流期内第二次只会再记一条节流审计并刷新错误句）；
    // 此口径同口径校验（空或忙碌不可提交）与防重锁：调用方在提交瞬间先置在途标志再检查本口径，不满足只跳过。busy 为提交后 busy 态，inFlight 为本轮已派发标记。
    fun shouldSubmitUnlock363(passcodeEmpty: Boolean, busy: Boolean, inFlight: Boolean): Boolean =
        !passcodeEmpty && !busy && !inFlight
    /** 节流文件解析失败回退：保留内存计数与高水位（不静默清零绕过节流）。返回三元组（failures, nextAllowedAtMs, highWaterAtMs）。 */
    fun throttleFallbackOnParseFailure(currentFailures: Int, currentNextAllowedAtMs: Long, currentHighWaterAtMs: Long): Triple<Int, Long, Long> =
        Triple(currentFailures.coerceAtLeast(0), currentNextAllowedAtMs.coerceAtLeast(0L), currentHighWaterAtMs.coerceAtLeast(0L))
}
