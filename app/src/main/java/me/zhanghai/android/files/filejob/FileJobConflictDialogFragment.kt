/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filejob

import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.os.Parcel
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.text.TextUtils
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDialogFragment
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doAfterTextChanged
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import coil.dispose
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.parcelize.Parceler
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.WriteWith
import me.zhanghai.android.files.R
import me.zhanghai.android.files.coil.AppIconPackageName
import me.zhanghai.android.files.compat.requireViewByIdCompat
import me.zhanghai.android.files.databinding.FileJobConflictDialogViewBinding
import me.zhanghai.android.files.file.FileItem
import me.zhanghai.android.files.file.fileSize
import me.zhanghai.android.files.provider.archive.ArchiveLimits
import me.zhanghai.android.files.file.formatShort
import me.zhanghai.android.files.file.iconRes
import me.zhanghai.android.files.file.lastModifiedInstant
import me.zhanghai.android.files.filelist.appDirectoryPackageName
import me.zhanghai.android.files.filelist.supportsThumbnail
import me.zhanghai.android.files.provider.common.isEncrypted
import me.zhanghai.android.files.util.ParcelableArgs
import me.zhanghai.android.files.util.ParcelableState
import me.zhanghai.android.files.util.RemoteCallback
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.util.finish
import me.zhanghai.android.files.util.getArgs
import me.zhanghai.android.files.util.getState
import me.zhanghai.android.files.util.layoutInflater
import me.zhanghai.android.files.util.putArgs
import me.zhanghai.android.files.util.putState
import me.zhanghai.android.files.util.readParcelable
import me.zhanghai.android.files.util.setTextWithSelection
import me.zhanghai.android.files.util.shortAnimTime
import me.zhanghai.android.files.util.showSoftInput

class FileJobConflictDialogFragment : AppCompatDialogFragment() {
    private val args by args<Args>()

    private lateinit var binding: FileJobConflictDialogViewBinding

