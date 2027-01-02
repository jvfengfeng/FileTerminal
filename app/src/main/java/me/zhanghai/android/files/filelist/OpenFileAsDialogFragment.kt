/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.app.Dialog
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java8.nio.file.Path
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.WriteWith
import me.zhanghai.android.files.R
import me.zhanghai.android.files.filejob.FileJobNotificationRules
import me.zhanghai.android.files.file.MimeType
import me.zhanghai.android.files.file.asMimeType
import android.widget.TextView
import me.zhanghai.android.files.file.fileProviderUri
import me.zhanghai.android.files.file.guessFromPath
import me.zhanghai.android.files.provider.common.isDirectory as pathIsDirectory
import me.zhanghai.android.files.util.ParcelableArgs
import me.zhanghai.android.files.util.ParcelableParceler
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.util.createViewIntent
import me.zhanghai.android.files.util.extraPath
import me.zhanghai.android.files.util.finish
import me.zhanghai.android.files.util.startActivitySafe
import me.zhanghai.android.files.util.withChooser

class OpenFileAsDialogFragment : AppCompatDialogFragment() {
    private val args by args<Args>()

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder554 = MaterialAlertDialogBuilder(requireContext(), theme)
            // 第252批：标题长文件名走统一截断保扩展名口径，避免单行标题截去尾段扩展名不可分同名文件
            .setTitle(getString(R.string.file_open_as_title_format, FileJobNotificationRules.displaySourceName(args.path.name)))
        // 第554批：现行类型以 Path 本身判目录 + guessFromPath 推断扩展名 MIME，折到六项之一加「（当前类型）」标记（不改选中打开口径）
        val isDirectory554 = runCatching { args.path.pathIsDirectory() }.getOrDefault(false)
        val currentMime554 = if (isDirectory554) MimeType.DIRECTORY.value else MimeType.guessFromPath(args.path.toString()).value
        val currentIndex554 = me.zhanghai.android.files.util.ShareAccessRules.openAsCurrentIndex554(currentMime554, isDirectory554)
        builder554.apply {
            val items = FILE_TYPES.mapIndexed { index554, entry554 ->
                me.zhanghai.android.files.util.ShareAccessRules.openAsItemLabel554(getString(entry554.first), index554, currentIndex554)
            }.toTypedArray<CharSequence>()
            setItems(items) { _, which -> openAs(FILE_TYPES[which].second) }
        }
        val dialog554 = builder554.create()
        // 第554批：可见标题已截断（252批二十八字），给标题 TextView 设未截断原名整句读屏，视觉文案不变
        dialog554.setOnShowListener {
            val titleView554 = dialog554.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)
            titleView554?.contentDescription = me.zhanghai.android.files.util.ShareAccessRules.openAsTitleContentDescription554(args.path.name?.toString())
        }
        return dialog554
    }

    private fun openAs(mimeType: MimeType) {
        // 第148批：按类型打开只读，写权限仅编辑意图另授。
        val intent = args.path.fileProviderUri.createViewIntent(mimeType)
            .apply { extraPath = args.path }
            .withChooser(me.zhanghai.android.files.util.ShareAccessRules.chooserTitle404(args.path.name?.toString(), 1))
        startActivitySafe(intent)
        finish()
    }

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)

        finish()
    }

    companion object {
        private val FILE_TYPES = listOf(
            R.string.file_open_as_type_text to "text/plain",
            R.string.file_open_as_type_image to "image/*",
            R.string.file_open_as_type_audio to "audio/*",
            R.string.file_open_as_type_video to "video/*",
            R.string.file_open_as_type_directory to MimeType.DIRECTORY.value,
            R.string.file_open_as_type_any to "*/*"
        ).map { it.first to it.second.asMimeType() }
    }

    @Parcelize
    class Args(val path: @WriteWith<ParcelableParceler> Path) : ParcelableArgs
}
