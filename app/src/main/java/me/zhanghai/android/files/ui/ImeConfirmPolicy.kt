package me.zhanghai.android.files.ui

/** 第 110 批：输入法回车动作纯判定：单行确认框回车走确认按钮同路径，多行编辑回车仍换行（不整体提交）。 */
object ImeConfirmPolicy {
    enum class Action { CONFIRM, NEXT, NONE }

    /** 单行输入：回车即确认（与确认按钮 onClick 同一动作）；搜索类回车仅收起键盘不提交筛选（筛选随输入实时生效）。 */
    fun singleLineAction(isSearch: Boolean): Action = if (isSearch) Action.NONE else Action.CONFIRM

    /** 多行输入：回车换行，不拦截（NONE）。 */
    fun multiLineAction(): Action = Action.NONE

    /** 需要键盘窗口 resize 的 Activity 名单（纯判定供单测与清单对齐；manifest 为实际生效面）。 */
    val RESIZE_ACTIVITIES: Set<String> = setOf(
        "MediaLibraryActivity", "PlayerActivity", "MangaReaderActivity", "PdfReaderActivity"
    )

    fun needsResize(shortName: String): Boolean = shortName in RESIZE_ACTIVITIES
}
