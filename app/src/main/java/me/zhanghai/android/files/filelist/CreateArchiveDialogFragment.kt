/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.RadioGroup
import androidx.annotation.StringRes
import androidx.core.view.isGone
import androidx.fragment.app.Fragment
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.parcelize.Parcelize
import me.zhanghai.android.files.R
import me.zhanghai.android.files.databinding.CreateArchiveDialogBinding
import me.zhanghai.android.files.databinding.NameDialogNameIncludeBinding
import me.zhanghai.android.files.util.ParcelableArgs
import me.zhanghai.android.files.util.hideTextInputLayoutErrorOnTextChange
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.util.putArgs
import me.zhanghai.android.files.util.setTextWithSelection
import me.zhanghai.android.files.util.show
import me.zhanghai.android.files.util.takeIfNotEmpty
import me.zhanghai.android.libarchive.Archive

class CreateArchiveDialogFragment : FileNameDialogFragment() {
    private val args by args<Args>()

    override val binding: Binding
        get() = super.binding as Binding

    override val listener: Listener
        get() = super.listener as Listener

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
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
        binding.typeGroup.setOnCheckedChangeListener { _, _ -> updatePasswordLayoutVisibility() }
        // 第441批：输入带已知后缀时后缀位同步有效后缀（纯逻辑见 FileNameRules.effectiveArchiveSuffix441）
        binding.nameEdit.hideTextInputLayoutErrorOnTextChange(binding.nameLayout)
        binding.nameEdit.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val typedExt441 = when (binding.typeGroup.checkedRadioButtonId) {
                    R.id.zipRadio -> "zip"
                    R.id.tarXzRadio -> "tar.xz"
                    R.id.sevenZRadio -> "7z"
                    else -> ""
                }
                binding.nameLayout.suffixText = me.zhanghai.android.files.util.FileNameRules.effectiveArchiveSuffix441(s.toString(), typedExt441)
            }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        updatePasswordLayoutVisibility()
        return dialog
    }

    @StringRes
    override val titleRes: Int = R.string.file_create_archive_title

    override fun onInflateBinding(inflater: LayoutInflater): NameDialogFragment.Binding =
        Binding.inflate(inflater)

    override val name: String
        get() {
            val extension = when (val checkedId = binding.typeGroup.checkedRadioButtonId) {
                R.id.zipRadio -> "zip"
                R.id.tarXzRadio -> "tar.xz"
                R.id.sevenZRadio -> "7z"
                else -> throw AssertionError(checkedId)
            }
            // 第405批：空主名保持空串走空名拦截（此前拼成纯点后缀绕过判空）
            return me.zhanghai.android.files.util.FileNameRules.withArchiveSuffix409(super.name, extension)
        }

    private val isPasswordSupported: Boolean
        get() = when (val checkedId = binding.typeGroup.checkedRadioButtonId) {
            R.id.zipRadio -> true
            R.id.tarXzRadio, R.id.sevenZRadio -> false
            else -> throw AssertionError(checkedId)
        }

    private fun updatePasswordLayoutVisibility() {
        val supported409 = isPasswordSupported
        // 第409批：不支持加密的格式密码框置灰保留并在原位显说明（此前切到 tar.xz 与 7z 时密码区静默消失且已输密码被无声丢弃，
        // 用户分不清是被隐藏还是加密不可用）；密码文本保留在输入框，回切 zip 恢复可编辑，确认框此时隐藏。
        binding.passwordLayout.isEnabled = supported409
        binding.passwordLayout.helperText = if (supported409) null else getString(R.string.file_create_archive_password_unsupported)
        binding.passwordLayout.isHelperTextEnabled = !supported409
        binding.passwordConfirmLayout.isGone = !supported409
        // 第405批：后缀位随类型单选同步明示最终扩展名（与 name 拼接共源，切换类型即时可见）
        val suffixExt = when (binding.typeGroup.checkedRadioButtonId) {
            R.id.zipRadio -> "zip"
            R.id.tarXzRadio -> "tar.xz"
            R.id.sevenZRadio -> "7z"
            else -> ""
        }
        binding.nameLayout.suffixText = me.zhanghai.android.files.util.FileNameRules.effectiveArchiveSuffix441(binding.nameEdit.text.toString(), suffixExt)
    }

    override fun onOk(name: String) {
        val (format, filter) = when (val checkedId = binding.typeGroup.checkedRadioButtonId) {
            R.id.zipRadio -> Archive.FORMAT_ZIP to Archive.FILTER_NONE
            R.id.tarXzRadio -> Archive.FORMAT_TAR to Archive.FILTER_XZ
            R.id.sevenZRadio -> Archive.FORMAT_7ZIP to Archive.FILTER_NONE
            else -> throw AssertionError(checkedId)
        }
        val passwordText = if (isPasswordSupported) binding.passwordEdit.text!!.toString() else ""
        // 第409批：加密密码二次确认——此前单框输错一字只能等解压失败才知晓且密码未落盘不可找回；
        // 非空密码须与确认框一致才提交（空密码仍走不加密口径，确认框留空不拦），不一致在确认框就地提示不关弹窗。
        if (passwordText.isNotEmpty() && me.zhanghai.android.files.util.FileNameRules.archivePasswordMismatch409(passwordText, binding.passwordConfirmEdit.text!!.toString())) {
            binding.passwordConfirmLayout.error = getString(R.string.file_create_archive_password_mismatch)
            return
        }
        val password = passwordText.takeIfNotEmpty()
        listener.archive(args.files, name, format, filter, password)
    }

    companion object {
        fun show(files: FileItemSet, fragment: Fragment) {
            CreateArchiveDialogFragment().putArgs(Args(files)).show(fragment)
        }
    }

    @Parcelize
    class Args(val files: FileItemSet) : ParcelableArgs

    protected class Binding private constructor(
        root: View,
        nameLayout: TextInputLayout,
        nameEdit: EditText,
        val typeGroup: RadioGroup,
        val passwordLayout: TextInputLayout,
        val passwordEdit: TextInputEditText,
        val passwordConfirmLayout: TextInputLayout,
        val passwordConfirmEdit: TextInputEditText
    ) : NameDialogFragment.Binding(root, nameLayout, nameEdit) {
        companion object {
            fun inflate(inflater: LayoutInflater): Binding {
                val binding = CreateArchiveDialogBinding.inflate(inflater)
                val bindingRoot = binding.root
                val nameBinding = NameDialogNameIncludeBinding.bind(bindingRoot)
                return Binding(
                    bindingRoot, nameBinding.nameLayout, nameBinding.nameEdit, binding.typeGroup,
                    binding.passwordLayout, binding.passwordEdit, binding.passwordConfirmLayout, binding.passwordConfirmEdit
                )
            }
        }
    }

    interface Listener : FileNameDialogFragment.Listener {
        fun archive(files: FileItemSet, name: String, format: Int, filter: Int, password: String?)
    }
}
