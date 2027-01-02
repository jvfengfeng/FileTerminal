/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.settings

import android.os.Build
import android.os.Bundle
import androidx.preference.Preference
import android.text.TextUtils
import android.widget.TextView
import me.zhanghai.android.files.R
import me.zhanghai.android.files.theme.custom.CustomThemeHelper
import me.zhanghai.android.files.theme.custom.ThemeColor
import me.zhanghai.android.files.theme.night.NightMode
import me.zhanghai.android.files.theme.night.NightModeHelper
import me.zhanghai.android.files.ui.PreferenceFragmentCompat
import me.zhanghai.android.files.util.valueCompat

class SettingsPreferenceFragment : PreferenceFragmentCompat() {
    private lateinit var localePreference: LocalePreference
    private lateinit var blackNightPreference: Preference
    // 第411批：外观行引用（主题色与夜间模式摘要随依赖状态刷新，见 refreshAppearanceSummaries411）
    private lateinit var themeColorPreference: Preference
    // B433_AUTO_LOCK_PREF: vault auto lock row reference for summary refresh on tier change
    private var autoLockPreference433: Preference? = null
    // 第504批：编码行引用（当前值摘要随偏好刷新，见 refreshCharsetSummary504）
    private var charsetPreference504: Preference? = null

    override fun onCreatePreferencesFix(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.settings)

