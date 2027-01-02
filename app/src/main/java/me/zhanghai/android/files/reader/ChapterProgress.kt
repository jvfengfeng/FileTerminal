package me.zhanghai.android.files.reader

/** 小说目录章节阅读状态纯逻辑：以当前章与已保存进度章为界判定 已读/当前/未读。
 *  已保存进度（MediaProgress.value）在用户翻章时同步更新，故无单独已读集合即足够：
 *  index < current -> 已读；index == current -> 当前；index > current -> 未读。
 *  current 钳制到 [0, chapterCount-1]；空书恒未读（无当前）。 */
object ChapterProgress {
    enum class State { READ, CURRENT, UNREAD }

    fun stateOf(index: Int, currentIndex: Int, chapterCount: Int): State {
        if (chapterCount <= 0) return State.UNREAD
        val cur = currentIndex.coerceIn(0, chapterCount - 1)
        val i = index.coerceIn(0, chapterCount - 1)
        return when {
            i < cur -> State.READ
            i == cur -> State.CURRENT
            else -> State.UNREAD
        }
    }

    fun marker(state: State): String = when (state) {
        State.READ -> "✓ "
        State.CURRENT -> "● "
        State.UNREAD -> ""
    }

    fun label(state: State): String = when (state) {
        State.READ -> "已读"
        State.CURRENT -> "当前"
        State.UNREAD -> "未读"
    }

    // 第235批：目录行章进度后缀单行口径——标记符号与文字后缀同义（已读勾与当前点各自已在行首），后缀只留文字不重复符号，避免与 marker 叠加读两遍
    fun suffixText(state: State): String = when (state) {
        State.CURRENT -> "（当前）"
        State.READ -> "（已读）"
        else -> ""
    }

    // 第364批：目录行当前章高亮门控纯逻辑。当前行仅靠主题 primary 字色标当前（与已读勾、后缀同色系易混），
    // 且行底与邻行同色分辨不出高亮块；此口径当前行（含越界钳后同章）才开底色，其余行关。非法章数恒关。
    fun isHighlightedRow(index: Int, currentIndex: Int, chapterCount: Int): Boolean =
        chapterCount > 0 && index.coerceIn(0, chapterCount - 1) == currentIndex.coerceIn(0, chapterCount - 1)

    // 第364批：目录行序号口径纯逻辑。目录无章节序号行（仅标题与字数副行），点按定位只能看标题认章；
    // 此口径序号恒为一基钳后值加斜杠总章数，与底栏计数同数来源，非法章数回空串不显。
    fun tocIndexText363(index: Int, chapterCount: Int): String =
        if (chapterCount <= 0) "" else ((index.coerceIn(0, chapterCount - 1) + 1).toString() + "/" + chapterCount.toString())

    // 第384批：目录行序号口径收口——总章数已由抽屉标题 目录（N 章）单报，行首每行再报 /总章数同义双显；此口径只报一基章号（筛选期仍为全书序、与底栏一基计数同源），非法章数回空串与 363 同空口径供调用方拼空格门控。
    fun tocIndexText384(index: Int, chapterCount: Int): String =
        if (chapterCount <= 0) "" else (index.coerceIn(0, chapterCount - 1) + 1).toString()

    // 第384批：目录行字数副行次要色门控纯逻辑——已读行主行带勾与已读后缀、副行再全字色与未读行同重扫读难分已读层级；此口径已读行副行走主题次要色弱化，未读与当前保全字色，非法章数按未读保全字色。
    fun wordSuffixUsesVariant384(state: State): Boolean = state == State.READ

    // B429_TOC_TITLE_DISPLAY
    fun tocTitleDisplay429(rawTitle: String?, index: Int, chapterCount: Int): String {
        val safeTitle429 = rawTitle?.trim().orEmpty()
        if (safeTitle429.isNotEmpty()) return safeTitle429
        return if (chapterCount <= 0) "" else "第 " + (index.coerceIn(0, chapterCount - 1) + 1) + " 章"
    }

