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
    enum class DrawerAction { CLOSE_DRAWER, FALLTHROUGH }

    /** 文件列表抽屉：抽屉打开时返回先关抽屉，其余交后续回调（多选/导航）。抽屉优先级须高于多选与导航回退。 */
    fun drawerAction(drawerOpen: Boolean): DrawerAction =
        if (drawerOpen) DrawerAction.CLOSE_DRAWER else DrawerAction.FALLTHROUGH

    enum class PlayerAction { HIDE_CONTROLS, EXIT }

    /** 播放器沉浸态：控制栏可见时返回先隐藏控制栏（与阅读器点按切换工具栏同口径），再退画中画/页面。
     *  画中画中控制栏本不显示，直接退出。 */
    fun playerAction(controlsVisible: Boolean, inPip: Boolean): PlayerAction = when {
        controlsVisible && !inPip -> PlayerAction.HIDE_CONTROLS
        else -> PlayerAction.EXIT
    }

    enum class ReaderAction { HIDE_BARS, EXIT }

    /** 阅读器沉浸态（小说/漫画 barsVisible）：面板全关且工具栏可见时返回先隐藏工具栏进入沉浸，
     *  再按一次退出页面；工具栏已隐时直接退出。PDF 无工具栏显隐态，调用方传 false 等价直接退出。 */
    fun readerAction(anyPanelOpen: Boolean, barsVisible: Boolean): ReaderAction = when {
        !anyPanelOpen && barsVisible -> ReaderAction.HIDE_BARS
        else -> ReaderAction.EXIT
    }

}
