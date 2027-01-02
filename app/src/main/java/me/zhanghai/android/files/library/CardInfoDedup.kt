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

    // 第393批：手动已读完标记纯逻辑——readOverride=true 时 MediaEntry.readState 报已读完，但进度条百分比仍按原始进度显示（如进度 42%），
    // 卡片文字面与已读状态矛盾且筛选已读完里能搜到却看不出标记；此处进度行在手动已读完且百分比未满时改报已读完三字（满一百时保已读完 100% 原口径）。
    fun progressLineText393(percent: Int, readFinished: Boolean): String {
        val clamped = percent.coerceIn(0, 100)
        if (readFinished && clamped < 100) return "已读完"
        return percentText(clamped)
    }

    // 第393批：底部行已读完段纯逻辑——进度行百分比文案已显示时已担当标记（进度行或本批口径），底部行不再复读；
    // 无百分比文案（无进度或文案被门控收口）时手动已读完只在底部行补一段已读完（与收藏标记同行可辨），自动满百分不补（避免与收藏行重复报已读完百分）。
    // 第393批：分组详情卡标记行纯逻辑——组内卡此前只渲染标题备注大小最近打开，无收藏已读标记与进度行（进度数据仍可经筛选搜到但卡面不可见）；
    // 此口径仅在组内卡底行补收藏与手动已读完段（与主卡底行同文同序），不加进度条避免组内卡与主卡渲染分叉过大亦不重复百分比。
    // 第540批：卡片标题读屏纯逻辑——CardTitle 按设置行数（1~3 行）省略截断且无整句读屏，长标题（如小说长书名）只剩可见行；
    // 此口径标题为空回空串（调用方卡片整体点击已有覆盖，空标题不虚构文案），非空回 trim 整值。视觉行数/字号设置档不变，主卡/组内卡/继续卡同源。
    fun cardTitleContentDescription540(title: String?): String = title?.trim().orEmpty()

    // 第557批：最近卡手动已读完标记纯逻辑——最近区条目在菜单可标记已读完（readOverride=true），
    // 但卡底行口径与继续卡同源走 finishedProgressSummary 收口后恒空，手动已读完且百分比未满时卡面无已读完字样，
    // 与393批继续卡同问题面（筛选已读完可搜到却看不出标记）；此口径仅手动已读完且非满百分时底行回已读完一段，
    // 满百分（进度行已报已读完 100%）与非手动已读完皆回空不复读；收藏同时为真时与收藏标记同行可辨。
    fun recentReadFinishedLine557(readFinished: Boolean, hasPercent: Boolean, percent: Int, favorite: Boolean): String {
        if (!readFinished) return ""
        if (hasPercent && isFinished(percent)) return ""
        if (favorite) return "★ 收藏 · 已读完"
        return "已读完"
    }

    // 第557批：最近卡与继续卡同型卡底行渲染门纯逻辑——最近卡底行 Row 此前无条件渲染 Text（空串时仍占一行高带菜单钮），
    // 与继续卡（段空以 Spacer 占位、底行文非空才渲染 Text）及 hasBottomLine 门控口径分叉；
    // 此口径底行文为空时不渲染 Text 只留 Spacer 占位（菜单钮位置不变），非空时同既有逻辑渲染。
    fun showBottomText557(bottomText: String?): Boolean = !bottomText.isNullOrEmpty()

    fun groupMarkLine393(favorite: Boolean, readFinished: Boolean): String {
        val parts = ArrayList<String>()
        if (favorite) parts.add("★ 收藏")
        if (readFinished) parts.add("已读完")
        return parts.joinToString(" · ")
    }

    fun bottomLineWithRead393(favorite: Boolean, readFinished: Boolean, hasPercentText: Boolean, progressSummary: String?, spentMs: Long, formatSpent: (Long) -> String): String {
        val base = bottomLine(favorite, progressSummary, spentMs, formatSpent)
        if (!readFinished || hasPercentText) return base
        return if (base.isEmpty()) "已读完" else base + " · 已读完"
    }

    /** 是否已读完（进度行与底部行都不再重复「已读完」时由界面以此判定，100 才算）。 */
    fun isFinished(percent: Int): Boolean = percent.coerceIn(0, 100) >= 100

    /** Locale.ROOT 固定格式的累计时长（复用 MediaLibraryQuery.formatSpent 口径的入口）。 */
    fun formatSpentMs(ms: Long): String = MediaLibraryQuery.formatSpent(ms)

    // B422_NEAR_FINISHED
    fun nearFinishedText422(percent: Int): String {
        val p422 = percent.coerceIn(0, 100)
        return if (p422 in 95..99) "接近看完" else ""
    }

    // B422_CARD_DETAIL_CONSISTENT
    fun cardDetailConsistent422(cardPercent: Int?, entryPercent: Int?): Boolean = cardPercent == entryPercent

    // B422_RESUME_LINE
    fun resumeLine422(positionMs: Long, totalMs: Long): String {
        if (totalMs <= 0L) return ""
        val pos422 = positionMs.coerceIn(0L, totalMs)
        val pct422 = ((pos422 * 100L + totalMs / 2L) / totalMs).toInt().coerceIn(0, 100)
        val rem422 = totalMs - pos422
        val remSec422 = rem422 / 1000L
        val remText422 = if (rem422 <= 0L) "" else " · 还剩 " + remSec422 + " 秒"
        return "已播 " + pct422 + "%" + remText422
    }

    // 第459批：续播弹窗正文纯逻辑——首行报上次位置与是否继续，第二行只报已播百分比与剩余时长；
    // 剩余时长按分向上取整避开秒数误读，总长未知或已播完时第二行按口径省略或只报百分比。
    fun resumePromptText459(positionMs: Long, totalMs: Long, positionText: String): String {
        val first459 = "上次播放到 " + positionText.trim() + "，是否继续上次位置？"
        if (totalMs <= 0L) return first459
        val pos459 = positionMs.coerceIn(0L, totalMs)
        val pct459 = ((pos459 * 100L + totalMs / 2L) / totalMs).toInt().coerceIn(0, 100)
        val remMs459 = totalMs - pos459
        val remText459 = when {
            remMs459 <= 0L -> ""
            remMs459 < 60000L -> " · 还剩 " + (remMs459 / 1000L) + " 秒"
            else -> " · 还剩 " + ((remMs459 + 59999L) / 60000L) + " 分钟"
        }
        return first459 + "\n" + "已播 " + pct459 + "%" + remText459
    }

    // 第503批：条目菜单项图标去重纯逻辑——同一菜单内自定义封面/编辑备注/重命名显示名/编辑标签四项同用 Edit 图标扫读难分辨；
    // 此口径按动作分图标（封面 Image、备注 Note、重命名 DriveFileRenameOutline、标签 LocalOffer），恢复自动封面无图标项保持原样由调用方无图渲染。
    fun menuItemIcon503(action: String): String = when (action) {
        "customCover" -> "image"
        "note" -> "note"
        "rename" -> "rename"
        "tags" -> "tag"
        "group" -> "folder"
        "refreshCover" -> "refresh"
        "favorite" -> "star"
        "unfavorite" -> "starBorder"
        "rating" -> "starBorder"
        else -> ""
    }

    // 第503批：危险菜单项显隐色纯逻辑——删除/移出类菜单项文字与图标须 error 色与普通项区分（DialogText.isDangerousLabel 同口径）；
    // 分组卡删除分组、组内卡移出分组、主卡移出媒体库均归危险，收藏/评分/备注等普通项不染。
    fun dangerMenuItem503(label: String?): Boolean = DialogText.isDangerousLabel(label)

    // 第503批：继续卡（RecentCard）与主卡菜单口径对齐谓词——继续卡菜单此前缺收藏/标记已读完/编辑标签/评分/移出媒体库五项，
    // 同一媒体库条目在两种卡面菜单不一致且移出入口在继续卡无处可达；此口径继续卡补齐与主卡同序同文案（收藏、已读完、标签、评分、备注、重命名、加入分组、封面三项、移出媒体库），
    // 本函数只判继续卡条目是否有真实 MediaItem 承载收藏/评分/标签状态（item 为 null 时仅封面三项与加入分组，状态类项回落隐藏避免假状态）。
    fun recentCardHasStatusActions503(hasItem: Boolean): Boolean = hasItem

    // B422_FINISHED_STATE
    fun finishedStateText422(percent: Int, readFinished: Boolean): String {
        val p422 = percent.coerceIn(0, 100)
        if (readFinished && p422 < 100) return "已读完"
        if (p422 >= 100) return "已读完 100%"
        val near422 = nearFinishedText422(p422)
        return if (near422.isNotEmpty()) near422 + " " + p422 + "%" else percentText(p422)
    }
}
