/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.navigation

import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.util.removeFirst
import me.zhanghai.android.files.util.valueCompat

object BookmarkDirectories {
    // 第 161 批：返回是否实际新增。同一路径同自定义名已存在时不重复添加（避免书签列表刷屏），
    // 同路径不同自定义名仍视为不同书签保留既有兼容口径。
    fun add(bookmarkDirectory: BookmarkDirectory): Boolean {
        val current = Settings.BOOKMARK_DIRECTORIES.valueCompat
        val existingPairs = current.map { bookmark -> Pair(bookmark.path.toString(), bookmark.customName) }
        val alreadyPresent = BookmarkEntryRules.contains(existingPairs, bookmarkDirectory.path.toString(), bookmarkDirectory.customName)
        if (alreadyPresent) return false
        val bookmarkDirectories = current.toMutableList()
            .apply { add(bookmarkDirectory) }
        Settings.BOOKMARK_DIRECTORIES.putValue(bookmarkDirectories)
        return true
    }

    fun move(fromPosition: Int, toPosition: Int) {
        val bookmarkDirectories = Settings.BOOKMARK_DIRECTORIES.valueCompat.toMutableList()
            .apply { add(toPosition, removeAt(fromPosition)) }
        Settings.BOOKMARK_DIRECTORIES.putValue(bookmarkDirectories)
    }

    fun replace(bookmarkDirectory: BookmarkDirectory) {
        val bookmarkDirectories = Settings.BOOKMARK_DIRECTORIES.valueCompat.toMutableList()
            .apply { this[indexOfFirst { it.id == bookmarkDirectory.id }] = bookmarkDirectory }
        Settings.BOOKMARK_DIRECTORIES.putValue(bookmarkDirectories)
    }

    fun remove(bookmarkDirectory: BookmarkDirectory) {
        val bookmarkDirectories = Settings.BOOKMARK_DIRECTORIES.valueCompat.toMutableList()
            .apply { removeFirst { it.id == bookmarkDirectory.id } }
        Settings.BOOKMARK_DIRECTORIES.putValue(bookmarkDirectories)
    }
}