    private var isListenerNotified = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putState(State(binding.allCheck.isChecked))
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val sourceFile = args.sourceFile
        val targetFile = args.targetFile
        val title = getTitle(sourceFile, targetFile, requireContext())
        val message = getMessage(sourceFile, targetFile, args.type, requireContext())
        val isMerge = isMerge(sourceFile, targetFile)
        val positiveButtonRes = if (isMerge) R.string.merge else R.string.replace
        return MaterialAlertDialogBuilder(requireContext(), theme)
            .setTitle(title)
            .setMessage(message)
            .apply {
                binding = FileJobConflictDialogViewBinding.inflate(context.layoutInflater)
                // 第407批：目标行名位显角色加真实名（二十八字截断保扩展名），角色仍分源与目标不混
                // 第583批：目标行读屏完整名接管在 bindFileItem 之后回填（见下方回填处），此处先显 407 截断标签
                val targetRoleLabel583 = getString(if (isMerge) R.string.file_job_merge_target_name else R.string.file_job_replace_target_name)
                binding.targetNameText.text = ZipArchiveRules.conflictRowLabel407(
                    targetRoleLabel583,
                    targetFile.path.fileName.toString()
                )
                bindFileItem(
                    targetFile, binding.targetIconImage, binding.targetThumbnailImage,
                    binding.targetAppIconBadgeImage, binding.targetBadgeImage,
                    binding.targetDescriptionText
                )
                // 第583批：绑定副行后回填目标行读屏完整名（必须在 bindFileItem 之后，否则副行文本为空）
                binding.targetNameText.contentDescription = ZipArchiveRules.conflictRowContentDescription583(targetRoleLabel583, targetFile.path.fileName.toString(), binding.targetDescriptionText.text?.toString()).ifEmpty { null }
                // 第407批：源行名位同目标行口径（角色加真实名截断），同名冲突下两行名相同而角色不同可分辨
                // 第583批：源行读屏同步完整名口径（与目标行同判，角色在前分辨源与目标）
                val sourceRoleLabel583 = getString(if (isMerge) R.string.file_job_merge_source_name else R.string.file_job_replace_source_name)
                binding.sourceNameText.text = ZipArchiveRules.conflictRowLabel407(
                    sourceRoleLabel583,
                    sourceFile.path.fileName.toString()
                )
                bindFileItem(
                    sourceFile, binding.sourceIconImage, binding.sourceThumbnailImage,
                    binding.sourceAppIconBadgeImage, binding.sourceBadgeImage,
                    binding.sourceDescriptionText
                )
                // 第583批：绑定副行后回填源行读屏完整名（与目标行同序，角色仍在前分辨源与目标）
                binding.sourceNameText.contentDescription = ZipArchiveRules.conflictRowContentDescription583(sourceRoleLabel583, sourceFile.path.fileName.toString(), binding.sourceDescriptionText.text?.toString()).ifEmpty { null }
                binding.showNameLayout.setOnClickListener {
                    val visible = !binding.nameLayout.isVisible
                    binding.showNameArrowImage.animate()
                        .rotation(if (visible) 90f else 0f)
                        .setDuration(shortAnimTime.toLong())
                        .setInterpolator(FastOutSlowInInterpolator())
                        .start()
                    binding.nameLayout.isVisible = visible
                    if (visible) {
                        binding.nameEdit.requestFocus()
                        binding.nameEdit.showSoftInput()
                    }
                }
                val targetFileName = targetFile.path.fileName.toString()
                binding.nameEdit.setTextWithSelection(targetFileName)
                // 第514批：初始未改名态先隐藏重置图标（文案监听注册后每次键入再同步）
                binding.nameLayout.endIconMode = if (ZipArchiveRules.conflictResetIconVisible514(binding.nameEdit.text?.toString(), targetFileName)) com.google.android.material.textfield.TextInputLayout.END_ICON_CUSTOM else com.google.android.material.textfield.TextInputLayout.END_ICON_NONE
                // B438：应用于全部勾选回显到正钮与跳过钮（替换/跳过 · 全部），改名态自动取消勾选后回显消失
                fun refreshConflictButtonLabels438() {
                    // B438：恢复勾选态程序化赋值发生在 dialog 创建前，钮尚不存在时跳过（显示后经 watcher/勾选再刷）
                    val dialogButtons438 = dialog ?: return
                    val hasNewName438 = hasNewName()
                    val allSuffix438 = getString(R.string.file_job_action_all_short)
                    val positiveButton438 = dialogButtons438.requireViewByIdCompat<Button>(android.R.id.button1)
                    val positiveBase438 = getString(if (hasNewName438) R.string.rename else positiveButtonRes)
                    positiveButton438.text = FileJobNotificationRules.conflictButtonLabel438(positiveBase438, binding.allCheck.isChecked, hasNewName438, allSuffix438)
                    val negativeButton438 = dialogButtons438.requireViewByIdCompat<Button>(android.R.id.button2)
                    negativeButton438.text = FileJobNotificationRules.conflictButtonLabel438(getString(R.string.skip), binding.allCheck.isChecked, hasNewName438, allSuffix438)
                }
                binding.allCheck.setOnCheckedChangeListener { _, _ -> refreshConflictButtonLabels438() }
                binding.nameEdit.doAfterTextChanged {
                    // 第514批：重置图标仅已改名态显（纯逻辑 ZipArchiveRules.conflictResetIconVisible514），未改名隐藏不挤输入末段
                    binding.nameLayout.endIconMode = if (ZipArchiveRules.conflictResetIconVisible514(binding.nameEdit.text?.toString(), targetFileName)) com.google.android.material.textfield.TextInputLayout.END_ICON_CUSTOM else com.google.android.material.textfield.TextInputLayout.END_ICON_NONE
                    val hasNewName = hasNewName()
                    binding.allCheck.isEnabled = !hasNewName
                    if (hasNewName) {
                        binding.allCheck.isChecked = false
                    }
                    refreshConflictButtonLabels438()
                }
                binding.nameLayout.setEndIconOnClickListener {
                    binding.nameEdit.setTextWithSelection(targetFileName)
                }
                if (savedInstanceState != null) {
                    binding.allCheck.isChecked = savedInstanceState.getState<State>().isAllChecked
                }
                // B438：旋转恢复勾选态后钮已建（create 已返回前经 watcher 刷新由 onStart 补刷一次）
                binding.root.post { runCatching { refreshConflictButtonLabels438() } }
            }
            .setPositiveButton(positiveButtonRes, ::onDialogButtonClick)
            .setNegativeButton(R.string.skip, ::onDialogButtonClick)
            .setNeutralButton(android.R.string.cancel, ::onDialogButtonClick)
            .create()
            .apply {
                setCanceledOnTouchOutside(false)
                window!!.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
    }

