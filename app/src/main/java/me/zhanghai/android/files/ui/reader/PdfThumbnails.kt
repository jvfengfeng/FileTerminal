package me.zhanghai.android.files.ui.reader

import java.util.Locale

/** PDF 页面缩略图导航纯逻辑（第 64 批）：分页窗口、懒加载判定与内存缓存淘汰（LRU 模拟）。
 *  缩略图只在内存中渲染（PdfRenderer 按页 render 到 Bitmap），不落盘明文；
 *  大文档按网格当前可见区分页加载，不一次性全渲染。 */
object PdfThumbnails {
    /** 网格每批加载的页数（懒加载分页窗口）。 */
    const val PAGE_BATCH = 24
    /** 内存缓存页数上限。 */
    const val MAX_CACHED_PAGES = 48
    /** 单页缩略图最长边像素上限。 */
    const val MAX_EDGE_PX = 360
    /** 单页缩略图总像素上限（第126批）：超大页仅钳最长边仍可达 360x360，补总像素上限防单页 Bitmap 内存失控。 */
    const val MAX_THUMB_PIXELS = 60_000

    /** 应加载的页区间 [from, to]（含端点）：以当前页为中心、按批对齐，钳制到文档范围。 */
    fun loadWindow(currentPage: Int, pageCount: Int, batch: Int = PAGE_BATCH): IntRange {
        if (pageCount <= 0) return IntRange.EMPTY
        val b = batch.coerceAtLeast(1)
        val cur = currentPage.coerceIn(0, pageCount - 1)
        val from = (cur / b) * b
        return from until minOf(pageCount, from + b)
    }

    /** 某页是否落在当前懒加载窗口内（窗口外不渲染）。 */
    fun isInWindow(page: Int, window: IntRange): Boolean = page in window

    /** 网格总批次数。 */
    fun batchCount(pageCount: Int, batch: Int = PAGE_BATCH): Int {
        if (pageCount <= 0) return 0
        val b = batch.coerceAtLeast(1)
        return (pageCount + b - 1) / b
    }

    /** 当前页所在批次序号。 */
    fun batchOf(page: Int, pageCount: Int, batch: Int = PAGE_BATCH): Int {
        if (pageCount <= 0) return 0
        val b = batch.coerceAtLeast(1)
        return page.coerceIn(0, pageCount - 1) / b
    }

    /** 下一批窗口（网格滚动到底时调用）：无下一批返回空区间。 */
    fun nextWindow(currentBatch: Int, pageCount: Int, batch: Int = PAGE_BATCH): IntRange {
        if (pageCount <= 0) return IntRange.EMPTY
        val b = batch.coerceAtLeast(1)
        val from = (currentBatch + 1).coerceAtLeast(0) * b
        if (from >= pageCount) return IntRange.EMPTY
        return from until minOf(pageCount, from + b)
    }

    /** 缩略图尺寸（第126批修订）：先按总像素上限等比缩小、再钳最长边到 MAX_EDGE_PX，结果至少 1px 且不超过两项上限。
     *  旧口径仅钳最长边：360x360 以内页面像素可达 129600（约 0.5MB/页），超大页缩略图仍可能放大内存占用。 */
    fun thumbSize(srcW: Int, srcH: Int, maxEdge: Int = MAX_EDGE_PX, maxPixels: Int = MAX_THUMB_PIXELS): Pair<Int, Int> {
        if (srcW <= 0 || srcH <= 0) return 1 to 1
        var tw = srcW
        var th = srcH
        val pixels = srcW.toLong() * srcH.toLong()
        val cap = maxPixels.coerceAtLeast(1).toLong()
        if (pixels > cap) {
            val scale = kotlin.math.sqrt(cap.toDouble() / pixels.toDouble())
            tw = maxOf(1, (srcW * scale).toInt())
            th = maxOf(1, (srcH * scale).toInt())
        }
        val longest = maxOf(tw, th)
        val edge = maxEdge.coerceAtLeast(1)
        if (longest > edge) {
            val scale = edge.toFloat() / longest.toFloat()
            tw = maxOf(1, (tw * scale).toInt())
            th = maxOf(1, (th * scale).toInt())
        }
        return tw to th
    }

    /** 页码标签：第 N 页（从 1 起）。 */
    fun pageLabel(pageIndex: Int): String = "第 " + (pageIndex + 1) + " 页"

    /** 分页标题：第 X/Y 批 · 共 N 页。 */
    fun batchLabel(batch: Int, pageCount: Int, batchSize: Int = PAGE_BATCH): String {
        val total = batchCount(pageCount, batchSize)
        return String.format(Locale.ROOT, "第 %d/%d 批 · 共 %d 页", batch + 1, total, pageCount)
    }

    // 第267批：缩略图当前页标签收口——当前页已由选中底色与蓝色文字双通道标识，不再追加对勾后缀三重标记；非当前页原样页码标签
    fun thumbLabel(pageIndex: Int, isCurrent: Boolean): String = pageLabel(pageIndex)

    // 第365批：缩略图当前页边框门控纯逻辑。当前格仅以底色 alpha 与蓝色页码字标识（267批去勾后仅剩两通道且底色 0.35 与 0.18 邻近难分），
    // 此口径当前格才开主题边框（调用方以 border 2dp 承接）、非当前格恒关，非法页码回当前页布尔同 thumbLabel 口径。
    fun thumbIsHighlighted365(pageIndex: Int, currentPage: Int): Boolean = pageIndex == currentPage

    // B430_THUMB_SELECTED_DESC
    fun thumbSelectedDesc430(pageIndex: Int, isCurrent: Boolean): String =
        if (isCurrent) "第 " + (pageIndex + 1) + " 页，当前页" else "第 " + (pageIndex + 1) + " 页"
    /** 简单 LRU 模拟：与生产 LruCache 同口径（按页数上限淘汰最久未用）。 */
    class LruSim(private val maxPages: Int) {
        private val order = ArrayList<Int>()
        private val present = HashSet<Int>()

        fun put(page: Int): List<Int> {
            if (page in present) {
                order.remove(page)
                order.add(page)
                return emptyList()
            }
            present.add(page)
            order.add(page)
            val evicted = ArrayList<Int>()
            while (present.size > maxPages.coerceAtLeast(1)) {
                val victim = order.removeAt(0)
                present.remove(victim)
                evicted.add(victim)
            }
            return evicted
        }

        fun get(page: Int): Boolean {
            if (page !in present) return false
            order.remove(page)
            order.add(page)
            return true
        }

        fun contains(page: Int): Boolean = page in present
        fun size(): Int = present.size
        fun snapshotPages(): List<Int> = order.toList()
    }

    /** 入缓存时应淘汰的页：新页加入后超出上限、且不在保留窗口内的最旧页。 */
    fun evictionsFor(newPage: Int, cached: Collection<Int>, keepWindow: IntRange, maxPages: Int = MAX_CACHED_PAGES): List<Int> {
        val simulated = LinkedHashSet<Int>(cached)
        simulated.add(newPage)
        val out = ArrayList<Int>()
        while (simulated.size > maxPages.coerceAtLeast(1)) {
            val victim = simulated.firstOrNull { it !in keepWindow && it != newPage } ?: simulated.firstOrNull { it != newPage } ?: break
            simulated.remove(victim)
            out.add(victim)
        }
        return out
    }
}