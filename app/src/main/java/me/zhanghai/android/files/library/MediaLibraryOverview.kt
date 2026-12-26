package me.zhanghai.android.files.library

import me.zhanghai.android.files.core.media.MediaTypes

/** 单类型统计。 */
data class MediaTypeStats(
    val type: String,
    val total: Int,
    val finished: Int,
    val spentMs: Long,
    val avgRating: Double,
    val ratedCount: Int
)

/** 媒体库统计总览（纯函数产物）：按类型拆分 + 总计。 */
data class MediaLibraryOverview(
    val byType: List<MediaTypeStats>,
    val total: Int,
    val finished: Int,
    val spentMs: Long,
    val avgRating: Double,
    val ratedCount: Int
)

object MediaLibraryOverviewCalc {
    val TYPES = listOf(MediaTypes.TYPE_VIDEO, MediaTypes.TYPE_NOVEL, MediaTypes.TYPE_MANGA, MediaTypes.TYPE_PDF)

    /**
     * 纯函数：按类型统计条目数、已读完、累计时长、平均评分（仅计 rating>0）。
     * 调用方必须先按作用域过滤（本地只传本地条目、保险箱锁定时不要调用/不要传入保险箱条目），
     * 本函数不做作用域过滤以外的隔离——entries 已假设是可展示集合。
     */
    fun compute(entries: List<MediaEntry>): MediaLibraryOverview {
        val grouped = entries.groupBy { it.item.type }
        val byType = TYPES.map { type ->
            val list = grouped[type].orEmpty()
            val rated = list.filter { it.item.rating in 1..5 }
            MediaTypeStats(
                type = type,
                total = list.size,
                finished = list.count { it.readState == MediaReadState.FINISHED },
                spentMs = list.sumOf { it.item.spentMs.coerceAtLeast(0L) },
                avgRating = if (rated.isEmpty()) 0.0 else rated.sumOf { it.item.rating }.toDouble() / rated.size,
                ratedCount = rated.size
            )
        }
        val allRated = entries.filter { it.item.rating in 1..5 }
        return MediaLibraryOverview(
            byType = byType,
            total = entries.size,
            finished = entries.count { it.readState == MediaReadState.FINISHED },
            spentMs = entries.sumOf { it.item.spentMs.coerceAtLeast(0L) },
            avgRating = if (allRated.isEmpty()) 0.0 else allRated.sumOf { it.item.rating }.toDouble() / allRated.size,
            ratedCount = allRated.size
        )
    }
}
