/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import me.zhanghai.android.files.R
import me.zhanghai.android.files.util.asFileNameOrNull
import me.zhanghai.android.files.util.FileNameConflict
import me.zhanghai.android.files.util.FileNameRules

abstract class FileNameDialogFragment : NameDialogFragment() {
    override val listener: Listener
        get() = super.listener as Listener

    override fun isNameValid(name: String): Boolean {
        if (!super.isNameValid(name)) {
            return false
        }
        if (name.isEmpty()) {
            binding.nameLayout.error = getString(R.string.file_name_error_empty)
            return false
        }
        if (name.asFileNameOrNull() == null || FileNameConflict.hasControlChar(name)) {
            // 第147批：控制字符（<0x20，含内嵌 tab）与非法名同提示拦截（VaultBatchRename/本地批量重命名同口径）；
            // trim 只去首尾，内嵌控制符原直达 Job 抛 ENAMETOOLONG/错误流。
            binding.nameLayout.error = getString(R.string.file_name_error_invalid)
            return false
        }
        if (FileNameRules.isTooLong(name)) {
            binding.nameLayout.error = getString(R.string.file_name_error_too_long)
            return false
        }
        val listener = listener
        if (listener.hasFileWithName(name)) {
            binding.nameLayout.error = getString(R.string.file_name_error_already_exists)
            return false
        }
        return true
    }

    interface Listener : NameDialogFragment.Listener {
        fun hasFileWithName(name: String): Boolean
    }
}
