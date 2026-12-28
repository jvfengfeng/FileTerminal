/*
 * Copyright (c) 2023 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

enum class FileViewType {
    LIST,
    GRID
}

/** 第 118 批：文件列表视图/排序恢复口径（纯逻辑）。枚举序数恢复：越界/空/非法一律回退默认（LIST、正常例 NAME+ASCENDING+文件夹优先），与 EnumSettingLiveData.getValue 越界回默认同口径；旧版本存的序数变化不崩。 */
object FileViewSortRestore {
    fun restoreViewType(ordinal: Int?): FileViewType =
        enumValues<FileViewType>().getOrNull(ordinal ?: -1) ?: FileViewType.LIST

    fun restoreSortBy(ordinal: Int?): FileSortOptions.By =
        enumValues<FileSortOptions.By>().getOrNull(ordinal ?: -1) ?: FileSortOptions.By.NAME

    fun restoreSortOrder(ordinal: Int?): FileSortOptions.Order =
        enumValues<FileSortOptions.Order>().getOrNull(ordinal ?: -1) ?: FileSortOptions.Order.ASCENDING

    fun restoreSortOptions(byOrdinal: Int?, orderOrdinal: Int?, isDirectoriesFirst: Boolean): FileSortOptions =
        FileSortOptions(restoreSortBy(byOrdinal), restoreSortOrder(orderOrdinal), isDirectoriesFirst)
}
