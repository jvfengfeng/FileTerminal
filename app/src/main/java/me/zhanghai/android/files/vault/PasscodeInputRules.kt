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

    // 第386批：解锁按钮无障碍状态纯逻辑——按钮禁用仅靠变灰与空码，屏幕阅读器读不出为何不可点；此口径忙碌报正在解锁、空码报请输入暗码、可提交报可点击（与 shouldSubmitUnlock363 三闸同源、仅文案面）。
    fun unlockButtonStateDescription386(passcodeEmpty: Boolean, busy: Boolean, inFlight: Boolean): String = when {
        busy || inFlight -> "正在解锁"
        passcodeEmpty -> "请输入暗码"
        else -> "可点击"
    }

    // 第386批：解锁页说明行去重纯逻辑——说明段「输入暗码解锁保险箱。未解锁时不会显示任何条目名称。」与标题「保险箱已上锁」同义双报（已上锁即未解锁不会显示条目），且说明段为全字色大行与标题同重；此口径说明行只留输入动作本身，条目不显示语义由已上锁标题单独承载。
    fun unlockIntroLine386(): String = "输入暗码解锁保险箱。"

    // 第386批：剩余自由尝试次数纯逻辑——错误句「暗码不正确」未报还剩几次自由试错（FREE_FAILURES 3 次内无延迟），用户不知下次错后即进节流；此口径仅自由期（failures 在 0..2）且本次为普通错误时在错误句尾追加剩余次数，节流期只回等待句不双显（与第363批单句口径同源：节流句本身已含请稍候语义、次数不另报）。FREE_FAILURES 阈值经调用方传入避免 vault 包内跨文件硬编码漂移，负值钳 0。
    fun appendFreeAttempts386(errorLine: String, consecutiveFailures: Int, freeFailures: Int): String {
        val remaining = (freeFailures - consecutiveFailures).coerceAtLeast(0)
        val inFree = consecutiveFailures in 0..freeFailures.dec()
        return if (inFree && errorLine == "暗码不正确") errorLine + "，还可再试 " + remaining + " 次" else errorLine
    }

    // 第363批：解锁结果单句口径纯逻辑。节流错误句本身已含请稍候再试语义，此前界面拼上暗码不正确组成两句同义双报；
    // 此口径节流时只回单句等待提示（秒数由 tooManyAttemptsLine 唯一承载），余分支保持一字一句原样。
    // 第556批：节流错误行实时秒数纯逻辑——VaultRoot 仅在失败结算时置 error 串（秒数在置入瞬间冻结），
    // 解锁页每秒只刷新 throttleRemaining501 不回写 error，倒计时 10 秒内错误行一直显示旧秒数与按钮等待秒数打架；
    // 此口径节流错误时以实时剩余（钳后）重算错误行（与 tooManyAttemptsLine 同源），非节流/无错误原样回入参。
    fun liveErrorLine556(error: String?, unlockErrorName: String, liveRemainingSeconds: Long): String {
        val current556 = error.orEmpty()
        if (current556.isBlank()) return current556
        return if (isThrottleError423(unlockErrorName)) tooManyAttemptsLine(liveRemainingSeconds) else current556
    }

    // 第556批：错误行完整读屏纯逻辑——可见错误行经 errorEllipsisText423 截 40 字（第423批防撑高），
    // 读屏只读截断串不知后半句（节流秒数/剩余次数在尾部）；此口径 contentDescription 用未截断入参整行
    // （空白折单行空格、首尾 trim），空回空不伪造；可见文案与截断口径不变。
    fun errorContentDescription556(error: String?): String {
        val text556 = error.orEmpty().map { ch ->
            val code556 = ch.code
            if (code556 < 32 || code556 == 127) ' ' else ch
        }.joinToString("").trim()
        return text556
    }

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

    // B420_LOCKED_NOTICE
    fun lockedNoticeLine420(wasUnlocked: Boolean, nowLocked: Boolean): String {
        return if (wasUnlocked && nowLocked) "保险箱已自动上锁" else ""
    }

    // B420_LOCKED_TOAST
    fun lockedToastText420(isVaultScope: Boolean, wasUnlocked: Boolean, nowLocked: Boolean): String {
        return if (isVaultScope && wasUnlocked && nowLocked) "保险箱已自动上锁" else ""
    }

    // 第558批：播放器锁定退出 Toast 纯逻辑——原锁定守卫硬编码 lockedToastText420(true,true,true) 恒报自动上锁，冷启动未解锁/手动上锁也误报；
    // 此口径由调用方传入本会话是否曾解锁（PlayerRoot 内 remember everUnlocked 标记，同 VaultActivity everUnlocked420 口径）：
    // 曾解锁后被自动上锁回自动上锁句，从未解锁过回已上锁句（与 lockedTitle501 同词），本地作用域恒空不弹。
    fun playerLockedToast558(isVaultScope: Boolean, wasUnlockedSession: Boolean, nowLocked: Boolean): String =
        // 第569批：与 vaultLockedExitToast569 同实现（558 分档口径不变，此处仅收敛四处接线同一实现，nowLocked=false 仍恒空）
        if (!nowLocked) "" else vaultLockedExitToast569(isVaultScope, wasUnlockedSession)

    // 第569批：保险箱界面锁定退出 Toast 统一纯逻辑——第558批已在播放器把硬编码三参恒报自动上锁改为曾解锁分档
    // （playerLockedToast558），但小说/漫画/PDF 阅读器与保险箱作用域媒体库四处仍硬编码 lockedToastText420(true,true,true)
    // 恒报自动上锁：冷启动未解锁（进程重启后直接开保险箱媒体/阅读器）与手动上锁后打开均误报，与 501 标题分档打架。
    // 此口径与 558 同分工（曾解锁回自动上锁句、从未解锁回已上锁句、本地作用域恒空不弹），四处接线替换硬编码三参后
    // lockedToastText420 本体保留兼容（420/501 回归不变），558 播放器委托此同一实现不再另起分支。
    fun vaultLockedExitToast569(isVaultScope: Boolean, wasUnlockedSession: Boolean): String = when {
        !isVaultScope -> ""
        wasUnlockedSession -> "保险箱已自动上锁"
        else -> "保险箱已上锁"
    }

    // 第569批：自动锁定设置行「永不」档警告读屏纯逻辑——433 行摘要可见文案已含括号风险说明
    // （「从不自动上锁（…隐私风险自担）」），但 Preference 行本身无 contentDescription（系统行控件读屏只播标题+摘要截断长句），
    // 且 420 PasscodeInputRules 侧 else 分支回「离开保险箱界面后自动上锁」无档位、与 433 归一 60 秒句不一致（仅纯逻辑分叉、无界面接线）。
    // 此口径：永不档读屏回完整警告句（不截断）、其余档位回各自完整摘要（60/300/900 分钟口径同 420/433），非法值按 60 秒归一同源。
    fun autoLockRowContentDescription569(rawSec: Long): String = autoLockSummary420(rawSec)

    // B420_AUTO_LOCK_SUMMARY
    fun autoLockSummary420(rawSec: Long): String {
        val sec420 = VaultAutoLock.normalize(rawSec)
        return when (sec420) {
            0L -> "从不自动上锁（保险箱将一直保持解锁，隐私风险自担）"
            60L -> "离开保险箱界面 1 分钟后自动上锁"
            300L -> "离开保险箱界面 5 分钟后自动上锁"
            900L -> "离开保险箱界面 15 分钟后自动上锁"
            else -> "离开保险箱界面后自动上锁"
        }
    }

    // B423_IS_THROTTLE_ERROR
    fun isThrottleError423(unlockErrorName: String): Boolean = unlockErrorName == "TOO_MANY_ATTEMPTS"

    // B423_THROTTLE_TICKING
    fun throttleTicking423(error: String?, unlockErrorName: String, remainingSeconds: Long): Boolean {
        if (error == null || error.isBlank()) return false
        if (!isThrottleError423(unlockErrorName)) return false
        return remainingSeconds > 0L
    }

    // B423_ERROR_LINE_KIND
    fun errorLineKind423(unlockErrorName: String): String {
        return when (unlockErrorName) {
            "TOO_MANY_ATTEMPTS" -> "throttle"
            "WRONG_PASSCODE", "NONE" -> "wrong"
            else -> "fatal"
        }
    }

    // B423_FIELD_CORRECTED_VISIBLE
    fun correctedFieldVisible423(justCorrected: Boolean, passcodeEmpty: Boolean): Boolean = justCorrected && passcodeEmpty

    // B423_ERROR_ELLIPSES
    fun errorEllipsisText423(error: String?): String {
        if (error == null) return ""
        val t423 = error.trim()
        return if (t423.length > 40) t423.substring(0, 40) + "…" else t423
    }

    // B423_ERROR_TEXT_SIZE_INDEX
    fun errorTextSizeIndex423(): Int = 0

    // 第501批：解锁标题统一纯逻辑——曾自动上锁（everUnlocked420）时标题直接报自动上锁，
    // 冷启动/手动退出锁定只报已上锁；标题唯一承载锁定原因，下方不再另起一行重复（修重复显示）。
    fun lockedTitle501(wasUnlockedSession: Boolean): String =
        if (wasUnlockedSession) "保险箱已自动上锁" else "保险箱已上锁"

    // 第501批：解锁动作可用性纯逻辑——节流期内（remainingSeconds>0）即使有输入也禁止提交，
    // 与 VaultManager.unlock 的 TOO_MANY_ATTEMPTS 闸同口径，避免界面可点但一按就被节流拒绝的矛盾态；
    // 忙碌、已在途、空码同样不可提交（与 shouldSubmitUnlock363 三闸叠加节流闸）。
    fun canSubmitUnlock501(passcodeEmpty: Boolean, busy: Boolean, inFlight: Boolean, throttleRemainingSeconds: Long): Boolean =
        shouldSubmitUnlock363(passcodeEmpty, busy, inFlight) && throttleRemainingSeconds <= 0L

    // 第501批：解锁按钮无障碍状态扩展纯逻辑——节流期明确报等待秒数（与错误行秒数同源 VaultManager.unlockRemainingSeconds），
    // 读屏用户不再只听到可点击却被后台闸拒绝；其余忙碌/空码/可提交口径与第386批一致。
    fun unlockButtonState501(passcodeEmpty: Boolean, busy: Boolean, inFlight: Boolean, throttleRemainingSeconds: Long): String = when {
        busy || inFlight -> "正在解锁"
        throttleRemainingSeconds > 0L -> "请等待 " + throttleRemainingSeconds + " 秒后重试"
        passcodeEmpty -> "请输入暗码"
        else -> "可点击"
    }

    // 第501批：错误行是否应清空暗码框纯逻辑——仅真实失败结算（WRONG_PASSCODE 等非节流错误或初次节流落定）才清框；
    // 节流倒计时每秒刷新错误行（error 变量变化）不得连带清掉用户正在输入的下一轮暗码。
    fun shouldClearPasscodeOnError501(isThrottleTickRefresh: Boolean, hasError: Boolean): Boolean =
        hasError && !isThrottleTickRefresh

    // 第501批：错误行占位高度档纯逻辑——无错误时占位单行「暗码已在输入框清空」行高，避免错误出现/消失时
    // 输入框与按钮上下跳动（布局跳动）；错误行本身仍两行省略不变。
    fun errorSlotReservedLines501(): Int = 1

    // 第580批：创建钮读屏状态纯逻辑——创建钮禁用三因（忙碌、不足下限、两次不一致）仅靠变灰，读屏听不到为何不可点，
    // 与解锁钮 501、改密钮 530 同分工；顺序同创建闸（忙碌优先、长度次之、一致性再次），余报可点击。
    fun createButtonStateDescription580(lengthValid: Boolean, confirmMatches: Boolean, busy: Boolean): String = when {
        busy -> "正在创建"
        !lengthValid -> "暗码至少 6 位"
        !confirmMatches -> "两次输入的暗码不一致"
        else -> "可点击"
    }

    // 第580批：内嵌忙碌圈读屏纯逻辑——创建与解锁钮内忙碌圈此前无讲解名，聚焦只听无名进度圈；
    // 此口径按动作分档恒回整句（与钮可见文案正在创建与正在解锁同词），非忙碌不渲染该圈故不调用。
    fun busyIndicatorContentDescription580(isCreating: Boolean): String = if (isCreating) "正在创建" else "正在解锁"

    // 第580批：解锁字段显隐纯逻辑——解锁屏此前恒密码遮罩无显示切换，输错后须逐字核对无从看清；
    // 与创建屏同口径：visible 为真时字段明文、为假时密码遮罩（粘贴拒绝与下限口径不变）。
    fun unlockFieldPlain580(visible: Boolean): Boolean = visible
}
