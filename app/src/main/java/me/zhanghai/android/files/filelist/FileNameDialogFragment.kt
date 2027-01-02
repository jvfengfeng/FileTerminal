/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import me.zhanghai.android.files.R
import me.zhanghai.android.files.util.asFileNameOrNull
import me.zhanghai.android.files.util.FileNameConflict
import me.zhanghai.android.files.util.ClipboardPasteRules
import me.zhanghai.android.files.util.FileNameRules

abstract class FileNameDialogFragment : NameDialogFragment() {
    // 第529批：ZIP 固定弹窗重名由 Job 自动编号（405 口径），确认门跳过冲突门，其余子类逐字不变
    protected open val nameDialogConflictGate529: Boolean = true
    private var baseHelper592: CharSequence? = null
    private var baseHelperCaptured592: Boolean = false

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog529 = super.onCreateDialog(savedInstanceState)
        binding.nameEdit.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { refreshOkEnabled529() }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        return dialog529
    }

    override fun onNameDialogShown() { refreshOkEnabled529() }

    // 第529批结论由 FileNameRules.nameDialogCanSubmit529 与既有 isNameValid 同源判定（候选名取 name getter 与提交一致）
    private fun refreshOkEnabled529() {
        val button529 = (dialog as? AlertDialog)?.getButton(AlertDialog.BUTTON_POSITIVE) ?: return
        val candidate529 = try { name } catch (e: Exception) { binding.nameEdit.text.toString() }
        val conflict529 = nameDialogConflictGate529 && listener.hasFileWithNameExcluding(candidate529, initialName)
        val canSubmit592 = FileNameRules.nameDialogCanSubmit529(candidate529, initialName, conflict529)
        button529.isEnabled = canSubmit592
        // 第592批：助手行显当前不可提交原因（纯逻辑见 FileNameRules.nameDialogHelperText592），可提交时恢复子类既有提示（如新建文件扩展名助手行）
        val helper592 = FileNameRules.nameDialogHelperText592(candidate529, initialName, conflict529)
        if (!baseHelperCaptured592) { baseHelper592 = binding.nameLayout.helperText; baseHelperCaptured592 = true }
        binding.nameLayout.helperText = if (helper592.isNotEmpty()) helper592 else baseHelper592
        binding.nameLayout.isHelperTextEnabled = binding.nameLayout.helperText != null
        button529.contentDescription = if (canSubmit592) null else getString(R.string.file_name_confirm_unavailable_reason)
    }
    override val listener: Listener
        get() = super.listener as Listener

    // 第 159 批：提交与校验共用归一后名称（多行粘贴折空格、超长截断），避免校验通过却把原始多行文本送入 Job
    override val name: String
        get() = ClipboardPasteRules.toSingleLineName(super.name)

    override fun isNameValid(name: String): Boolean {
        // 第 159 批：粘贴多行/超长文本时先折叠空白并截断再走既有校验（原多行名仅提示无效、超长仅报错）
        val normalizedName = ClipboardPasteRules.toSingleLineName(name)
        if (normalizedName.isEmpty()) {
            binding.nameLayout.error = getString(R.string.file_name_error_empty)
            return false
        }
        if (!super.isNameValid(normalizedName)) {
            return false
        }
        // 第405批：控制字符与分隔符分词提示——不可见字符用控制字符专属文案，分隔符与保留名沿用无效文件名。
        if (FileNameConflict.hasControlChar(name)) {
            binding.nameLayout.error = getString(R.string.file_name_error_control_char)
            return false
        }
        if (name.asFileNameOrNull() == null) {
            binding.nameLayout.error = getString(R.string.file_name_error_invalid)
            return false
        }
        if (FileNameRules.isTooLong(name)) {
            binding.nameLayout.error = getString(R.string.file_name_error_too_long)
            return false
        }
        val listener = listener
        // 第314批：单文件改名排除自身旧名（initialName 为改名前名），仅大小写变化不再自撞误报已存在；新建 initialName 为 null 逐值不变
        if (listener.hasFileWithNameExcluding(name, initialName)) {
            binding.nameLayout.error = getString(R.string.file_name_error_already_exists)
            return false
        }
        return true
    }

    interface Listener : NameDialogFragment.Listener {
        fun hasFileWithName(name: String): Boolean

        // 第314批：排除自身旧名后的重名判定（默认回退全量判定，存量实现逐值不变）；改名弹窗传 initialName 实现仅大小写放行
        fun hasFileWithNameExcluding(name: String, ownName: String?): Boolean = hasFileWithName(name)
    }
}
