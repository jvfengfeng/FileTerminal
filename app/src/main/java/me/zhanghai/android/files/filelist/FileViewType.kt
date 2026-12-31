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

    // 第347批：视图行选中态文案纯逻辑——列表网格两行此前仅靠单选勾选，与第328批排序方式行在溢出菜单里同难分辨；
    // 选中行追加当前标记（复用 FileSortOptions.sortByMenuLabel 同口径），未选中原样返回默认文案，点击切换口径不变。
    fun viewTypeMenuLabel347(isCurrent: Boolean, baseTitle: String): String =
        if (isCurrent) baseTitle + "（当前）" else baseTitle

    fun restoreSortOptions(byOrdinal: Int?, orderOrdinal: Int?, isDirectoriesFirst: Boolean): FileSortOptions =
        FileSortOptions(restoreSortBy(byOrdinal), restoreSortOrder(orderOrdinal), isDirectoriesFirst)
}
