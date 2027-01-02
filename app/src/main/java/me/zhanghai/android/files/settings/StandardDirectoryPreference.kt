/*
 * 标准文件夹设置页的一行：继承 SwitchPreferenceCompat（右侧开关显隐），
 * 自定义 widget 布局在开关左侧额外放一个“编辑地址”铅笔按钮。
 */

package me.zhanghai.android.files.settings

import android.content.Context
import androidx.preference.PreferenceViewHolder
import android.text.TextUtils
import android.widget.TextView
import androidx.preference.SwitchPreferenceCompat
import me.zhanghai.android.files.R

class StandardDirectoryPreference(context: Context) : SwitchPreferenceCompat(context) {
    var onEditClickListener: (() -> Unit)? = null

    init {
        widgetLayoutResource = R.layout.standard_directory_preference_widget
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        // 第336批：标题与摘要非空单行省略（与 PathPreference 第262批摘要口径同源），长路径摘要去步进 icon/铅笔/开关不被挤出；空文本不设省略保原样。
        // 第584批：标题与摘要绑定时同步整值读屏（同 541 句式，空串不覆盖既有读屏）
        val titleText = holder.findViewById(android.R.id.title) as? TextView
        if (titleText != null && SettingValueRules.shouldEllipsizeSummary(titleText.text?.toString())) {
            titleText.ellipsize = TextUtils.TruncateAt.END
            titleText.isSingleLine = true
            val title584 = SettingValueRules.summaryRowContentDescription584(titleText.text?.toString())
            if (title584.isNotEmpty()) titleText.contentDescription = title584
        }
        val summaryText = holder.findViewById(android.R.id.summary) as? TextView
        if (summaryText != null && SettingValueRules.shouldEllipsizeSummary(summaryText.text?.toString())) {
            summaryText.ellipsize = TextUtils.TruncateAt.END
            summaryText.isSingleLine = true
            val summary584 = SettingValueRules.summaryRowContentDescription584(summaryText.text?.toString())
            if (summary584.isNotEmpty()) summaryText.contentDescription = summary584
        }

        holder.findViewById(R.id.editButton)?.apply {
            isEnabled = this@StandardDirectoryPreference.isEnabled
            setOnClickListener { onEditClickListener?.invoke() }
        }
    }
}
