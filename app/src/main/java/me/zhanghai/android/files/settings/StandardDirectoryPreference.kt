/*
 * 标准文件夹设置页的一行：继承 SwitchPreferenceCompat（右侧开关显隐），
 * 自定义 widget 布局在开关左侧额外放一个“编辑地址”铅笔按钮。
 */

package me.zhanghai.android.files.settings

import android.content.Context
import android.view.View
import androidx.preference.PreferenceViewHolder
import androidx.preference.SwitchPreferenceCompat
import me.zhanghai.android.files.R

class StandardDirectoryPreference(context: Context) : SwitchPreferenceCompat(context) {
    var onEditClickListener: (() -> Unit)? = null

    init {
        widgetLayoutResource = R.layout.standard_directory_preference_widget
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        holder.findViewById(R.id.editButton)?.apply {
            isEnabled = this@StandardDirectoryPreference.isEnabled
            setOnClickListener { onEditClickListener?.invoke() }
        }
    }
}
