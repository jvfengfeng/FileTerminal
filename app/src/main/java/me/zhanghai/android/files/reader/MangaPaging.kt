package me.zhanghai.android.files.reader

/**
 * 漫画分页纯逻辑：页码与 spread（单页/双页）的换算，以及拖动滑条后的目标页。
 * 抽出供 MangaReaderActivity 与单测共用，避免 UI 状态互相覆盖时的换算错误。
 */
object MangaPaging {
    fun spreadCount(total: Int, perSpread: Int): Int {
        if (total <= 0) return 0
        val per = perSpread.coerceAtLeast(1)
        return (total + per - 1) / per
    }

    fun spreadOfPage(page: Int, perSpread: Int): Int {
        val per = perSpread.coerceAtLeast(1)
        return (page.coerceAtLeast(0) / per)
    }

    fun firstPageOfSpread(spread: Int, perSpread: Int, total: Int): Int {
        if (total <= 0) return 0
        val per = perSpread.coerceAtLeast(1)
        return (spread.coerceAtLeast(0) * per).coerceIn(0, total - 1)
    }

    /** 滑条值（1..total）换算为页索引（0..total-1）；total<=0 或值非法时钳到合法范围。 */
    fun pageFromSlider(value: Float, total: Int): Int {
        if (total <= 0) return 0
        val v = value.toInt().coerceIn(1, total)
        return (v - 1).coerceIn(0, total - 1)
    }

    /** programmatic 跳转时，pager 回写 currentPage 只有在到达目标 spread 后才采纳，
     *  避免 scrollToPage 动画中间 spread 把 currentPage 拉回旧值（拖动跳不动的根因之一）。 */
    fun shouldAcceptPagerReport(currentPage: Int, reportedPage: Int, programmaticTargetPage: Int?): Boolean {
        if (programmaticTargetPage == null) return reportedPage != currentPage
        // 拖动期间：只接受最终落点等于目标页时的一次回写；中间页忽略
        return reportedPage == programmaticTargetPage && reportedPage != currentPage
    }
}
