/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import me.zhanghai.android.files.R
import me.zhanghai.android.files.app.application

// 第194批：构建剪贴板 ClipData 并按敏感口径加标记。API33+ 的 EXTRA_IS_SENSITIVE 须在新建 ClipData 后写 description extras；低版本无能力时静默跳过。
private fun buildClipboardData(value: CharSequence, sensitive: Boolean, sdkInt: Int): ClipData {
    val data = ClipData.newPlainText(null, value)
    if (ClipboardPasteRules.shouldWriteSensitiveExtra(sdkInt, sensitive)) {
        val extras = android.os.PersistableBundle()
        extras.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
        data.description.extras = extras
    }
    return data
}

var ClipboardManager.primaryText: CharSequence
    // 第 159 批：空剪贴板或当前条目无可强制文本时返回空串而非 !! 崩溃
    get() = primaryClip?.firstOrNull()?.coerceToText(application) ?: ""
    set(value) {
        setPrimaryClip(buildClipboardData(value, false, android.os.Build.VERSION.SDK_INT))
    }

private const val TOAST_COPIED_TEXT_MAX_LENGTH = 40

fun ClipboardManager.copyText(text: CharSequence, context: Context, sensitive: Boolean = false) {
    setPrimaryClip(buildClipboardData(text, sensitive, android.os.Build.VERSION.SDK_INT))
    var copiedText = text
    var ellipsized = false
    if (copiedText.length > TOAST_COPIED_TEXT_MAX_LENGTH) {
        copiedText = copiedText.subSequence(0, TOAST_COPIED_TEXT_MAX_LENGTH)
        ellipsized = true
    }
    val indexOfFirstNewline = copiedText.indexOf('\n')
    if (indexOfFirstNewline != -1) {
        val indexOfSecondNewline = copiedText.indexOf('\n', indexOfFirstNewline + 1)
        if (indexOfSecondNewline != -1) {
            copiedText = copiedText.subSequence(0, indexOfSecondNewline)
            ellipsized = true
        }
    }
    if (ellipsized) {
        copiedText = "$copiedText…"
    }
    context.showToast(context.getString(R.string.copied_to_clipboard_format, copiedText))
}
