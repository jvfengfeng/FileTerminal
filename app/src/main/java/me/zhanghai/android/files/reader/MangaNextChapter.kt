package me.zhanghai.android.files.reader

import me.zhanghai.android.files.core.media.MediaFileClassifier
import java.util.Locale

/** 漫画下一话续读纯逻辑（第 66 批）：读完最后一页时，在同目录（本地同文件夹 / 保险箱同父目录）
 *  按自然排序找下一本漫画。不做 IO：候选由调用方注入。
 *  候选口径与 MangaBooks.open 一致：漫画归档（cbz/cbr/rar/7z/zip）或图片文件夹；
 *  单张图片不作一本（与阅读器单图兼容打开区分：续读找的是“下一本”）。
 *  回收站条目（保险箱已进回收站）由调用方排除后传入，本文件再按 isTrashed 双重过滤。 */
object MangaNextChapter {

    data class Entry(
        val key: String,
        val name: String,
        val isDirectory: Boolean,
        val isTrashed: Boolean = false,
        /** 目录是否为图片文件夹（仅目录候选需要，调用方按“含图片”判定后注入）。 */
        val isImageFolder: Boolean = false
    )

    enum class Reason { FOUND, LAST, UNKNOWN_CURRENT }

    data class Decision(val reason: Reason, val next: Entry?)

    /** 是否可作为一本漫画续读对象。 */
    fun isMangaEntry(e: Entry): Boolean {
        if (e.isTrashed) return false
        return if (e.isDirectory) e.isImageFolder else MediaFileClassifier.isMangaFile(e.name)
    }

    /** 自然排序后的漫画候选列表（剔除回收站与非漫画）。 */
    fun sortedManga(entries: List<Entry>): List<Entry> =
        entries.filter { isMangaEntry(it) }
            .sortedWith(compareBy(NaturalOrder) { it.name })

    /** 判定当前项的下一本：currentKey 不在漫画候选内时按 UNKNOWN_CURRENT（调用方提示已是最后一话或无续读）。
     *  currentKey 匹配忽略大小写与前后空白，兼容本地路径/保险箱 nodeId 口径差异。 */
    fun nextOf(entries: List<Entry>, currentKey: String): Decision {
        val sorted = sortedManga(entries)
        val cur = currentKey.trim()
        val idx = sorted.indexOfFirst { it.key.equals(cur, ignoreCase = true) }
        if (idx < 0) return Decision(Reason.UNKNOWN_CURRENT, null)
        return if (idx + 1 < sorted.size) Decision(Reason.FOUND, sorted[idx + 1])
        else Decision(Reason.LAST, null)
    }

    /** 当前是否读到最后一页（分页模式）：total<=0 为 false；current 钳制后等于末页。 */
    fun isAtLastPage(currentPage: Int, totalPages: Int): Boolean {
        if (totalPages <= 0) return false
        return currentPage.coerceIn(0, totalPages - 1) >= totalPages - 1
    }

    /** 条漫滑到底判定：最后一个可见项为末页即到底。 */
    fun isStripAtBottom(firstVisible: Int, totalPages: Int): Boolean = isAtLastPage(firstVisible, totalPages)

    /** 提示文案。 */
    fun promptFor(decision: Decision): String = when (decision.reason) {
        Reason.FOUND -> "下一话：" + decision.next?.name.orEmpty()
        Reason.LAST -> "已是最后一话"
        Reason.UNKNOWN_CURRENT -> "已是最后一话"
    }

    /** 末页提示按钮文案。 */
    fun openLabel(decision: Decision): String = when (decision.reason) {
        Reason.FOUND -> "打开下一话"
        else -> "已是最后一话"
    }

    fun normalizeName(name: String): String = name.trim().lowercase(Locale.ROOT)
}