    /** @see me.zhanghai.android.files.filelist.FileListAdapter.onBindViewHolder */
    private fun bindFileItem(
        file: FileItem,
        iconImage: ImageView,
        thumbnailImage: ImageView,
        appIconBadgeImage: ImageView,
        badgeImage: ImageView,
        descriptionText: TextView
    ) {
        val path = file.path
        iconImage.apply {
            isVisible = true
            setImageResource(file.mimeType.iconRes)
        }
        val attributes = file.attributes
        thumbnailImage.apply {
            dispose()
            setImageDrawable(null)
            val supportsThumbnail = file.supportsThumbnail
            isVisible = supportsThumbnail
            if (supportsThumbnail) {
                load(path to attributes) {
                    listener { _, _ -> iconImage.isVisible = false }
                }
            }
        }
        appIconBadgeImage.apply {
            dispose()
            setImageDrawable(null)
            val appDirectoryPackageName = file.appDirectoryPackageName
            val hasAppIconBadge = appDirectoryPackageName != null
            isVisible = hasAppIconBadge
            if (hasAppIconBadge) {
                load(AppIconPackageName(appDirectoryPackageName!!))
            }
        }
        badgeImage.apply {
            val badgeIconRes = if (file.attributesNoFollowLinks.isSymbolicLink) {
                if (file.isSymbolicLinkBroken) {
                    R.drawable.error_badge_icon_18dp
                } else {
                    R.drawable.symbolic_link_badge_icon_18dp
                }
            } else if (file.attributesNoFollowLinks.isEncrypted()) {
                R.drawable.encrypted_badge_icon_18dp
            } else {
                null
            }
            val hasBadge = badgeIconRes != null
            // 第583批：冲突弹窗徽章读屏与列表行 391 同判（弹窗 bindFileItem 此前未设，加密与断链仅靠小图）
            contentDescription = ArchiveLimits.badgeStateDescription391(file.attributes.isDirectory, file.attributesNoFollowLinks.isSymbolicLink && file.isSymbolicLinkBroken, file.attributesNoFollowLinks.isSymbolicLink, file.attributesNoFollowLinks.isEncrypted()).ifEmpty { null }
            isVisible = hasBadge
            if (hasBadge) {
                setImageResource(badgeIconRes!!)
            } else {
                setImageDrawable(null)
            }
        }
        val lastModificationTime = attributes.lastModifiedInstant
            .formatShort(descriptionText.context)
        val size = attributes.fileSize.formatHumanReadable(descriptionText.context)
        val descriptionSeparator = getString(R.string.file_item_description_separator)
        // 第337批：副行单行省略（布局已声明 end 省略与单行，此处绑定层再收口防主题覆盖后多行挤高对比区）
        descriptionText.ellipsize = TextUtils.TruncateAt.END
        descriptionText.isSingleLine = true
        val kindMark428 = ArchiveLimits.entryKindMark428(attributes.isDirectory)
        val sizeLine428 = ArchiveLimits.entrySizeLine428(attributes.fileSize.value, size)
        descriptionText.text = listOf(lastModificationTime, kindMark428, sizeLine428).filter { it.isNotEmpty() }.joinToString(descriptionSeparator)
    }

    private fun onDialogButtonClick(dialog: DialogInterface, which: Int) {
        val action: FileJobConflictAction
        val name: String?
        val all: Boolean
        when (which) {
            DialogInterface.BUTTON_POSITIVE ->
                if (hasNewName()) {
                    action = FileJobConflictAction.RENAME
                    name = binding.nameEdit.text.toString()
                    all = false
                } else {
                    action = FileJobConflictAction.MERGE_OR_REPLACE
                    name = null
                    all = binding.allCheck.isChecked
                }
            DialogInterface.BUTTON_NEGATIVE -> {
                action = FileJobConflictAction.SKIP
                name = null
                all = binding.allCheck.isChecked
            }
            DialogInterface.BUTTON_NEUTRAL -> {
                action = FileJobConflictAction.CANCEL
                name = null
                all = false
            }
            else -> throw AssertionError(which)
        }
        notifyListenerOnce(action, name, all)
        finish()
    }