    // 第520批：目录打开时滚动落点纯逻辑——LazyColumn 列表项是筛选后 visibleIndices，下标即列表内位置而非全书章号，
    // 旧调用直接 scrollToItem(chapterIndex) 在筛选生效时滚错行（当前章被滤掉或排位靠前）；此口径在可见集合中找当前章位置，
    // 不在可见集回 -1 由调用方跳过滚动，章数非法回 -1，全书无筛选时与 chapterIndex 逐值一致。
    fun tocVisibleScrollTarget520(visibleIndices: List<Int>, currentIndex: Int, chapterCount: Int): Int {
        if (chapterCount <= 0 || visibleIndices.isEmpty()) return -1
        val cur520 = currentIndex.coerceIn(0, chapterCount - 1)
        return visibleIndices.indexOf(cur520)
    }

    // 第520批：目录行读屏文案纯逻辑——主行拼串（标记+序号+标题+后缀）单行尾截且无语义，长标题读屏只剩截断文本、当前态只靠底色与字色；
    // 此口径读屏回完整主行加状态词（当前/已读/未读），当前行另由 selected 语义标记，视觉仍单行省略不变。
    // 第547批：目录头全书统计行读屏纯逻辑——头行拼「全书约 N 字 · 预计 … · 剩余 … · 本章预计 …」单行省略，
    // 本章预计尾段常被截到折外、TextView 无整句读屏时只听总字数。此口径回头行全文同源整句（trim 收口），
    // 视觉单行省略不变；字数与分钟估算仍由 ReadingTimeEstimate 同源拼装，不在此重复计算。
    fun tocHeaderContentDescription547(lineText: String?): String = lineText?.trim().orEmpty()
    fun tocRowContentDescription520(lineText: String, state: State): String =
        lineText.trim() + "，" + label(state)

    // 第575批：目录行副行读屏纯逻辑——行内容描述此前仅回主行整句（520），字数副行 Text 无语义且行容器未合并子项描述，
    // 读屏聚焦目录行只听主行、字数副行或不可达或单独停靠一格短串（（X.X 千字）听不出归属哪一行）；
    // 此口径读屏回「<主行整句>，<字数副行本体>」（副行空回主行原整句、主行空回空串），
    // 调用方须对行容器 clearAndSetSemantics 只留一条描述，520 主行口径本体不变。
    fun tocRowContentDescription575(lineText: String, state: State, wordSuffix: String?): String {
        val base575 = tocRowContentDescription520(lineText, state)
        val suffix575 = wordSuffix?.trim().orEmpty()
        return if (suffix575.isEmpty()) base575 else base575 + "，" + suffix575
    }

    /** 阅读进度百分比（已读章数/总章数）：current 为当前章序号（0 基已读含当前之前章节），钳制后计算；空书为 0。 */
    fun percent(currentIndex: Int, chapterCount: Int): Int {
        if (chapterCount <= 0) return 0
        val cur = currentIndex.coerceIn(0, chapterCount - 1)
        return (cur * 100) / chapterCount
    }

    /** 第301批：含当前章内比例的全书进度百分比。旧 percent 只按章序号向下整除，读到最后一章中段仍显示低一章档位，与媒体库卡片按章加章内比例口径不一致。修法：章内比例钳 0..1、NaN 与无穷回落同章序号口径，整体 = (cur加比例) 占总章数四舍五入钳 0..100；ceil 保证最后一章读完为 100、非末章刚翻入不跳到下一章整档。 */
    fun overallPercent(currentIndex: Int, chapterCount: Int, withinChapterFraction: Float): Int {
        if (chapterCount <= 0) return 0
        val cur = currentIndex.coerceIn(0, chapterCount - 1)
        val frac = if (withinChapterFraction.isNaN() || withinChapterFraction.isInfinite()) 0f else withinChapterFraction.coerceIn(0f, 1f)
        if (frac <= 0f) return (cur * 100) / chapterCount
        val done = cur.toFloat() + frac
        val pct = kotlin.math.ceil(done * 100f / chapterCount.toFloat()).toInt()
        return pct.coerceIn(0, 100)
    }
}
