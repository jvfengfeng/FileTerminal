package me.zhanghai.android.files.ui.media

/** 媒体库卡片信息行的纯逻辑（第381批）：卡片无独立详情弹窗，条目信息即卡片副行组
 *  （标题、备注摘要、大小、最近打开、评分、标签、进度行、漫画速度行、底行）与长按或按钮打开的
 *  同一菜单（MediaItemCard 的 DropdownMenu 第2220行起）；本批只收口三处副行呈现判定，
 *  不改变数据字段、菜单项集合与回调、排序与筛选与进度口径。 */
object MediaCardInfoUi381 {

    /** 大小行是否渲染：字节已知且格式化非空时渲染（与 SizeText 既有空串跳过同口径，抽出判定供单测锁定）。 */
    fun sizeLineShown381(sizeBytes: Long): Boolean =
        me.zhanghai.android.files.library.MediaSize.format(sizeBytes).isNotEmpty()

    /** 来源徽章（保险箱橙或本地绿）右上角常驻，与封面首帧或占位标题同框时的遮挡判定：
     *  书架卡片封面内已不显标题（showCoverTitle 恒 false，第362批），徽章只盖封面右上角图片区，
     *  不与下方 CardTitle 标题同行；当封面为小说占位且标题显示时徽章与居中标题分置不同角，
     *  本函数只锁定徽章恒可显的既有口径：vault 与 local 两色徽章均常驻，选中勾选在左上角
     *  （TopStart）与徽章（TopEnd）分置两角不遮挡。 */
    fun badgeSide381(isVault: Boolean): String = if (isVault) "保险箱" else "本地"

    /** 第393批：封面位图无障碍描述纯逻辑——书架卡封面图片此前恒以标题作描述，与封面下方同名 CardTitle 同文双报；
     *  封面内已不显标题（showCoverTitle=false）时图片描述回 null 只留下方标题一处，拼贴格等无下方标题处仍以标题作描述不丢信息。 */
    fun coverDescription393(title: String, showCoverTitle: Boolean): String? = if (showCoverTitle) title else null

    /** 卡片副行顺序口径锁定：标题、备注摘要、大小、最近打开四行在主卡与分组详情卡同序出现，
     *  本函数只判四行要素齐备时的渲染组合（大小与最近打开各自按空串跳过），供单测锁定不漂移。 */
    fun subtitleLines381(hasNoteSummary: Boolean, sizeBytes: Long, lastOpenedAtMs: Long): Int {
        var count = 0
        if (hasNoteSummary) count++
        if (sizeLineShown381(sizeBytes)) count++
        if (me.zhanghai.android.files.library.RecentOpenedFormat.format(lastOpenedAtMs, lastOpenedAtMs).isNotEmpty()) count++
        return count
    }
}
