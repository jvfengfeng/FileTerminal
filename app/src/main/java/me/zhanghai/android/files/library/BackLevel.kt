package me.zhanghai.android.files.library

/** 第 104 批：导航返回层级纯判定（界面 BackHandler 与顶栏共用同一顺序，单测复算）。 */
object BackLevel {

    enum class VaultAction { CLEAR_SEARCH, EXIT_SELECTION, GO_PARENT, EXIT }

    /** 保险箱：搜索 > 多选 > 上级目录 > 退出。 */
    fun vaultAction(showSearch: Boolean, selectionMode: Boolean, hasParent: Boolean): VaultAction = when {
        showSearch -> VaultAction.CLEAR_SEARCH
        selectionMode -> VaultAction.EXIT_SELECTION
        hasParent -> VaultAction.GO_PARENT
        else -> VaultAction.EXIT
    }

    enum class OverviewAction { EXIT_MULTISELECT, CLEAR_QUERY, NONE }

    /** 媒体库总览：多选 > 搜索文本 > 交顶层（分组/智能列表/退出）。 */
    fun overviewAction(multiSelect: Boolean, hasQuery: Boolean): OverviewAction = when {
        multiSelect -> OverviewAction.EXIT_MULTISELECT
        hasQuery -> OverviewAction.CLEAR_QUERY
        else -> OverviewAction.NONE
    }

    enum class LibraryAction { CLOSE_GLOBAL_SEARCH, EXIT_SMART, EXIT_GROUP, EXIT }

    /** 媒体库顶层：全局搜索弹窗 > 智能列表 > 分组详情 > 退出。 */
    fun libraryAction(showGlobalSearch: Boolean, hasSmart: Boolean, hasGroup: Boolean): LibraryAction = when {
        showGlobalSearch -> LibraryAction.CLOSE_GLOBAL_SEARCH
        hasSmart -> LibraryAction.EXIT_SMART
        hasGroup -> LibraryAction.EXIT_GROUP
        else -> LibraryAction.EXIT
    }
}
