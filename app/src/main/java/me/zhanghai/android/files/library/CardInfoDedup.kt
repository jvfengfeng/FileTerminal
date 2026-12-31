package me.zhanghai.android.files.library

import java.util.Locale

/** 卡片信息去重与显示优先级纯逻辑（第 80 批 UI 修复）：决定书架卡片底部行的合并文案与进度行显隐，避免同一信息重复出现。
 *  优先级（从高到低选一行展示，完整信息仍可由原有详情/菜单查看）：
 *    1) 收藏标记（★ 收藏）—— 用户主动标记，最重要；
 *    2) 进度摘要（读到第 N 章 / 第 N/M 页 / 看到 MM:SS）—— 续看入口的核心信息；
 *    3) 累计时长（累计 X）—— 无进度时才回退显示；
 *  收藏与进度可同行拼接（「★ 收藏 · 进度摘要」），累计时长与进度同行不并列（避免与进度条旁的百分比重复）。
 *  进度行（ProgressLine）由界面决定：总量已知时显示进度条与百分比，本逻辑只管底部行去重。 */
object CardInfoDedup {

    /** 底部行合并文案：收藏优先并与进度摘要同行，累计时长仅在无进度摘要时拼入。 */
    fun bottomLine(
        favorite: Boolean,
        progressSummary: String?,
        spentMs: Long,
        formatSpent: (Long) -> String
    ): String {
        val parts = ArrayList<String>()
        if (favorite) parts.add("★ 收藏")
        val summary = progressSummary?.trim().orEmpty()
        if (summary.isNotEmpty()) {
            parts.add(summary)
        } else if (spentMs > 0L) {
            parts.add("累计 " + formatSpent(spentMs))
        }
        return parts.joinToString(" · ")
    }

    /** 是否需要显示底部行：三者皆空时不渲染空行占位，避免与菜单按钮挤压。 */
    fun hasBottomLine(favorite: Boolean, progressSummary: String?, spentMs: Long): Boolean {
        if (favorite) return true
        if (!progressSummary.isNullOrBlank()) return true
        return spentMs > 0L
    }

    /** 进度行百分比文案（与既有 ProgressLine 同口径，抽出便于单测）：100 显示已读完。 */
    fun percentText(percent: Int): String {
        val clamped = percent.coerceIn(0, 100)
        return if (clamped >= 100) "已读完 100%" else "进度 " + clamped + "%"
    }

    // 第233批：已读完时底部行不再重复进度摘要——百分比行已显示已读完 100%，同条目的页码或章节摘要与之同义重复；未读完原样返回，空摘要保持空
    fun finishedProgressSummary(progressSummary: String?, finishedByPercent: Boolean): String? {
        if (finishedByPercent) return null
        return progressSummary
    }

    // 第269批：进度行（进度条 + 百分比文案）已显示时，底部行不再重复同源进度摘要（读到第 N 章、第 N / M 页、看到 MM:SS 均与百分比同源）；无百分比行时原样显示
    fun visibleProgressSummary(progressSummary: String?, hasPercent: Boolean): String? =
        if (hasPercent) null else progressSummary

    // 第327批：网格卡片副行去重纯逻辑——底部行已报累计时长时，进度行百分比文案不再同卡重复报时长类信息，
    // 由界面以 hasBottomSpent 代入判定；本函数只管百分比文案本身在已报时长时收口，避免同卡两行时长双报。
    fun percentTextGatedByBottomSpent(percent: Int, bottomHasSpent: Boolean): String =
        if (bottomHasSpent) "" else percentText(percent)

    // 第371批：继续卡进度行百分比文案门控纯逻辑——继续观看卡底部行已以进度摘要（读到第 N 章/页、看到 MM:SS，
    // 与进度条百分比同源）与收藏/累计同行报告时，上方进度行百分比文案与之同值双报（ProgressLine 本行仅进度条），
    // 本口径底部已报进度段时百分比文案收口、进度条本身保留；底部仅收藏或累计时长时百分比文案照常，327 批门控同源。
    fun continuePercentText371(percent: Int, bottomHasProgressSummary: Boolean): String =
        if (bottomHasProgressSummary) "" else percentText(percent)

    /** 是否已读完（进度行与底部行都不再重复「已读完」时由界面以此判定，100 才算）。 */
    fun isFinished(percent: Int): Boolean = percent.coerceIn(0, 100) >= 100

    /** Locale.ROOT 固定格式的累计时长（复用 MediaLibraryQuery.formatSpent 口径的入口）。 */
    fun formatSpentMs(ms: Long): String = MediaLibraryQuery.formatSpent(ms)
}