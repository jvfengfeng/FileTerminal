package me.zhanghai.android.files.filelist

// 第378批：排序与视图菜单纯逻辑。方向行一词一通道、视图图标随类型切换。
object SortViewMenu378 {
    // 升序指示：升序为 true、降序为 false（图标与勾选态同源判定，界面据此选图标）。
    fun isAscending378(order: FileSortOptions.Order): Boolean =
        order == FileSortOptions.Order.ASCENDING
    // 方向行勾选态：仅升序勾选（降序靠文案直报当前方向，勾选只保留升序在显信号）。
    fun orderChecked378(order: FileSortOptions.Order): Boolean =
        order == FileSortOptions.Order.ASCENDING
    // 视图图标资源名：网格用网格图标、列表用列表图标（无图标资源时界面回退静态排序图标）。
    fun viewIconName378(viewType: FileViewType): String = when (viewType) {
        FileViewType.LIST -> "view_list378"
        FileViewType.GRID -> "view_grid378"
    }
    // 菜单长项文案上限：区域化长译文（德语等）超 28 字尾截加省略号，短文案与空串原样。
    fun ellipsizeMenuTitle378(title: String?): String {
        val raw = title?.trim().orEmpty()
        val limit = 28
        if (raw.length <= limit) return raw
        return raw.take(limit - 1) + "…"
    }
}