    private fun hasNewName(): Boolean {
        val name = binding.nameEdit.text.toString()
        if (name.isEmpty()) {
            return false
        }
        val fileName = args.targetFile.path.fileName.toString()
        return name != fileName
    }

    override fun onStart() {
        super.onStart()

        if (binding.root.parent == null) {
            val dialog = requireDialog() as AlertDialog
            dialog.window!!.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
            val scrollView = dialog.requireViewByIdCompat<NestedScrollView>(R.id.scrollView)
            val linearLayout = scrollView.getChildAt(0) as LinearLayout
            linearLayout.addView(binding.root)
        }
    }

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)

        notifyListenerOnce(FileJobConflictAction.CANCELED, null, false)
        finish()
    }

    fun onFinish() {
        notifyListenerOnce(FileJobConflictAction.CANCELED, null, false)
    }

    private fun notifyListenerOnce(action: FileJobConflictAction, name: String?, isAll: Boolean) {
        if (isListenerNotified) {
            return
        }
        args.listener(action, name, isAll)
        isListenerNotified = true
    }

    companion object {
        fun getTitle(sourceFile: FileItem, targetFile: FileItem, context: Context): String {
            val titleRes = if (isMerge(sourceFile, targetFile)) {
                R.string.file_job_merge_title_format
            } else {
                R.string.file_job_replace_title_format
            }
            // 第276批：标题长名经同一截断口径（省略号开头保尾段与短扩展名），完整名在正文文件行可辨。
            return context.getString(titleRes, FileJobConflictRenameRules.conflictTitleName(targetFile.path.fileName.toString()))
        }

        fun getMessage(
            sourceFile: FileItem,
            targetFile: FileItem,
            type: CopyMoveType,
            context: Context
        ): String {
            val messageRes = if (isMerge(sourceFile, targetFile)) {
                type.getResourceId(
                    R.string.file_job_merge_copy_message_format,
                    R.string.file_job_merge_extract_message_format,
                    R.string.file_job_merge_move_message_format
                )
            } else {
                R.string.file_job_replace_message_format
            }
            // 第391批：正文父目录名经既有二十八字截断口径（与标题同源纯逻辑），长路径段全量进正文会撑高弹窗行、完整父目录仍由上层面包屑可辨，短名与恰界原样
            return context.getString(messageRes, me.zhanghai.android.files.filejob.ZipArchiveRules.conflictParentName391(targetFile.path.parent.fileName.toString()))
        }

        private fun isMerge(sourceFile: FileItem, targetFile: FileItem): Boolean {
            val sourceIsDirectory = sourceFile.attributesNoFollowLinks.isDirectory
            val targetIsDirectory = targetFile.attributesNoFollowLinks.isDirectory
            return sourceIsDirectory && targetIsDirectory
        }
    }

    @Parcelize
    class Args(
        val sourceFile: FileItem,
        val targetFile: FileItem,
        val type: CopyMoveType,
        val listener: @WriteWith<ListenerParceler>()
        (FileJobConflictAction, String?, Boolean) -> Unit
    ) : ParcelableArgs {
        object ListenerParceler : Parceler<(FileJobConflictAction, String?, Boolean) -> Unit> {
            override fun create(parcel: Parcel): (FileJobConflictAction, String?, Boolean) -> Unit =
                parcel.readParcelable<RemoteCallback>()!!.let {
                    { action, name, isAll ->
                        it.sendResult(Bundle().putArgs(ListenerArgs(action, name, isAll)))
                    }
                }

            override fun ((FileJobConflictAction, String?, Boolean) -> Unit).write(
                parcel: Parcel,
                flags: Int
            ) {
                parcel.writeParcelable(
                    RemoteCallback {
                        val args = it.getArgs<ListenerArgs>()
                        this(args.action, args.name, args.isAll)
                    }, flags
                )
            }

            @Parcelize
            private class ListenerArgs(
                val action: FileJobConflictAction,
                val name: String?,
                val isAll: Boolean
            ) : ParcelableArgs
        }
    }

    @Parcelize
    private class State(
        val isAllChecked: Boolean
    ) : ParcelableState
}
