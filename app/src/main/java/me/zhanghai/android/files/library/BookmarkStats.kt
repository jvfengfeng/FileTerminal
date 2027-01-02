package me.zhanghai.android.files.library

/** 媒体库书签数量统计纯逻辑：四类书签（小说/漫画/PDF/视频）总数，只计数字、不含任何书签内容。
 *  countsFromMaps 按作用域隔离汇总：入参为各类型 key->该条目书签数映射，scope="vault" 只计保险箱条目（v: key），
 *  其余（含本地）只计非保险箱条目；负数计数按 0 钳制。
 *  调用方在统计总览中以 dataScope 传入（overview==null 时不展示，保险箱锁定时不显示保险箱书签数——
 *  既有上锁清内存口径同样保证漫画/PDF/视频保险箱书签不留在内存）。纯内存计算，不解密、不落盘。 */
object BookmarkStats {
    data class Count(val novel: Int, val manga: Int, val pdf: Int, val video: Int) {
        val total: Int get() = novel + manga + pdf + video
    }

    fun counts(novel: Int, manga: Int, pdf: Int, video: Int): Count =
        Count(novel.coerceAtLeast(0), manga.coerceAtLeast(0), pdf.coerceAtLeast(0), video.coerceAtLeast(0))

    fun countsFromMaps(
        novel: Map<String, Int>, manga: Map<String, Int>, pdf: Map<String, Int>, video: Map<String, Int>, scope: String
    ): Count {
        val wantVault = scope == "vault"
        fun sumOf(map: Map<String, Int>): Int =
            map.entries.filter { it.key.startsWith("v:") == wantVault }.sumOf { it.value.coerceAtLeast(0) }
        return counts(sumOf(novel), sumOf(manga), sumOf(pdf), sumOf(video))
    }

    /** 文案：各类书签数与总数；四类皆 0 只显示「书签 0 个」。 */
    fun lineOf(c: Count): String =
        if (c.total <= 0) "书签 0 个"
        else "书签：共 " + c.total + " 个 · 小说 " + c.novel + " · 漫画 " + c.manga + " · PDF " + c.pdf + " · 视频 " + c.video

    fun summaryLine(c: Count): String = lineOf(c)

    // 第598批：统计总览书签行整句读屏纯逻辑——summaryLine 四类计数拼长行，统计弹窗同屏评分/收藏/未分组三行已接整句读屏，
    // 书签行 Text 无整句读屏时只听可见截断段。此口径与 summaryLine 同源整句（负计数钳零经 counts 收口），
    // 供总览书签行 contentDescription 承接，视觉长行不变；作用域隔离由 countsFromMaps 守卫不变。
    fun summaryContentDescription598(c: Count): String = summaryLine(counts(c.novel, c.manga, c.pdf, c.video))
}
