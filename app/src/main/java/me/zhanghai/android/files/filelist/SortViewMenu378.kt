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

    // B424_DIR_FIRST_LABEL
    fun directoriesFirstLabel424(isOn: Boolean, baseTitle: String): String {
        val base424 = baseTitle.trim()
        if (base424.isEmpty()) return base424
        return if (isOn) base424 + "（当前开启）" else base424
    }

    // B424_PATH_SPECIFIC_LABEL
    fun pathSpecificLabel424(isOn: Boolean, baseTitle: String): String {
        val base424 = baseTitle.trim()
        if (base424.isEmpty()) return base424
        return if (isOn) base424 + "（当前开启）" else base424
    }

    // B424_FILTER_ACTIVE_LABEL
    fun filterActiveLabel424(hasActiveFilter: Boolean, baseTitle: String): String {
        val base424 = baseTitle.trim()
        if (base424.isEmpty()) return base424
        return if (hasActiveFilter) base424 + "（已启用）" else base424
    }

    // B424_FILTER_ACTIVE
    fun filterActive424(filter: SearchFilter.Filter): Boolean = !filter.isEmpty


    // 第512批：菜单行标题整体截断纯逻辑——排序/视图菜单行标题此前直赋资源串加当前标记后缀，
    // 长区域化译文（如德语 Zuletzt geändert（当前））与长状态后缀使菜单行超宽无省略、勾选区被挤。
    // 此口径复用 378 既有二十八字尾截口径对整行（含（当前）（当前开启）等后缀）统一收口回 28 字，
    // 短行与恰界原样、空回空串；选中判定与点击切换语义不变，仅展示层收口。
    fun menuRowTitle512(title: String?): String = ellipsizeMenuTitle378(title)

    // 第512批：显示隐藏文件菜单行当前态文案纯逻辑——该行此前仅靠勾选框分辨开关态，与方向行、
    // 文件夹优先、仅用于此文件夹三行在同溢出菜单里分工不一致（378/424 已给那三行补直报文案）。
    // 此口径开启时标题追加（当前开启）直报、关闭时原基础文案，与三行同源分工；勾选态不变，点击切换口径不变。
    fun showHiddenFilesLabel512(isOn: Boolean, baseTitle: String): String =
        directoriesFirstLabel424(isOn, baseTitle)

    // 第591批：状态后缀保全整行截断纯逻辑——512 整行尾截对已超限长行会连同（当前）（当前开启）后缀一并截掉，
    // 开启态与关闭态在长译文行上变得不可分辨（德语显示隐藏文件加开启后缀 33 字尾截只剩正文加省略号，
    // 与关闭态仅靠勾选框区分、与 424/512 补文案的本意相悖）。此口径总长仍封顶 28 字：
    // 整行未超限原样返回；超限且带状态后缀时先截正文保后缀齐尾（正文预算 = 28 - 后缀字数 - 1 省略号）；超限无后缀回落 512 尾截。
    fun menuRowTitleWithState591(title: String?): String {
        val raw = title?.trim().orEmpty()
        val limit = 28
        if (raw.length <= limit) return raw
        val suffixes591 = listOf("（当前开启）", "（已启用）", "（当前）")
        for (suffix591 in suffixes591) {
            if (raw.endsWith(suffix591)) {
                val budget591 = limit - suffix591.length - 1
                if (budget591 >= 1) {
                    return raw.dropLast(suffix591.length).take(budget591) + "…" + suffix591
                }
            }
        }
        return raw.take(limit - 1) + "…"
    }
    // B424_ORDER_LABEL
    fun orderLabel424(order: FileSortOptions.Order): String = FileSortOptions.sortOrderMenuLabel(order)
}
