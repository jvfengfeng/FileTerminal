package me.zhanghai.android.files.reader

/**
 * 漫画分页纯逻辑：页码与 spread（单页/双页）的换算，以及拖动滑条后的目标页。
 * 抽出供 MangaReaderActivity 与单测共用，避免 UI 状态互相覆盖时的换算错误。
 */
object MangaPaging {
    fun spreadCount(total: Int, perSpread: Int): Int = spreadCount(total, perSpread, false)

    fun spreadOfPage(page: Int, perSpread: Int): Int = spreadOfPage(page, perSpread, false)

    fun firstPageOfSpread(spread: Int, perSpread: Int, total: Int): Int = firstPageOfSpread(spread, perSpread, total, false)

    /** 双页且开启「封面单独一页」时的 spread 数：第 0 页单独一 spread，其余两两配对。 */
    fun spreadCount(total: Int, perSpread: Int, coverAlone: Boolean): Int {
        if (total <= 0) return 0
        val per = perSpread.coerceAtLeast(1)
        if (!coverAlone || per < 2) return (total + per - 1) / per
        if (total == 1) return 1
        // 封面 1 页 + 剩余 (total-1) 页以 per 页一组
        return 1 + ((total - 1) + per - 1) / per
    }

    fun spreadOfPage(page: Int, perSpread: Int, coverAlone: Boolean): Int {
        val per = perSpread.coerceAtLeast(1)
        val p = page.coerceAtLeast(0)
        if (!coverAlone || per < 2) return p / per
        return if (p == 0) 0 else 1 + (p - 1) / per
    }

    fun firstPageOfSpread(spread: Int, perSpread: Int, total: Int, coverAlone: Boolean): Int {
        if (total <= 0) return 0
        val per = perSpread.coerceAtLeast(1)
        val s = spread.coerceAtLeast(0)
        val first = if (!coverAlone || per < 2) {
            s * per
        } else if (s == 0) {
            0
        } else {
            1 + (s - 1) * per
        }
        return first.coerceIn(0, total - 1)
    }

    /** 某 spread 应显示的页索引列表（供双页渲染与预加载共用，按单调顺序）。
     *  以上界为下一 spread 的首页（或 total）截断，避免「封面单独一页」时
     *  第 0 spread 误取 [0, 1]（其右界应为 spread 1 的首页 1）。 */
    fun pagesOfSpread(spread: Int, perSpread: Int, total: Int, coverAlone: Boolean): List<Int> {
        if (total <= 0) return emptyList()
        val per = perSpread.coerceAtLeast(1)
        val s = spread.coerceAtLeast(0)
        val count = spreadCount(total, per, coverAlone)
        if (s >= count) return emptyList()
        val first = firstPageOfSpread(s, per, total, coverAlone)
        val endExclusive = if (s + 1 < count) firstPageOfSpread(s + 1, per, total, coverAlone) else total
        if (endExclusive <= first) return emptyList()
        return (first until endExclusive).toList()
    }

    /** 滑条值（1..total）换算为页索引（0..total-1）；total<=0 或值非法时钳到合法范围。 */
    fun pageFromSlider(value: Float, total: Int): Int {
        if (total <= 0) return 0
        val v = value.toInt().coerceIn(1, total)
        return (v - 1).coerceIn(0, total - 1)
    }

    /** 输入页码（1 基文本）直接跳页：空/非数字/总页数未知返回 null（不跳）；越界钳到首/末页。与滑条共用同一 currentPage 状态。 */
    fun pageFromInput(input: String?, total: Int): Int? {
        if (total <= 0) return null
        val n = input?.trim()?.toIntOrNull() ?: return null
        return (n - 1).coerceIn(0, total - 1)
    }

    /** 输入框回填展示（1 基）：total<=0 时为 1。 */
    fun displayPage(zeroBased: Int, total: Int): Int =
        if (total <= 0) 1 else zeroBased.coerceIn(0, total - 1) + 1

    /** 第302批：进度落盘值纯逻辑。漫画下标为 0 基页码，停在最后一页时直接存下标会让媒体库百分比只到略低于 100 且 MangaPageSpeed 判定未读完；最后一页补存总量、全书读完才到 100。存量恰为总量的旧记录恢复时钳到末页，中间页逐值不变。 */
    fun progressValueForSave(currentPage: Int, total: Int): Long {
        val t = total.toLong()
        if (t <= 0L) return 0L
        val p = currentPage.toLong().coerceIn(0L, t - 1L)
        return if (p >= t - 1L) t else p
    }

