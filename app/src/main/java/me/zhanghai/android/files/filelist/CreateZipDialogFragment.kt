/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.os.Bundle
import androidx.fragment.app.Fragment
import kotlinx.parcelize.Parcelize
import me.zhanghai.android.files.R
import me.zhanghai.android.files.util.ParcelableArgs
import me.zhanghai.android.files.util.asFileNameOrNull
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.util.putArgs
import me.zhanghai.android.files.util.setTextWithSelection
import me.zhanghai.android.files.util.show

/** 本地文件压缩为 ZIP 对话框（第 67 批）：可选压缩包名，固定 ZIP；重名在 Job 内自动编号。 */
class CreateZipDialogFragment : FileNameDialogFragment() {
    private val args by args<Args>()

    override val listener: Listener
        get() = super.listener as Listener

    // 第529批：重名走 Job 自动编号，不受确认门冲突拦截（405 口径不变）
    override val nameDialogConflictGate529: Boolean = false

    override val titleRes: Int = R.string.file_create_zip_title

    override fun onCreateDialog(savedInstanceState: Bundle?): android.app.Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        if (savedInstanceState == null) {
            val files = args.files
            var name: String? = null
            if (files.size == 1) {
                name = files.single().path.fileName.toString()
            } else {
                val parent = files.mapTo(mutableSetOf()) { it.path.parent }.singleOrNull()
                if (parent != null && parent.nameCount > 0) {
                    name = parent.fileName.toString()
                }
            }
            name?.let { binding.nameEdit.setTextWithSelection(it) }
        }
        // 第405批：固定 zip 后缀在后缀位明示；第514批：带文本监听随键入同步有效后缀（纯逻辑见 FileNameRules.fixedZipEffectiveSuffix514，与 441 同源）
        binding.nameLayout.suffixText = me.zhanghai.android.files.util.FileNameRules.archiveSuffix405("zip")
        binding.nameEdit.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.nameLayout.suffixText = me.zhanghai.android.files.util.FileNameRules.fixedZipEffectiveSuffix514(s.toString())
            }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        return dialog
    }

    override val name: String
        get() {
            val base = super.name
            // 第405批：空主名经 withArchiveSuffix405 保持空串留在空名拦截里，不再拼成纯点zip绕过校验
            return if (base.endsWith(".zip", ignoreCase = true)) base else me.zhanghai.android.files.util.FileNameRules.withArchiveSuffix405(base, "zip")
        }

    override fun isNameValid(name: String): Boolean {
        // 第405批：非法与过长名在对话框拦截（此前只判空、脏名直达 Job 才失败）；重名仍不拦截由 Job 自动编号
        if (name.isEmpty()) {
            binding.nameLayout.error = getString(R.string.file_name_error_empty)
            return false
        }
        // 第405批：控制字符用专属文案，与父类分词口径一致
        if (me.zhanghai.android.files.util.FileNameConflict.hasControlChar(name)) {
            binding.nameLayout.error = getString(R.string.file_name_error_control_char)
            return false
        }
        if (name.asFileNameOrNull() == null) {
            binding.nameLayout.error = getString(R.string.file_name_error_invalid)
            return false
        }
        if (me.zhanghai.android.files.util.FileNameRules.isTooLong(name)) {
            binding.nameLayout.error = getString(R.string.file_name_error_too_long)
            return false
        }
        return true
    }

    override fun onOk(name: String) {
        listener.compressToZip(args.files, name)
    }

    companion object {
        fun show(files: FileItemSet, fragment: Fragment) {
            CreateZipDialogFragment().putArgs(Args(files)).show(fragment)
        }
    }

    @Parcelize
    class Args(val files: FileItemSet) : ParcelableArgs

    interface Listener : FileNameDialogFragment.Listener {
        fun compressToZip(files: FileItemSet, name: String)
    }
}