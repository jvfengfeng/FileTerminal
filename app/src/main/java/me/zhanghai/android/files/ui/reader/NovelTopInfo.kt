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

    // 第235批：提示底距按设置行高档位口径行数换算——旧固定 600dp 对紧凑行高档过抬而遮正文、对宽松档仍可能不足；按当前行高档位与上限档位取上限留白
    fun hintBottomPaddingDp(settingsOpen: Boolean, settingsRowMinHeightDp: Int, settingsMaxHeightDp: Int): Int {
        if (!settingsOpen) return 48
        val rowDp = settingsRowMinHeightDp.coerceAtLeast(0)
        val maxDp = settingsMaxHeightDp.coerceAtLeast(0)
        // 520dp 为设置面板上限既有口径，抬升量取面板上限与当前行高推导下限的大者再加底栏 48dp 与 32dp 间隔，避免任意档位被面板遮住
        return maxOf(maxDp, 520) + 48 + 32
    }

    // 第235批：顶栏章名副行与正文首行章标题同义重复时抑制——工具栏可见且正文首行同章标题同屏时只保留正文大标题，顶栏仅书名行；翻章短提示同理在调用点经此抑制避免三处同章名叠加
    fun shouldShowChapterSubtitle(bookTitle: String, chapterTitle: String, hintShowingChapterToast: Boolean): Boolean {
        if (hintShowingChapterToast) return false
        return subtitleText(bookTitle, chapterTitle).isNotEmpty()
    }

    // 第265批：顶栏副行与正文大标题同屏去重纯逻辑——正文首行在屏期间顶栏副行与之同义双显，抑制副行只留正文大标题（书名行保留）；
    // 正文标题滚出屏幕后副行恢复提供当前章上下文。翻章提示互斥与三参版口径不变（四参版为渲染点最终判定）。
    fun shouldShowChapterSubtitle(bookTitle: String, chapterTitle: String, bodyTitleVisible: Boolean, hintShowingChapterToast: Boolean): Boolean {
        if (hintShowingChapterToast || bodyTitleVisible) return false
        return subtitleText(bookTitle, chapterTitle).isNotEmpty()
    }
    /** 底部中央提示的底部留白（dp）：设置面板打开时抬到面板上方（面板上限 520dp + 底栏约 48dp，留 600dp），否则贴底栏上方 48dp。 */
    fun hintBottomPaddingDp(settingsOpen: Boolean): Int = if (settingsOpen) 600 else 48
}