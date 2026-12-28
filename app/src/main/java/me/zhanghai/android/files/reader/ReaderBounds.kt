package me.zhanghai.android.files.reader

/** 第 87 批：阅读器/播放器边界纯逻辑。集中钳制「进度恢复越界、空书/零页/零时长」口径，
 *  避免各界面自行 coerceIn 时在 total=0 时构造空区间（coerceIn(0,-1) 会抛 IllegalArgumentException）或直拼越界页码。 */
object ReaderBounds {

    /** 书籍章节数至少 1（Txt/Epub 解析失败也各留一章兜底）；<=0 按 1 章口径返回合法区间上界 0。 */
    fun chapterIndexClamped(requested: Int, chapterCount: Int): Int {
        val last = (chapterCount - 1).coerceAtLeast(0)
        return requested.coerceIn(0, last)
    }

    /** 章节标题/正文的安全索引：空列表返回 0 映射由调用方兜底文案处理；这里只钳制已有元素列表的访问。 */
    fun safeChapterIndex(index: Int, count: Int): Int = chapterIndexClamped(index, count)

    /** PDF/漫画页码恢复钳制：total<=0 返回 0（无页时调用方显示空状态，不进入正文渲染）。 */
    fun pageIndexClamped(requested: Int, totalPages: Int): Int {
        if (totalPages <= 0) return 0
        return requested.coerceIn(0, totalPages - 1)
    }

    /** PDF 零页判定：底层库报告 0 页（损坏/加密无页/空文件）即不可读，需显式错误态而非无限转圈。 */
    fun pdfZeroPages(nbPages: Int): Boolean = nbPages <= 0

    /** 漫画零页判定：归档内无图片页时显示明确空状态。 */
    fun mangaEmpty(totalPages: Int): Boolean = totalPages <= 0

    /** 第 115 批：PDF 翻页进度保存节流（各阅读器统一迟滞口径）。同页去重（跳过）；距上次保存不足 700ms 跳过（快速滚动/滑条拖动不逐页写盘）；到达末页必存（已读完不被节流窗口吞）。
     *  lastSaveAtMs 为 0（尚未存过）时 nowMs 远大于之，首次翻页必存。totalPages<=0 不触发末页必存。 */
    fun pdfPageDueForSave(previousSavedPage: Int, newPage: Int, lastSaveAtMs: Long, nowMs: Long, totalPages: Int): Boolean {
        if (newPage == previousSavedPage) return false
        if (totalPages > 0 && newPage >= totalPages - 1) return true
        return nowMs - lastSaveAtMs >= 700L
    }

    /** 视频零时长判定（已就绪但 duration<=0/UNSET）：不写「已播完」进度、不弹续播结束判定。 */
    fun videoZeroDuration(durationMs: Long): Boolean = durationMs <= 0L

    /** 进度恢复越界后的展示/落盘值：无总量时只钳下界，有总量钳到 [0,total]（视频位置口径，页码/章节用 0 基上界变体）。 */
    fun resumeMsClamped(savedMs: Long, durationMs: Long): Long {
        val pos = savedMs.coerceAtLeast(0L)
        return if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
    }
}