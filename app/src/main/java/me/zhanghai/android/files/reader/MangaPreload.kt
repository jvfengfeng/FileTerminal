package me.zhanghai.android.files.reader

/**
 * 漫画预加载纯逻辑（第 59 批）：计算「当前页之后」应预解码的页范围 + 内存页缓存淘汰策略模拟。
 * 不触 Bitmap/Android，便于单测；实际解码仍在 MangaReaderActivity 的 PageCache(LruCache) 中完成。
 * 口径：
 * - 单页：当前页后 2 页；双页：当前跨页之后 1 个跨页（按 MangaPaging 口径，含 coverAlone 配对）；
 * - 条漫：视口下方 3 页（firstVisible..firstVisible+3，排除已显示的首页）；
 * - 跳页/快速翻页后范围按新当前页重算，不保留旧范围（调用方以新结果为准丢弃过期任务）。
 */
object MangaPreload {
    const val SINGLE_AFTER: Int = 2
    const val SPREAD_AFTER: Int = 1
    const val STRIP_BELOW: Int = 3
    const val MAX_PAGES: Int = 6
    const val MAX_BYTES: Long = 96L * 1024L * 1024L

    /** 单页/双页 pager 模式：currentSpread 为当前 spread 索引，返回应预加载的页索引（升序，不含当前 spread 页）。 */
    fun pagesForPager(currentSpread: Int, perSpread: Int, total: Int, coverAlone: Boolean): List<Int> {
        if (total <= 0) return emptyList()
        val per = perSpread.coerceAtLeast(1)
        val spreadCount = MangaPaging.spreadCount(total, per, coverAlone)
        if (spreadCount <= 0) return emptyList()
        val cur = currentSpread.coerceIn(0, spreadCount - 1)
        val out = ArrayList<Int>()
        var s = cur + 1
        while (s < spreadCount && out.size < MAX_PAGES) {
            // 按 MangaPaging.pagesOfSpread 的口径取该 spread 的全部页
            val pages = MangaPaging.pagesOfSpread(s, per, total, coverAlone)
            for (p in pages) {
                if (p in 0 until total && out.size < MAX_PAGES) out.add(p)
            }
            s++
            if (per >= 2 && s > cur + SPREAD_AFTER) break
            if (per < 2 && out.size >= SINGLE_AFTER) break
        }
        return out.distinct()
    }

    /** 条漫：firstVisible 为视口首项索引，预加载其后 STRIP_BELOW 页（不含首页本身）。 */
    fun pagesForStrip(firstVisible: Int, total: Int): List<Int> {
        if (total <= 0) return emptyList()
        val first = firstVisible.coerceIn(0, total - 1)
        val out = ArrayList<Int>()
        var p = first + 1
        while (p < total && out.size < STRIP_BELOW && out.size < MAX_PAGES) {
            out.add(p); p++
        }
        return out
    }

    /** 从给定页集合中挑出尚未命中的页（已在缓存中的跳过，调用方据此决定是否真的解码）。 */
    fun missingPages(wanted: List<Int>, cached: Set<Int>, total: Int): List<Int> {
        if (total <= 0) return emptyList()
        return wanted.filter { it in 0 until total && it !in cached }.distinct()
    }

    /**
     * LRU 淘汰纯逻辑模拟（与 android.util.LruCache 的 put/get 语义对齐）：
     * - put 新页：先插入，按「最久未使用」顺序淘汰至总字节 <= maxBytes 或只剩新页；
     *   单页字节超过上限时直接不缓存（返回未命中该页）。
     * - get 命中：刷新为最近使用。
     * 返回淘汰后的键顺序列表（最久→最近），供单测断言淘汰顺序。
     */
    class LruSim(val maxPages: Int, val maxBytes: Long) {
        // LinkedHashMap 插入序即 LRU 序（最久在前），get 时移至尾部
        private val map = LinkedHashMap<Int, Long>() // page -> bytes
        private var bytes: Long = 0L

        fun get(page: Int): Long? {
            val v = map.remove(page) ?: return null
            map[page] = v
            return v
        }
        fun contains(page: Int): Boolean = map.containsKey(page)
        fun size(): Int = map.size
        fun totalBytes(): Long = bytes
        fun keysInLruOrder(): List<Int> = map.keys.toList()

        /** 放入一页；字节数超过上限则不放入并返回 false。成功返回 true。 */
        fun put(page: Int, sizeBytes: Long): Boolean {
            val sz = sizeBytes.coerceAtLeast(0L)
            if (sz > maxBytes) return false
            val old = map.remove(page)
            if (old != null) bytes -= old
            map[page] = sz
            bytes += sz
            // 张数上限
            while (map.size > maxPages && map.isNotEmpty()) {
                val eldest = map.entries.first().key
                // 保护刚放入的页不被自己淘汰：若最久即刚放入且只有它，停
                if (eldest == page && map.size == 1) break
                val removed = map.remove(eldest) ?: break
                bytes -= removed
            }
            while (bytes > maxBytes && map.isNotEmpty()) {
                val eldest = map.entries.first().key
                if (eldest == page && map.size == 1) break
                val removed = map.remove(eldest) ?: break
                bytes -= removed
            }
            return map.containsKey(page)
        }

        fun evictExcept(keep: Set<Int>) {
            val toRemove = map.keys.filter { it !in keep }
            for (k in toRemove) {
                val v = map.remove(k)
                if (v != null) bytes -= v
            }
        }
        fun clear() { map.clear(); bytes = 0L }
    }

    fun newLruSim(): LruSim = LruSim(MAX_PAGES, MAX_BYTES)
}
