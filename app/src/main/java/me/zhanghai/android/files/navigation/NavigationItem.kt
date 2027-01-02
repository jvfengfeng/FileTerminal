/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.navigation

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import java8.nio.file.Path
import me.zhanghai.android.files.compat.getDrawableCompat

abstract class NavigationItem {
    abstract val id: Long

    fun getIcon(context: Context): Drawable = context.getDrawableCompat(iconRes!!)

    @get:DrawableRes
    protected abstract val iconRes: Int?

    abstract fun getTitle(context: Context): String

    open fun getSubtitle(context: Context): String? = null

    // 第248批：抽屉存储区同卷去重键（无本地卷路径的入口恒保留，见 NavigationItems 组合口径）。
    // 第552批：抽屉行完整读屏纯逻辑——抽屉行标题/副行走 navigation_item.xml 单行 ellipsize=end，
    // 长书签名、存储卷全路径副行、长标准目录多地址尾段被尾截后只剩可见前缀，读屏逐行只听截断形无法
    // 区分同名异址/同卷长路径；且选中态仅靠背景高亮、读屏不报当前项。此口径拼「标题（完整原值），副行（完整原值），当前选中」同源整句，
    // 标题/副行各段 trim、空段省略；存储卷卷名由 getName（卷描述）传入与标题同值时仅拼一份不双报，
    // 带选中标记时后加「，当前选中」与 payload checked 态同源。调用方由 Adapter 以 getTitle/getSubtitle/getName/isChecked 同源传入，视觉单行省略不变。
    fun rowContentDescription552(title: String?, subtitle: String?, checked: Boolean): String =
        rowContentDescription552Pure(title, subtitle, checked)

    companion object {
        // 第590批CI修复：552 纯逻辑本无实例状态，恢复伴生对象静态入口供单测与 Adapter 同源调用；
        // 实例方法委托同一实现，行为与 552 既有断言逐字不变
        fun rowContentDescription552Pure(title: String?, subtitle: String?, checked: Boolean): String {
            val t552 = title?.trim().orEmpty()
            val s552 = subtitle?.trim().orEmpty()
            val parts552 = ArrayList<String>()
            if (t552.isNotEmpty()) parts552.add(t552)
            if (s552.isNotEmpty() && s552 != t552) parts552.add(s552)
            if (checked) parts552.add("当前选中")
            return parts552.joinToString("，")
        }
    }

    open fun volumePathForDedup(): String? = null

    open fun isChecked(listener: Listener): Boolean = false

    abstract fun onClick(listener: Listener)

    open fun onLongClick(listener: Listener): Boolean = false

    interface Listener {
        val currentPath: Path
        fun navigateTo(path: Path)
        fun navigateToRoot(path: Path)
        fun launchIntent(intent: Intent)
        fun closeNavigationDrawer()
    }
}
