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
    // 第330批：顶栏窄屏标题保底纯逻辑——常驻图标固定占行宽，标题列取剩余空间后还须留可读最小宽，
    // 不足时调用方收起低优先级常驻图标进更多菜单；本函数只做保底判定，不增删任何入口。
    fun shouldKeepResidentTopIcons(screenWidthDp: Int, titleMinWidthDp: Int): Boolean {
        val width = screenWidthDp.coerceAtLeast(0)
        val minTitle = titleMinWidthDp.coerceAtLeast(0)
        // 常驻图标约 9×48dp 加返回 48dp 与边距，标题保底按行宽减该占用判定
        return width - 480 >= minTitle
    }

    // 第330批：设置面板宽行横滑门控纯逻辑——单行控件总宽超面板可用宽时整行横滑触达远端按钮，
    // 标签列宽与步进控件口径不变；本函数只判是否需要横滑。
    // 第330批：窄屏收进更多菜单的低优先级入口文案（与常驻互斥显隐由渲染点门控，本函数只给菜单行文案口径）。
    fun narrowOverflowLabels(): List<String> = listOf("记笔记", "全文搜索")

    fun shouldScrollSettingRow(rowContentWidthDp: Int, panelWidthDp: Int): Boolean =
        rowContentWidthDp.coerceAtLeast(0) > panelWidthDp.coerceAtLeast(0) && panelWidthDp > 0

    /** 底部中央提示的底部留白（dp）：设置面板打开时抬到面板上方（面板上限 520dp + 底栏约 48dp，留 600dp），否则贴底栏上方 48dp。 */
    fun hintBottomPaddingDp(settingsOpen: Boolean): Int = if (settingsOpen) 600 else 48

    // 第370批：底栏章节计数与翻章提示同值双显纯逻辑——底栏恒显当前章/总章数，翻章短提示在显期同数以第 N 章再报一遍，
    // 正文首行同为同章大标题；此口径提示期间底栏计数让位只留上一章/下一章钮与提示，提示消失恢复计数，
    // 同值不双报、非章节类提示（朗读/复制/书签）不受影响。
    fun shouldShowBottomChapterCount370(hintShowingChapterToast: Boolean): Boolean = !hintShowingChapterToast

    // 第395批：设置面板标签列宽纯逻辑——原固定52dp装四至六字标签必折行撑高行、与控件错位；按标签字数每字16dp钳在52至104dp，短标签保旧宽、长标签单行完整（括号按整字计保建议夜间长注记不折）。
    fun labelWidthDp395(label: String): Int = (label.length * 16).coerceIn(52, 104)

    // 第395批：枚举选项选中态纯逻辑——原仅靠 primary 与 palette.text 颜色差区分，色弱与深浅主题下难辨；选中回行首勾加粗无障碍已选中，未选回原标签与未选中，与背景圆点第154批语义同口径。
    fun optionText395(label: String, selected: Boolean): String = if (selected) "✓ " + label else label

    fun optionStateDescription395(selected: Boolean): String = if (selected) "已选中" else "未选中"
    // 第453批：背景长标签列宽纯逻辑——原固定104dp装8字长标签(建议夜间注记)每字预算不足必折行截断；
    // 按第395批同口径每字16dp钳在52至128dp，短标签保旧宽、长注记单行完整（与背景圆点行同口径消费）。
    fun backgroundLabelWidthDp453(label: String): Int = (label.length * 16).coerceIn(52, 128)

    // 第453批：设置面板选中色口径纯逻辑(布尔位)——原选中恒取系统主题primary：系统浅主题蓝在羊皮纸底上对比不足、
    // 系统深主题浅蓝在纸白底上跳色，与当前阅读底色无配对；此口径选中改走阅读色板标题色(各底色原标题同源配对)，
    // 未选走正文色不变；渲染点只消费此布尔位取标题色或正文色，本函数不持色值便于单测。
    fun useTitleColorForSelected453(selected: Boolean): Boolean = selected

    // 第416批：底栏章节计数与全书百分比口径——旧底栏只报章序号不带百分比，与目录估算行含章内比例的 overallPercent 分属两处易漂。
    // 此口径计数后加百分比且只报一次（章节名不在底栏出现，无同值双报），总章数非法回空串与底栏旧让位口径互补。
    // 第460批：步进端点判定纯逻辑——原步进钮至端不禁用且色不变，用户狂点无反馈误以为失效；
    // 此口径当前下标已在端点回真，界面据此禁用对应减或加钮并补读屏说明，未到端点回假。
    // 入参为已恢复合法下标与档位总数（总数非正回假防误禁用）。
    fun stepIndexIsMin460(currentIndex: Int, indexCount: Int): Boolean = indexCount > 0 && currentIndex <= 0

    fun stepIndexIsMax460(currentIndex: Int, indexCount: Int): Boolean = indexCount > 0 && currentIndex >= indexCount - 1

    // 第460批：布尔开关选中态纯逻辑——原自动滚动与翻章提示与首行缩进三处只靠标题色或纯文字区分开关态；
    // 此口径开启回已选中、关闭回未选中，与枚举行第395批读屏状态同口径，视觉勾选加粗由界面另行消费不变。
    fun toggleStateDescription460(enabled: Boolean): String = if (enabled) "已选中" else "未选中"

    fun bottomCountText416(chapterIndex: Int, chapterCount: Int, withinChapterFraction: Float): String {
        if (chapterCount <= 0) return ""
        val cur = chapterIndex.coerceIn(0, chapterCount - 1)
        val pct = me.zhanghai.android.files.reader.ChapterProgress.overallPercent(cur, chapterCount, withinChapterFraction)
        return (cur + 1).toString() + " / " + chapterCount.toString() + " · " + pct.toString() + "%"
    }
}