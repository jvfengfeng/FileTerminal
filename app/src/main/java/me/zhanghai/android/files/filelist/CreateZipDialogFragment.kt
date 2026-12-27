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
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.util.putArgs
import me.zhanghai.android.files.util.setTextWithSelection
import me.zhanghai.android.files.util.show

/** 本地文件压缩为 ZIP 对话框（第 67 批）：可选压缩包名，固定 ZIP；重名在 Job 内自动编号。 */
class CreateZipDialogFragment : FileNameDialogFragment() {
    private val args by args<Args>()

    override val listener: Listener
        get() = super.listener as Listener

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
        return dialog
    }

    override val name: String
        get() {
            val base = super.name
            return if (base.endsWith(".zip", ignoreCase = true)) base else base + ".zip"
        }

    override fun isNameValid(name: String): Boolean {
        // 重名不拦截：由 ZipCompressFileJob 落盘时自动编号；空名由 onOk 前的 trim 判空拦截
        if (name.isEmpty()) {
            binding.nameLayout.error = getString(R.string.file_name_error_empty)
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