package me.zhanghai.android.files.vault

/** 修改暗码结果：区分成功、旧暗码错误、新暗码太短、新旧相同、未解锁/无保险箱、节流中与写盘失败。 */
enum class VaultChangePasscodeResult {
    SUCCESS, WRONG_OLD_PASSCODE, NEW_TOO_SHORT, SAME_AS_OLD,
    NOT_UNLOCKED_OR_NO_VAULT, TOO_MANY_ATTEMPTS, WRITE_FAILED
}

/** 修改暗码纯校验逻辑：新暗码长度、新旧是否相同、两次新暗码是否一致（无 Android 依赖，可单测）。 */
object PasscodeChange {
    const val MIN_LENGTH = 6

    fun validateInputs(oldPasscode: String, newPasscode: String, confirmPasscode: String): ChangeFormError? = when {
        !isValidNew(newPasscode) -> ChangeFormError.NEW_TOO_SHORT
        oldPasscode == newPasscode -> ChangeFormError.SAME_AS_OLD
        newPasscode != confirmPasscode -> ChangeFormError.CONFIRM_MISMATCH
        else -> null
    }

    fun isValidNew(newPasscode: String): Boolean = newPasscode.length >= MIN_LENGTH


    // 第530批：改密确认门纯逻辑——正按钮此前恒可点（仅 busy 门)，空输入/太短/不一致全靠点击后正文下方错误行才知晓，
    // 与同类零动作假报分叉；此口径与 validateInputs 三闸逐字同源（新长≥6、新旧不同、两次一致），任一不成立恒假。
    fun canSubmitChange530(oldPasscode: String, newPasscode: String, confirmPasscode: String): Boolean =
        validateInputs(oldPasscode, newPasscode, confirmPasscode) == null
    // 第530批：新暗码长度实时提示纯逻辑——标签经 268 去重后不再内嵌长度，输数位时无即时反馈须先点了才知晓；
    // 此口径仅非空且不足下限时回错误行文案（与创建页 268 长度行、字段提交后 formError 同词），空时回空串不占行。
    fun newPasscodeTooShortLine530(newPasscode: String): String =
        if (newPasscode.isNotEmpty() && !isValidNew(newPasscode)) "新暗码至少 6 位" else ""
    // 第530批：改密确认钮读屏状态纯逻辑——禁用仅靠变灰读屏听不到原因；此口径忙碌报正在修改，
    // 不可提交按 validateInputs 首个失败闸顺序报具体原因（太短→相同→不一致），余报可点击（与 501 解锁钮同分工）。
    fun changeButtonStateDescription530(oldPasscode: String, newPasscode: String, confirmPasscode: String, busy: Boolean): String = when {
        busy -> "正在修改"
        !isValidNew(newPasscode) -> "新暗码至少 6 位"
        oldPasscode == newPasscode -> "新暗码不能与旧暗码相同"
        newPasscode != confirmPasscode -> "两次输入的新暗码不一致"
        else -> "可点击"
    }
    enum class ChangeFormError { NEW_TOO_SHORT, SAME_AS_OLD, CONFIRM_MISMATCH }
}