    /** Batch 321: spread-aware finish detection for progress save. In dual-page
     *  mode the pager reports the FIRST page of the visible spread; when that
     *  spread is the last one and covers every remaining page, the user has
     *  effectively finished the book, so save the total (100 percent) instead
     *  of the first-page index which understates progress. Mid-book spreads
     *  save their first page exactly as before. */
    fun spreadIsLast(currentPage: Int, total: Int, perSpread: Int, coverAlone: Boolean): Boolean {
        if (total <= 0) return false
        val per = perSpread.coerceAtLeast(1)
        val s = spreadOfPage(currentPage, per, coverAlone)
        return s >= spreadCount(total, per, coverAlone) - 1
    }

    fun progressValueForSpreadSave(currentPage: Int, total: Int, perSpread: Int, coverAlone: Boolean): Long {
        if (total <= 0) return 0L
        if (spreadIsLast(currentPage, total, perSpread, coverAlone)) return total.toLong()
        return progressValueForSave(currentPage, total)
    }

    fun resumePageFromSaved(savedValue: Long, total: Int): Int {
        if (total <= 0) return 0
        val s = savedValue.coerceIn(0L, total.toLong())
        return if (s >= total.toLong()) total - 1 else s.toInt()
    }

    // 第367批：双页底栏上一页与下一页步进口径——按可见 spread 整步而非单页步进。
    // 双页时 currentPage 为当前 spread 首页，单页步进会落进同跨页第二页、被 pager 回写钳回首页而原地不动；
    // 本口径按 spreadOfPage 算当前 spread 后整步一格（delta 正进、负退、零原地），末格钳住不越界；
    // 单页与条漫传 perSpread=1 时退化为逐页步进与旧口径一致。total<=0 回 0。
    fun stepPage367(currentPage: Int, total: Int, perSpread: Int, coverAlone: Boolean, delta: Int): Int {
        if (total <= 0) return 0
        val per = perSpread.coerceAtLeast(1)
        val count = spreadCount(total, per, coverAlone)
        if (count <= 0) return 0
        val cur = currentPage.coerceIn(0, total - 1)
        val s = spreadOfPage(cur, per, coverAlone).coerceIn(0, count - 1)
        val target = (s + delta).coerceIn(0, count - 1)
        return firstPageOfSpread(target, per, total, coverAlone)
    }

    // 第367批：步进钮可用性与 stepPage367 同源——目标页与钳后当前页不同才可步进；
    // 双页末跨页时单页口径下一页钮会亮着却无处可去，本口径与落点一致。
    fun canStep367(currentPage: Int, total: Int, perSpread: Int, coverAlone: Boolean, delta: Int): Boolean {
        if (total <= 0) return false
        val cur = currentPage.coerceIn(0, total - 1)
        return stepPage367(cur, total, perSpread, coverAlone, delta) != cur
    }

    // 第498批：模式切换当前页归位纯逻辑——切到双页时当前页须归位到其 spread 首页（否则页码落进跨页中间页，
    // pager 回写钳回首页而与状态页码不一致）；切单页/条漫保持逐页不变；总数小于等于 0 回 0；越界先钳。
    fun pageAfterModeSwitch498(currentPage: Int, total: Int, targetMode: Int, coverAlone: Boolean): Int {
        if (total <= 0) return 0
        val cur = currentPage.coerceIn(0, total - 1)
        return if (targetMode == 1) firstPageOfSpread(spreadOfPage(cur, 2, coverAlone), 2, total, coverAlone) else cur
    }

    /** programmatic 跳转时，pager 回写 currentPage 只有在到达目标 spread 后才采纳，避免动画中间 spread 拉回旧值。 */
    fun shouldAcceptPagerReport(currentPage: Int, reportedPage: Int, programmaticTargetPage: Int?): Boolean {
        if (programmaticTargetPage == null) return reportedPage != currentPage
        // 拖动期间：只接受最终落点等于目标页时的一次回写；中间页忽略
        return reportedPage == programmaticTargetPage && reportedPage != currentPage
    }
}
