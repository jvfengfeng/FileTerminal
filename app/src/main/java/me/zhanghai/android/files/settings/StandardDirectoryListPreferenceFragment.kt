/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.settings

import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import java8.nio.file.Path
import java8.nio.file.Paths
import me.zhanghai.android.files.R
import me.zhanghai.android.files.filelist.FileListActivity
import me.zhanghai.android.files.compat.getDrawableCompat
import me.zhanghai.android.files.compat.setTintCompat
import me.zhanghai.android.files.navigation.StandardDirectoriesLiveData
import me.zhanghai.android.files.navigation.StandardDirectory
import me.zhanghai.android.files.navigation.StandardDirectoryPaths
import me.zhanghai.android.files.navigation.getExternalStorageDirectory
import me.zhanghai.android.files.ui.PreferenceFragmentCompat
import me.zhanghai.android.files.util.getColorByAttr
import me.zhanghai.android.files.util.valueCompat

class StandardDirectoryListPreferenceFragment : PreferenceFragmentCompat(),
    Preference.OnPreferenceClickListener {

    /** 地址编辑对话框显示期间，“选择文件夹”返回后把路径追加为新的一行。 */
    private var pendingAddRow: ((String) -> Unit)? = null

    private val pickDirectoryLauncher = registerForActivityResult(
        FileListActivity.PickDirectoryContract()
    ) { path: Path? ->
        if (path != null) {
            pendingAddRow?.invoke(path.toString())
        }
    }

    override fun onCreatePreferencesFix(
        savedInstanceState: Bundle?,
        rootKey: String?
    ) {}

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        StandardDirectoriesLiveData.observe(viewLifecycleOwner) { onStandardDirectoriesChanged(it) }
    }

    private fun onStandardDirectoriesChanged(
        standardDirectories: List<StandardDirectory>
    ) {
        val context = requireContext()
        var preferenceScreen = preferenceScreen
        if (preferenceScreen == null) {
            preferenceScreen = preferenceManager.createPreferenceScreen(context)
            setPreferenceScreen(preferenceScreen)
        }
        preferenceScreen.removeAll()

        // 顶部操作说明
        preferenceScreen.addPreference(Preference(context).apply {
            key = KEY_HINT
            isPersistent = false
            isSelectable = false
            summary = context.getString(R.string.settings_standard_directory_edit_hint)
        })

        val secondaryTextColor = context.getColorByAttr(android.R.attr.textColorSecondary)
        for (standardDirectory in standardDirectories) {
            val preference = StandardDirectoryPreference(context).apply {
                key = standardDirectory.key
                isPersistent = false
                onPreferenceClickListener = this@StandardDirectoryListPreferenceFragment
                onEditClickListener = { showEditAddressesDialog(standardDirectory) }
            }
            preference.apply {
                icon = context.getDrawableCompat(standardDirectory.iconRes).apply {
                    mutate()
                    setTintCompat(secondaryTextColor)
                }
                title = standardDirectory.getTitle(context)
                summary = StandardDirectoryPaths.displaySummary336(StandardDirectoryPaths.getPaths(standardDirectory.key))
                isChecked = standardDirectory.isEnabled
            }
            preferenceScreen.addPreference(preference)
        }
    }

    override fun onPreferenceClick(preference: Preference): Boolean {
        preference as StandardDirectoryPreference
        val id = preference.key
        val isEnabled = preference.isChecked
        val settingsList = Settings.STANDARD_DIRECTORY_SETTINGS.valueCompat.toMutableList()
        val index = settingsList.indexOfFirst { it.id == id }
        if (index != -1) {
            settingsList[index] = settingsList[index].copy(isEnabled = isEnabled)
        } else {
            val standardDirectory = StandardDirectoriesLiveData.valueCompat.find { it.key == id }!!
            settingsList += standardDirectory.toSettings().copy(isEnabled = isEnabled)
        }
        Settings.STANDARD_DIRECTORY_SETTINGS.putValue(settingsList)
        return true
    }

    /** 编辑某个标准文件夹的地址：支持添加/移除多个目录地址，也可恢复默认地址。 */
    private fun showEditAddressesDialog(standardDirectory: StandardDirectory) {
        val context = requireContext()
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val rows = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun addRow(path: String) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val edit = EditText(context).apply {
                setText(path)
                hint = context.getString(R.string.settings_standard_directory_path_hint)
                isSingleLine = true
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                setSelection(text.length)
            }
            row.addView(
                edit,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            val remove = ImageButton(context).apply {
                setImageResource(R.drawable.delete_icon_control_normal_24dp)
                background = null
                contentDescription = context.getString(R.string.settings_standard_directory_remove_path)
                setOnClickListener {
                    rows.removeView(row)
                    // 至少保留一行输入框，避免全部删空后无法继续添加
                    if (rows.childCount == 0) {
                        addRow("")
                    }
                }
            }
            row.addView(remove, LinearLayout.LayoutParams(dp(40), dp(40)))
            rows.addView(
                row,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        StandardDirectoryPaths.getPaths(standardDirectory.key).forEach { addRow(it) }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        container.addView(TextView(context).apply {
            text = context.getString(R.string.settings_standard_directory_paths_hint)
            setTextColor(context.getColorByAttr(android.R.attr.textColorSecondary))
            textSize = 13f
        })
        val scroll = ScrollView(context).apply {
            addView(rows)
        }
        container.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(210))
        )
        val addButton = Button(context).apply {
            text = context.getString(R.string.settings_standard_directory_add_path)
            setOnClickListener {
                addRow("")
                scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
            }
        }
        val pickButton = Button(context).apply {
            text = context.getString(R.string.settings_standard_directory_pick_folder)
            setOnClickListener {
                try {
                    pickDirectoryLauncher.launch(Paths.get(getExternalStorageDirectory("")))
                } catch (e: Exception) {
                    Toast.makeText(
                        context, R.string.settings_standard_directory_pick_failed, Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        // 第336批：窄屏竖排添加与选择文件夹两按钮，避免宽按钮并排溢出对话框右界（宽屏仍横排，按钮文案与动作不变）
        val screenWidthDp = context.resources.displayMetrics.widthPixels / density.coerceAtLeast(1f)
        val buttonsRow = LinearLayout(context).apply {
            orientation = if (screenWidthDp < 360f) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            addView(
                addButton,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            addView(
                pickButton,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        container.addView(
            buttonsRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        val resetButton = Button(context).apply {
            text = context.getString(R.string.settings_standard_directory_reset_default)
            setOnClickListener {
                rows.removeAllViews()
                addRow(StandardDirectoryPaths.defaultPath(standardDirectory.key))
            }
        }
        container.addView(
            resetButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        pendingAddRow = { path ->
            addRow(path)
            scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
        }

        AlertDialog.Builder(context)
            .setTitle(
                // 第336批：对话框标题长名经纯逻辑截尾（28 字界），长自定义名不再撑出框外挤压确定与取消按钮
                StandardDirectoryPaths.dialogTitle336(
                    context.getString(R.string.settings_standard_directory_edit_title, "").removeSuffix(" · ").trim(),
                    standardDirectory.getTitle(context)
                )
            )
            .setView(container)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val paths = ArrayList<String>()
                for (i in 0 until rows.childCount) {
                    val row = rows.getChildAt(i) as ViewGroup
                    val edit = row.getChildAt(0) as EditText
                    val value = edit.text.toString().trim()
                    if (value.isNotEmpty()) {
                        paths.add(value)
                    }
                }
                StandardDirectoryPaths.setPaths(standardDirectory.key, paths)
                Toast.makeText(
                    context, R.string.settings_standard_directory_saved, Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .setOnDismissListener { pendingAddRow = null }
            .show()
    }

    companion object {
        private const val KEY_HINT = "hint"
    }
}
