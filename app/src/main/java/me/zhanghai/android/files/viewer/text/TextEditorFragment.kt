/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.viewer.text

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.SubMenu
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import java8.nio.file.Path
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import me.zhanghai.android.files.R
import me.zhanghai.android.files.databinding.TextEditorFragmentBinding
import me.zhanghai.android.files.ui.ThemedFastScroller
import me.zhanghai.android.files.util.ActionState
import me.zhanghai.android.files.util.DataState
import me.zhanghai.android.files.util.ParcelableArgs
import me.zhanghai.android.files.util.addOnBackPressedCallback
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.util.extraPath
import me.zhanghai.android.files.util.fadeInUnsafe
import me.zhanghai.android.files.util.fadeOutUnsafe
import me.zhanghai.android.files.util.isReady
import me.zhanghai.android.files.util.showToast
import me.zhanghai.android.files.util.viewModels
import java.nio.charset.Charset

class TextEditorFragment : Fragment(), ConfirmReloadDialogFragment.Listener,
    ConfirmCloseDialogFragment.Listener {
    private val args by args<Args>()
    private lateinit var argsFile: Path

    private lateinit var binding: TextEditorFragmentBinding

    private lateinit var menuBinding: MenuBinding

    private val viewModel by viewModels { { TextEditorViewModel(argsFile) } }

    private lateinit var onBackPressedCallback: OnBackPressedCallback

    private var isSettingText = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setHasOptionsMenu(true)

        lifecycleScope.launchWhenStarted {
            onBackPressedCallback = object : OnBackPressedCallback(false) {
                override fun handleOnBackPressed() {
                    ConfirmCloseDialogFragment.show(this@TextEditorFragment)
                }
            }
            launch {
                viewModel.isTextChanged.collect {
                    onBackPressedCallback.isEnabled = viewModel.isTextChanged.value
                }
            }
            addOnBackPressedCallback(onBackPressedCallback)

            launch { viewModel.encoding.collect { onEncodingChanged(it) } }
            launch { viewModel.textState.collect { onTextStateChanged(it) } }
            launch { viewModel.isTextChanged.collect { onIsTextChangedChanged(it) } }
            launch { viewModel.writeFileState.collect { onWriteFileStateChanged(it) } }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View =
        TextEditorFragmentBinding.inflate(inflater, container, false)
            .also { binding = it }
            .root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val argsFile = args.intent.extraPath
        if (argsFile == null) {
            // TODO: Show a toast.
            finish()
            return
        }
        this.argsFile = argsFile

        val activity = requireActivity() as AppCompatActivity
        activity.lifecycleScope.launchWhenCreated {
            activity.setSupportActionBar(binding.toolbar)
            activity.supportActionBar!!.setDisplayHomeAsUpEnabled(true)
        }

        // TODO: Move reload-prevent here so that we can also handle save-as, etc. Or maybe just get
        //  rid of the mPathLiveData in TextEditorViewModel.
        ThemedFastScroller.create(binding.scrollView)
        // Manually save and restore state in view model to avoid TransactionTooLargeException.
        binding.textEdit.isSaveEnabled = false
        val textEditSavedState = viewModel.removeEditTextSavedState()
        if (textEditSavedState != null) {
            binding.textEdit.onRestoreInstanceState(textEditSavedState)
        }
        binding.textEdit.doAfterTextChanged {
            if (isSettingText) {
                return@doAfterTextChanged
            }
            // Might happen if the animation is running and user is quick enough.
            if (viewModel.textState.value !is DataState.Success) {
                return@doAfterTextChanged
            }
            // 第510批：改回与已保存文本逐字一致时回干净（未保存标记与真实内容同源）
            val savedText510 = (viewModel.textState.value as? DataState.Success<String>)?.data ?: ""
            viewModel.isTextChanged.value = TextEncodingRules.isDirtyVsSaved510(binding.textEdit.text?.toString(), savedText510)
            updateLineIndicator421()
        }

        // TODO: Request storage permission if not granted.
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        viewModel.setEditTextSavedState(binding.textEdit.onSaveInstanceState())
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)

        menuBinding = MenuBinding.inflate(menu, inflater)
    }

    override fun onPrepareOptionsMenu(menu: Menu) {
        super.onPrepareOptionsMenu(menu)

        updateSaveMenuItem()
        updateEncodingMenuItems()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        when (item.itemId) {
            R.id.action_save -> {
                save()
                true
            }
            R.id.action_reload -> {
                onReload()
                true
            }
            Menu.FIRST -> {
                viewModel.encoding.value = TextEncodingRules.charsetOrDefault(TextEncodingRules.canonicalCharsetName(item.titleCondensed!!.toString()))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }

    fun onSupportNavigateUp(): Boolean {
        if (onBackPressedCallback.isEnabled) {
            onBackPressedCallback.handleOnBackPressed()
            return true
        }
        return false
    }

    override fun finish() {
        requireActivity().finish()
    }

    private fun onEncodingChanged(encoding: Charset) {
        updateEncodingMenuItems()
        // 第241批：编码变更同步副标题，与菜单勾选同源不另设入口；第390批：副标题兼报保存状态
        if (this::binding.isInitialized) {
            binding.toolbar.subtitle = TextEncodingRules.subtitleWithCap436(encoding.name(), writeStateKey390(), viewModel.isTextChanged.value)
        }
    }

    private fun updateEncodingMenuItems() {
        if (!this::menuBinding.isInitialized) {
            return
        }
        val charsetName = viewModel.encoding.value.name()
        // 第225批：编码菜单项按规范名查找别名情形下可能不在表内；找不到仅不勾选（不强拆崩溃）
        val charsetItem = menuBinding.encodingSubMenu.children
            .find { it.titleCondensed == charsetName }
        charsetItem?.isChecked = true
    }

    private fun onTextStateChanged(state: DataState<String>) {
        updateTitle()
        when (state) {
            is DataState.Loading -> {
                // 第579批：加载圈讲解名先声明后挂（纯逻辑定值，与错误行分工）
                val loadingDesc579 = TextEncodingRules.loadingContentDescription579()
                binding.progress.contentDescription = loadingDesc579
                binding.progress.fadeInUnsafe()
                binding.errorText.fadeOutUnsafe()
                binding.textEdit.fadeOutUnsafe()
            }
            is DataState.Success -> {
                binding.progress.fadeOutUnsafe()
                binding.errorText.fadeOutUnsafe()
                binding.textEdit.fadeInUnsafe()
                if (!viewModel.isTextChanged.value) {
                    setText(state.data)
                }
            }
            is DataState.Error -> {
                state.throwable.printStackTrace()
                binding.progress.fadeOutUnsafe()
                binding.errorText.fadeInUnsafe()
                // 第241批：错误文案经 errorShortText 收口为短文案，长路径与堆摘要不再全量上屏
                binding.errorText.text = TextEncodingRules.errorShortText(state.throwable)
                binding.textEdit.fadeOutUnsafe()
            }
        }
    }

    private fun setText(text: String?) {
        isSettingText = true
        binding.textEdit.setText(text)
        isSettingText = false
        viewModel.isTextChanged.value = false
        updateLineIndicator421()
    }

    private fun updateLineIndicator421() {
        if (!this::binding.isInitialized) return
        val lineCount421 = (binding.textEdit.lineCount.coerceAtLeast(1)).toString()
        val hasText421 = binding.textEdit.text?.isNotEmpty() == true
        // 第510批：行数指示仅就绪可编辑且有文本时显，加载/错误态不显旧计数；编辑区可编辑性同源
        val visible510 = TextEncodingRules.lineIndicatorVisible510(textStateKey510(), hasText421)
        binding.textEdit.isEnabled = TextEncodingRules.isEditable510(textStateKey510())
        binding.lineIndicatorText.text = if (visible510) TextEncodingRules.lineCountLabel421(lineCount421.toInt()) else ""
        binding.lineIndicatorText.isVisible = visible510
    }

    // 第510批：文本状态键映射（供可编辑与行数指示纯逻辑消费，与 writeStateKey390 同风格）
    private fun textStateKey510(): String = when (viewModel.textState.value) {
        is DataState.Success<*> -> "success"
        is DataState.Error<*> -> "error"
        else -> "loading"
    }

    private fun onIsTextChangedChanged(changed: Boolean) {
        updateTitle()
    }

    private fun updateTitle() {
        val fileName = viewModel.file.value.fileName.toString()
        val changed = viewModel.isTextChanged.value
        // 第241批：标题经 displayTitle 手动截断（MaterialToolbar 无省略属性），长名保留扩展名单行，
        // 未改星号仍由 displayTitle 内单独维度拼接；编码副标题与子菜单勾选同源，单处显示当前编码
        requireActivity().title = TextEncodingRules.displayTitle(fileName, changed)
        // 第579批：正文编辑区讲解名与标题同源（截断文件名），读屏聚焦正文可知所编文件
        val bodyDesc579 = TextEncodingRules.editorBodyContentDescription579(fileName)
        binding.textEdit.contentDescription = bodyDesc579
        // 第390批：副标题统一走状态行（编码加保存状态），标题星号仍只由 displayTitle 承载不双显
        binding.toolbar.subtitle = TextEncodingRules.subtitleWithCap436(viewModel.encoding.value.name(), writeStateKey390(), viewModel.isTextChanged.value)
    }

    private fun onReload() {
        if (viewModel.isTextChanged.value) {
            ConfirmReloadDialogFragment.show(this)
        } else {
            reload()
        }
    }

    override fun reload() {
        viewModel.isTextChanged.value = false
        viewModel.reload()
    }

    private fun save() {
        val text = binding.textEdit.text.toString()
        viewModel.writeFile(argsFile, text, requireContext())
    }

    private fun onWriteFileStateChanged(state: ActionState<Pair<Path, String>, Unit>) {
        when (state) {
            is ActionState.Ready, is ActionState.Running -> updateSaveMenuItem()
            is ActionState.Success -> {
                showToast(TextEncodingRules.saveSuccessToast510(viewModel.file.value.fileName?.toString()))
                viewModel.finishWritingFile()
                viewModel.isTextChanged.value = false
            }
            // 第287批：保存失败（含编码不可映射与超限拦截）在此透出类别；
            // FileJob 侧 IO 失败仍由服务弹窗说明，此处以 ErrorMessageRules 收口为短文案，
            // 并保持未保存标记（不回写 isTextChanged=false），用户可改编码或删减后重试。
            is ActionState.Error -> {
                val throwable = state.throwable
                val fileName = viewModel.file.value.fileName?.toString()
                // 第335批：提示内文件名经 displayTitle 截断（28 字保留扩展名），长名不再撑长保存失败 Toast
                showToast(me.zhanghai.android.files.library.ErrorMessageRules.describeFailure("保存", TextEncodingRules.displayTitle(fileName, false), throwable))
                viewModel.finishWritingFile()
            }
        }
    }

    // 第390批：保存状态键纯逻辑映射（running 与 error 各一键，其余回 ready），供副标题状态行消费
    private fun writeStateKey390(): String = when (viewModel.writeFileState.value) {
        is ActionState.Running -> "running"
        is ActionState.Error -> "error"
        else -> "ready"
    }

    private fun updateSaveMenuItem() {
        if (!this::menuBinding.isInitialized) {
            return
        }
        val writeState = viewModel.writeFileState.value
        menuBinding.saveItem.isEnabled = writeState.isReady
        // 第390批：保存图标状态描述与副标题状态同步刷新（禁用三因可读、进度可见）
        menuBinding.saveItem.contentDescription = TextEncodingRules.saveButtonStateDescription390(writeState.isReady, writeState is ActionState.Running)
        if (this::binding.isInitialized) {
            binding.toolbar.subtitle = TextEncodingRules.subtitleWithCap436(viewModel.encoding.value.name(), writeStateKey390(), viewModel.isTextChanged.value)
        }
    }

    @Parcelize
    class Args(val intent: Intent) : ParcelableArgs

    private class MenuBinding private constructor(
        val menu: Menu,
        val saveItem: MenuItem,
        val encodingSubMenu: SubMenu
    ) {
        companion object {
            fun inflate(menu: Menu, inflater: MenuInflater): MenuBinding {
                inflater.inflate(R.menu.text_editor, menu)
                val encodingSubMenu = menu.findItem(R.id.action_encoding).subMenu!!
                for ((charsetName, charset) in Charset.availableCharsets()) {
                    // HACK: Use titleCondensed to store charset name.
                    encodingSubMenu.add(Menu.NONE, Menu.FIRST, Menu.NONE, charset.displayName())
                        .titleCondensed = charsetName
                }
                encodingSubMenu.setGroupCheckable(Menu.NONE, true, true)
                return MenuBinding(menu, menu.findItem(R.id.action_save), encodingSubMenu)
            }
        }
    }
}
