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


    enum class ChangeFormError { NEW_TOO_SHORT, SAME_AS_OLD, CONFIRM_MISMATCH }
}
