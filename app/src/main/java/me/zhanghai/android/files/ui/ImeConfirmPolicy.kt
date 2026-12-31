package me.zhanghai.android.files.ui

/** 第 110 批：输入法回车动作纯判定：单行确认框回车走确认按钮同路径，多行编辑回车仍换行（不整体提交）。 */
object ImeConfirmPolicy {
    enum class Action { CONFIRM, NEXT, NONE }

    /** 单行输入：回车即确认（与确认按钮 onClick 同一动作）；搜索类回车仅收起键盘不提交筛选（筛选随输入实时生效）。 */
    fun singleLineAction(isSearch: Boolean): Action = if (isSearch) Action.NONE else Action.CONFIRM

    /** 多行输入：回车换行，不拦截（NONE）。 */
    fun multiLineAction(): Action = Action.NONE

    /** 需要键盘窗口 resize 的 Activity 名单（纯判定供单测与清单对齐；manifest 为实际生效面）。
     *  第188批：VaultActivity 与 NovelReaderActivity 含暗码/阅读输入与底部按钮，同样需要 resize 避让，与 Manifest adjustResize 清单对齐。
     *  第359批：TextEditorActivity 多行编辑长按选区底栏被键盘盖住，补 resize 与 Manifest 第七项对齐。 */
    val RESIZE_ACTIVITIES: Set<String> = setOf(
        "MediaLibraryActivity", "PlayerActivity", "MangaReaderActivity", "PdfReaderActivity",
        "VaultActivity", "NovelReaderActivity", "TextEditorActivity"
    )

    fun needsResize(shortName: String): Boolean = shortName in RESIZE_ACTIVITIES

    // 第188批：拼音等组合输入（composing）期间不得触发搜索过滤，须等上屏后以完整文本过滤。
    // 判定口径（纯逻辑，与 TextFieldValue.composition 与取词调用方同源）：组合中不搜、组合结束或无组合时搜；空文本不搜。
    fun shouldRunSearchOnValueChange(isComposing: Boolean, textLength: Int): Boolean =
        !isComposing && textLength > 0

    /** 搜索文本是否可提交为已提交查询：组合中不可（拼音未上屏），上屏后可（含清空为空串）。 */
    fun shouldCommitSearchText(isComposing: Boolean): Boolean = !isComposing

    /** 搜索关键词是否可执行：组合中或全为空白时不可执行（与 shouldRunSearchOnValueChange 同源，空白关键词结果由空态提示承接）。 */
    fun isSearchKeywordRunnable(isComposing: Boolean, keyword: String): Boolean =
        !isComposing && keyword.isNotBlank()
}