        blackNightPreference = preferenceScreen.findPreference(getString(R.string.pref_key_black_night_mode))!!
        // 第239批：按当前夜间模式先同步黑色夜间开关可用性，观察者回调后持续跟随
        blackNightPreference.isEnabled = SettingValueRules.blackNightSwitchEnabled(Settings.NIGHT_MODE.valueCompat.name)
        themeColorPreference = preferenceScreen.findPreference(getString(R.string.pref_key_theme_color))!!
        // B433_AUTO_LOCK_SUMMARY: vault auto lock row gets a custom summary provider so the
        // selected tier reads as the full sentence (including the never tier risk note) instead
        // of the bare entry label from the simple summary provider; persistence and dialog are
        // unchanged because only the summary text rendering is overridden.
        val autoLockPref433 = preferenceScreen.findPreference<Preference>(getString(R.string.pref_key_vault_auto_lock_delay))
        autoLockPreference433 = autoLockPref433
        if (autoLockPref433 != null) {
            // 第569批：自动锁定行补读屏讲解——系统行本身无 contentDescription，永不档括号风险警告在摘要长句截断时读屏亦不可全达；
            // 讲解由 569 纯逻辑与档位同源（回完整摘要，非法值按 60 秒归一），随摘要一同刷新（见 onVaultAutoLockChanged433/refresh）
            // 587CI: Preference 无 contentDescription，纯逻辑保留供行遍历接线（同 541/584 口径由 ellipsizeIn587 统一落到行视图）
            val unused569 = me.zhanghai.android.files.vault.PasscodeInputRules.autoLockRowContentDescription569(
                Settings.VAULT_AUTO_LOCK_DELAY_SEC.valueCompat.trim().toLongOrNull() ?: 60L)
            autoLockPref433.summaryProvider = Preference.SummaryProvider<Preference> {
                SettingValueRules.autoLockSummary433(Settings.VAULT_AUTO_LOCK_DELAY_SEC.valueCompat)
            }
            refreshAutoLockSummary433()
        }
        // 第504批：编码行补当前值摘要（规范化名与 ARCHIVE_FILE_NAME_ENCODING 同源，恢复默认后同步回默认口径）
        charsetPreference504 = preferenceScreen.findPreference<Preference>(getString(R.string.pref_key_archive_file_name_encoding))
        refreshCharsetSummary504()
        refreshAppearanceSummaries411()
        localePreference = preferenceScreen.findPreference(getString(R.string.pref_key_locale))!!
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            localePreference.setApplicationLocalesPre33 = { locales ->
                val activity = requireActivity() as SettingsActivity
                activity.setApplicationLocalesPre33(locales)
            }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        val viewLifecycleOwner = viewLifecycleOwner
        // The following may end up passing the same lambda instance to the observer because it has
        // no capture, and result in an IllegalArgumentException "Cannot add the same observer with
        // different lifecycles" if activity is finished and instantly started again. To work around
        // this, always use an instance method reference.
        // https://stackoverflow.com/a/27524543
        //Settings.THEME_COLOR.observe(viewLifecycleOwner) { CustomThemeHelper.sync() }
        //Settings.MATERIAL_DESIGN_3.observe(viewLifecycleOwner) { CustomThemeHelper.sync() }
        //Settings.NIGHT_MODE.observe(viewLifecycleOwner) { NightModeHelper.sync() }
        //Settings.BLACK_NIGHT_MODE.observe(viewLifecycleOwner) { CustomThemeHelper.sync() }
        Settings.THEME_COLOR.observe(viewLifecycleOwner, this::onThemeColorChanged)
        Settings.MATERIAL_DESIGN_3.observe(viewLifecycleOwner, this::onMaterialDesign3Changed)
        Settings.NIGHT_MODE.observe(viewLifecycleOwner, this::onNightModeChanged)
        Settings.BLACK_NIGHT_MODE.observe(viewLifecycleOwner, this::onBlackNightModeChanged)
        Settings.VAULT_AUTO_LOCK_DELAY_SEC.observe(viewLifecycleOwner, this::onVaultAutoLockChanged433)
        // 第504批：编码偏好变化即刷编码行摘要，与真实偏好一致
        Settings.ARCHIVE_FILE_NAME_ENCODING.observe(viewLifecycleOwner, this::onCharsetChanged504)
    }

    private fun onThemeColorChanged(themeColor: ThemeColor) {
        CustomThemeHelper.sync()
        refreshAppearanceSummaries411()
    }

    private fun onMaterialDesign3Changed(isMaterialDesign3: Boolean) {
        CustomThemeHelper.sync()
        refreshAppearanceSummaries411()
    }

    private fun onNightModeChanged(nightMode: NightMode) {
        NightModeHelper.sync()
        // 第239批：夜间模式关闭时黑色夜间不生效，禁用开关避免误以为切换无效
        blackNightPreference.isEnabled = SettingValueRules.blackNightSwitchEnabled(nightMode.name)
        refreshAppearanceSummaries411()
    }

    private fun onBlackNightModeChanged(blackNightMode: Boolean) {
        CustomThemeHelper.sync()
    }

    // B433_ON_AUTO_LOCK_CHANGED: refresh the vault auto lock row summary after the tier changes.
    // notifyChanged is protected on Preference, so refresh through the public summary setter
    // (which notifies internally and renders through the installed summary provider).
    private fun onVaultAutoLockChanged433(storedSec: String) {
        // 第569批：档位变化时行读屏讲解与摘要一同刷新（永不档警告句同步切换）
        // 587CI 行读屏由 ellipsizeAppearanceRows587 按 569 纯逻辑同源接线（Preference 本身无该属性）
        autoLockPreference433?.summary = SettingValueRules.autoLockSummary433(storedSec)
        ellipsizeAppearanceRows411()
    }

    private fun onCharsetChanged504(storedCharset: String) {
        charsetPreference504?.summary = SettingValueRules.charsetSummary504(storedCharset)
    }

    private fun refreshCharsetSummary504() {
        charsetPreference504?.summary = SettingValueRules.charsetSummary504(Settings.ARCHIVE_FILE_NAME_ENCODING.valueCompat)
    }

    private fun refreshAutoLockSummary433() {
        // 第569批：初装行读屏讲解与摘要一同落档（同 onVaultAutoLockChanged433 口径）
        // 587CI 行读屏由 ellipsizeAppearanceRows587 按 569 纯逻辑同源接线（Preference 本身无该属性）
        autoLockPreference433?.summary = SettingValueRules.autoLockSummary433(Settings.VAULT_AUTO_LOCK_DELAY_SEC.valueCompat)
        ellipsizeAppearanceRows411()
    }

    // 第411批：外观行摘要与实际生效态对齐（纯判定在 SettingValueRules，本函数只做赋值与刷新）——
    // 主题色行 Material3 开启时改显未生效说明（dependency 已禁用行、静态摘要与当前预览色块易误读为仍生效）；
    // 黑色夜间在夜间关闭时改显不生效说明（开关已禁用而摘要仍启用文案）；其余恢复资源静态摘要。
    private fun refreshAppearanceSummaries411() {
        if (!::themeColorPreference.isInitialized) return
        val m3On411 = Settings.MATERIAL_DESIGN_3.valueCompat
        // 第504批：主题色摘要报当前生效色名（与 411 口径同源：序数回退校验、M3 明示默认配色）；色块冻结初始值不再单独误导
        themeColorPreference.summary = SettingValueRules.themeColorSummary504(Settings.THEME_COLOR.valueCompat.ordinal.toString(), ThemeColor.entries.size, m3On411, ThemeColor.entries.getOrNull(Settings.THEME_COLOR.valueCompat.ordinal)?.name)
        // 第584批：主题色行禁用态读屏补当前不可用尾缀（M3 开启时行禁用由 dependency 控制，isEnabled 同源）
        // 587CI: rowContentDescription584 计算保留（行遍历 ellipsizeIn587 按标题落行）；Preference 无 contentDescription 属性
        val unusedTheme584 = SettingValueRules.rowContentDescription584(themeColorPreference.title?.toString(), themeColorPreference.summary?.toString(), themeColorPreference.isEnabled, getString(R.string.settings_row_disabled_584))
        val blackEffective411 = SettingValueRules.blackNightEffective411(Settings.NIGHT_MODE.valueCompat.name)
        blackNightPreference.summary = getString(if (blackEffective411) R.string.settings_black_night_mode_summary else R.string.settings_black_night_mode_summary_inactive)
        // 第584批：黑色夜间行禁用态读屏补尾缀（夜间关闭禁用与摘要不生效说明同源刷新）
        blackNightPreference.isEnabled = SettingValueRules.blackNightSwitchEnabled(Settings.NIGHT_MODE.valueCompat.name)
        val unusedBlack584 = SettingValueRules.rowContentDescription584(blackNightPreference.title?.toString(), blackNightPreference.summary?.toString(), blackNightPreference.isEnabled, getString(R.string.settings_row_disabled_584))
        ellipsizeAppearanceRows411()
    }

    // 第411批：外观设置行标题与摘要单行省略（与 PathPreference 第262批同口径）——
    // 语言展示名等长摘要多行撑高挤压右侧控件与选中标记；绑定后遍历已显示行统一设省略，空文本保原样。
    // PreferenceFragmentCompat 无 Fragment 级行绑定回调，故在 onViewCreated（父类建屏后）与摘要刷新后各走一次免空转。
    private fun ellipsizeAppearanceRows411() {
        val root411 = view ?: return
        ellipsizeIn411(root411)
    }

    private fun ellipsizeIn411(v: android.view.View) {
        if (v is TextView) {
            val idName411 = try { resources.getResourceEntryName(v.id) } catch (e: Exception) { "" }
            if (idName411 == "title" || idName411 == "summary") {
            if (SettingValueRules.shouldEllipsizeRow504(v.text?.toString())) {
                v.ellipsize = TextUtils.TruncateAt.END
                v.isSingleLine = true
                // 第541批：被省略的标题/摘要行补整值读屏（空白不覆盖既有读屏），视觉省略不变
                val full541 = SettingValueRules.rowContentDescription541(v.text?.toString(), null)
                if (full541.isNotEmpty()) v.contentDescription = full541
            }
                // 587CI: 584/569 原写 Preference.contentDescription 无此属性，改行遍历按同行标题同源落行视图
                if (idName411 == "summary") {
                    val parent411 = v.parent as? android.view.ViewGroup
                    var rowTitle411: String? = null
                    if (parent411 != null) {
                        for (j in 0 until parent411.childCount) {
                            val child411 = parent411.getChildAt(j)
                            if (child411 is TextView) {
                                val childName411 = try { resources.getResourceEntryName(child411.id) } catch (e: Exception) { "" }
                                if (childName411 == "title") rowTitle411 = child411.text?.toString()
                            }
                        }
                    }
                    val summary411 = v.text?.toString()
                    val descTheme411 = if (::themeColorPreference.isInitialized && rowTitle411 != null && rowTitle411 == themeColorPreference.title?.toString()) SettingValueRules.rowContentDescription584(rowTitle411, summary411, themeColorPreference.isEnabled, getString(R.string.settings_row_disabled_584)) else ""
                    val descBlack411 = if (::blackNightPreference.isInitialized && rowTitle411 != null && rowTitle411 == blackNightPreference.title?.toString()) SettingValueRules.rowContentDescription584(rowTitle411, summary411, blackNightPreference.isEnabled, getString(R.string.settings_row_disabled_584)) else ""
                    val descAuto411 = if (autoLockPreference433 != null && rowTitle411 != null && rowTitle411 == autoLockPreference433?.title?.toString()) me.zhanghai.android.files.vault.PasscodeInputRules.autoLockRowContentDescription569(Settings.VAULT_AUTO_LOCK_DELAY_SEC.valueCompat.trim().toLongOrNull() ?: 60L) else ""
                    val desc411 = descAuto411.ifEmpty { descBlack411.ifEmpty { descTheme411 } }
                    if (desc411.isNotEmpty()) v.contentDescription = desc411
                }
            }
        }
        if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) ellipsizeIn411(v.getChildAt(i))
        }
    }

    override fun onViewCreated(view: android.view.View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // 第504批：建屏后先刷编码行摘要再走整屏省略（列表项重绑后长路径行亦被覆盖）
        refreshCharsetSummary504()
        ellipsizeAppearanceRows411()
    }

    override fun onResume() {
        super.onResume()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Refresh locale preference summary because we aren't notified for an external change
            // between system default and the locale that's the current system default.
            localePreference.notifyChanged()
        }
        ellipsizeAppearanceRows411()
    }
}
