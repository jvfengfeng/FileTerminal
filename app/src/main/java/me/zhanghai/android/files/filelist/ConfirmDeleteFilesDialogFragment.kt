/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AppCompatDialogFragment
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.parcelize.Parcelize
import me.zhanghai.android.files.R
import me.zhanghai.android.files.util.ParcelableArgs
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.library.DialogText
import me.zhanghai.android.files.util.getColorByAttr
import me.zhanghai.android.files.util.getQuantityString
import me.zhanghai.android.files.util.putArgs
import me.zhanghai.android.files.util.show

class ConfirmDeleteFilesDialogFragment : AppCompatDialogFragment() {
    private val args by args<Args>()

    private val listener: Listener
        get() = requireParentFragment() as Listener

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val files = args.files
        val dialog = MaterialAlertDialogBuilder(requireContext(), theme)
            .setMessage(message442(files))
            .setPositiveButton("移入回收站") { _, _ -> listener.deleteFiles(files) }
            .setNeutralButton(R.string.file_delete_permanent_option) { _, _ -> listener.deleteFilesPermanently(files) }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        // 第442批：中立钮彻底删除走主题 error 色（DialogText.isDangerousLabel 同口径判定可复用），正钮移入回收站与负钮取消保默认色，深浅均经主题色可辨
        dialog.setOnShowListener {
            val context442 = requireContext()
            val neutral442 = (dialog as? AlertDialog)?.getButton(AlertDialog.BUTTON_NEUTRAL)
            if (neutral442 != null && DialogText.isDangerousLabel(context442.getString(R.string.file_delete_permanent_option))) {
                neutral442.setTextColor(context442.getColorByAttr(com.google.android.material.R.attr.colorError))
            }
        }
        return dialog
    }

    // 第442批：多选正文双去向（中文语境）——单文件沿用含名正文，多选走 DialogText.multiDeleteBody442；非中文语境沿用既有 plurals 句防跨语误显
    private fun message442(files: FileItemSet): String {
        if (files.size > 1) {
            val language442 = resources.configuration.locales.get(0)?.language.orEmpty()
            if (language442 == "zh") {
                val folderCount442 = files.count { it.attributesNoFollowLinks.isDirectory }
                val fileCount442 = files.size - folderCount442
                return DialogText.multiDeleteBody442(files.size, folderCount442, fileCount442)
            }
        }
        // 单文件或非中文：沿用原正文口径（单文件含名28字截断、多选 plurals）
        return if (files.size == 1) {
            val file442 = files.single()
            val messageRes442 = if (file442.attributesNoFollowLinks.isDirectory) R.string.file_delete_message_trash_directory_format else R.string.file_delete_message_trash_file_format
            getString(messageRes442, DialogText.confirmNameText337(file442.name))
        } else {
            val allDirectories442 = files.all { it.attributesNoFollowLinks.isDirectory }
            val allFiles442 = files.none { it.attributesNoFollowLinks.isDirectory }
            val messageRes442 = when {
                allDirectories442 -> R.plurals.file_delete_message_multiple_directories_format
                allFiles442 -> R.plurals.file_delete_message_multiple_files_format
                else -> R.plurals.file_delete_message_multiple_mixed_format
            }
            getQuantityString(messageRes442, files.size, files.size)
        }
    }

    companion object {
        fun show(files: FileItemSet, fragment: Fragment) {
            ConfirmDeleteFilesDialogFragment().putArgs(Args(files)).show(fragment)
        }
    }

    @Parcelize
    class Args(val files: FileItemSet) : ParcelableArgs

    interface Listener {
        fun deleteFiles(files: FileItemSet)
        fun deleteFilesPermanently(files: FileItemSet)
    }
}
