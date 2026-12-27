package me.zhanghai.android.files.library

import java.util.Locale

/** 第 86 批：进度摘要显示侧钳制纯逻辑（写入侧各阅读器已自行钳制，历史数据/外部文件变更后可能出现越界值，展示层统一钳制，避免「第 -1 章」「第 999 / 20 页」误导文案）。
 *  口径与既有 percent 同源：总量未知（total<=0）不拼分母；当前值钳到 0..total（有总量时）或 >=0（无总量时）。 */
object ProgressSummaryText {

    /** 章节型（小说）：「读到第 N 章」，N 为 value+1 钳制后 1 基。value 为负钳为第 1 章。 */
    fun chapterLine(value: Long): String {
        val chapter = (value.coerceAtLeast(0L) + 1L)
        return "读到第 " + chapter + " 章"
    }

    /** 页码型（漫画）：「第 N 页」，N 为 value+1；有总量时钳到总页数以内，无总量时只钳下界。 */
    fun pageLine(value: Long, total: Long): String {
        val pos = value.coerceAtLeast(0L)
        val page = if (total > 0L) minOf(pos, total - 1L) + 1L else pos + 1L
        return if (total > 0L) "第 " + page + " / " + total + " 页" else "第 " + page + " 页"
    }

    /** PDF 型：与 pageLine 同口径（有总量拼分母，无总量只页码）。 */
    fun pdfLine(value: Long, total: Long): String = pageLine(value, total)

    /** 视频型：「看到 MM:SS」；毫秒负数按 0，分钟不封顶（与既有 PlayerActivity 钳制口径一致：秒数截断、%02d）。 */
    fun videoLine(ms: Long): String {
        val sec = ms.coerceAtLeast(0L) / 1000L
        return "看到 " + String.format(Locale.ROOT, "%02d:%02d", sec / 60L, sec % 60L)
    }

    /** 按类型分发（与 MediaLibraryActivity.progressSummary 原口径一致，仅多钳制）；未知类型回退「上次阅读」。 */
    fun summary(type: String, value: Long, total: Long): String = when (type) {
        MediaLibrary.TYPE_NOVEL -> chapterLine(value)
        MediaLibrary.TYPE_MANGA -> pageLine(value, total)
        MediaLibrary.TYPE_PDF -> pdfLine(value, total)
        MediaLibrary.TYPE_VIDEO -> videoLine(value)
        else -> "上次阅读"
    }
}