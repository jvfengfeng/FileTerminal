package me.zhanghai.android.files.ui.reader

/** 第 83 批小说阅读器布局纯逻辑：顶栏两段标题去重、提示抬高避开设置面板、次要按钮溢出分组。 */
object NovelTopInfo {

    /** 顶栏溢出「更多」菜单项：笔记列表与加入分组收进菜单，其余高频图标常驻。 */
    fun topOverflowKeys(): List<String> = listOf("笔记列表", "加入分组")

    /** 顶栏常驻图标（按顶栏出现顺序）：返回后文字列，再依次为添加书签/书签列表/记笔记/全文搜索/目录/听书/自动滚动/更多/设置。 */
    fun residentTopKeys(): List<String> =
        listOf("添加书签", "书签列表", "记笔记", "全文搜索", "目录", "听书", "自动滚动", "更多", "设置")

    /** 顶栏第二段（章节名）文案：章节名与书名相同或为空时返回空串（不渲染第二行，避免与书名行重复且挤占正文首屏）；其余返回章节名（去首尾空白）。 */
    fun subtitleText(bookTitle: String, chapterTitle: String): String {
        val chapter = chapterTitle.trim()
        return if (chapter.isEmpty() || chapter == bookTitle.trim()) "" else chapter
    }

    /** 底部中央提示的底部留白（dp）：设置面板打开时抬到面板上方（面板上限 520dp + 底栏约 48dp，留 600dp），否则贴底栏上方 48dp。 */
    fun hintBottomPaddingDp(settingsOpen: Boolean): Int = if (settingsOpen) 600 else 48
}