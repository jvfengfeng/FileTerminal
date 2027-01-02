package me.zhanghai.android.files.reader

/** 第 87 批：阅读器/播放器边界纯逻辑。集中钳制「进度恢复越界、空书/零页/零时长」口径，
 *  避免各界面自行 coerceIn 时在 total=0 时构造空区间（coerceIn(0,-1) 会抛 IllegalArgumentException）或直拼越界页码。 */
object ReaderBounds {

    /** 书籍章节数至少 1（Txt/Epub 解析失败也各留一章兜底）；<=0 按 1 章口径返回合法区间上界 0。 */
    fun chapterIndexClamped(requested: Int, chapterCount: Int): Int {
        val last = (chapterCount - 1).coerceAtLeast(0)
        return requested.coerceIn(0, last)
    }

    /** 第485批：小说章节恢复纯逻辑——与 PDF 第279批 pdfRestorePageIndex 同口径：Long 进度先钳到 Int 合法域再按章数钳制，避免污染大值（如 4294967297）直接 toInt() 截断回绕到小章。章节数未知（<=0）时返回 0。 */
    fun novelRestoreChapterIndex(savedValue: Long?, chapterCount: Int): Int =
        chapterIndexClamped((savedValue ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(), chapterCount)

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
    /** 第279批：从已存进度值恢复 PDF 0 基页码——值域为 Long 且可能为负或超过 Int，先钳到 Int 合法域，
     *  再按已知总页钳制；总页未知时只钳下界。污染的旧进度口径收口在此，避免恢复负页直接喂给底层渲染。 */
    fun pdfRestorePageIndex(savedValue: Long?, totalPages: Int): Int =
        pageIndexClamped((savedValue ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(), totalPages)

    // 第500批：活动层恢复口径收口——存量总页为 Long，超 Int.MAX 的污染总量（旧误存或异常备份导入）
    // 此前活动以 total.toInt() 截断回绕为负数，经 Int 版恢复恒回第 0 页（与 498 批 value 侧先钳后恢复
    // 防回绕同病）。本重载先把总页钳到 Int.MAX 合法域再走同一恢复，末页即 Int.MAX-1 不溢出。
    fun pdfRestorePageIndex(savedValue: Long?, totalPages: Long): Int =
        pdfRestorePageIndex(savedValue, totalPages.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt())

    /** 第303批：PDF 进度落盘值纯逻辑。PDF 下标为 0 基页码，停在最后一页时直接存下标会让媒体库百分比只到略低于 100 且 PdfReadingStats 与媒体库已读完判定不一致；最后一页补存总量。存量恰为总量的旧记录恢复时由 pdfRestorePageIndex 钳到末页，中间页逐值不变。与漫画第302批同口径。 */
    // 第498批：漫画已存进度恢复纯逻辑——与 pdfRestorePageIndex 同口径：Long 进度先钳到 Int 合法域再按总页钳制，
    // 存量恰为总量的旧记录回退末页，污染大值（超过 Int.MAX 的旧误存）不回绕到小页；总页未知回 0。
    fun mangaRestorePageIndex(savedValue: Long?, totalPages: Int): Int =
        pageIndexClamped((savedValue ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(), totalPages)

    // 第500批：打开恢复入口——已存总量可能是污染大值（超 Int.MAX），先钳到 Int 合法域再按实测总页恢复，
    // 避免已存总量直接 toInt 回绕喂错 defaultPage；已存总量缺失或非正时按实测总页钳制已存页码，页数变化后已存末页回落新末页。
    fun pdfRestorePageIndex500(savedValue: Long?, savedTotal: Long?, actualTotalPages: Int): Int {
        // 实测总页未知时回 0（现有 pdfRestorePageIndex 口径），不以已存总量猜测页码避免喂不存在的页。
        if (actualTotalPages <= 0) return 0
        return pageIndexClamped((savedValue ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(), actualTotalPages)
    }

    // 第500批：实测总页与已存总页不一致时的进度跟随谓词——页数变化后（文件替换增删页）恢复页已按新总页钳制，
    // 调用方须立即按新总页回写进度，否则落盘仍留旧总量与旧页码，媒体库百分比与下次恢复继续读旧口径。
    fun pdfTotalChanged500(savedTotal: Long?, actualTotalPages: Int): Boolean =
        actualTotalPages > 0 && (savedTotal ?: 0L) != actualTotalPages.toLong()

    fun pdfProgressValueForSave(currentPage: Int, totalPages: Int): Long {
        val t = totalPages.toLong()
        if (t <= 0L) return 0L
        val p = currentPage.toLong().coerceIn(0L, t - 1L)
        return if (p >= t - 1L) t else p
    }

    /** 第279批：PDF 打开失败文案——优先沿 cause 链识别加密/密码类，其次损坏类，最后归一为读取失败，
     *  不把底层英文裸串或类名透给用户；detail 保留截断后的可读原文供辨识。 */
    fun pdfOpenErrorLine(error: Throwable?): String {
        var cursor: Throwable? = error
        var sawPassword = false
        var sawCorrupt = false
        var sawOversize = false
        var hops = 0
        while (cursor != null && hops < 8) {
            val msg = (cursor.message ?: "").lowercase(java.util.Locale.ROOT)
            val typeName = cursor.javaClass.simpleName.lowercase(java.util.Locale.ROOT)
            if (msg.contains("password") || msg.contains("encrypt") || msg.contains("密码") || msg.contains("加密")
                || msg.contains("correct password") || typeName.contains("password")) {
                sawPassword = true
            }
            // 第322批：保险箱 PDF 经 BookLoader.readAll 内存解密时超上限抛「文件过大（超过 128 MB）」，
            // 以及堆不足直接 OutOfMemoryError；归一为超限文案而不是含糊的读取失败，用户才知道须拆分或转存
            if (msg.contains("过大") || msg.contains("too large") || typeName.contains("outofmemory") || msg.contains("out of memory")) {
                sawOversize = true
            }
            if (msg.contains("corrupt") || msg.contains("invalid") || msg.contains("损坏") || msg.contains("格式")
                || typeName.contains("zip") || typeName.contains("invalid") || typeName.contains("corrupt")) {
                sawCorrupt = true
            }
            cursor = cursor.cause
            hops++
        }
        val category = when {
            sawPassword -> "文件可能已加密或需要密码，无法直接打开"
            sawOversize -> "文件过大，超过内存解密上限（128 MB），无法直接打开"
            sawCorrupt -> "文件可能已损坏或格式不支持，无法读取页面"
            else -> "无法读取文件，请确认文件完整后重试"
        }
        // 第303批：detail 不再透出含本地路径或保险箱页名的原始异常串，只留归类句（与漫画损坏页第302批同口径）
        return "无法打开 PDF：" + category + "。"
    }

    /** 第279批：缩略图失败降级占位文案——无图时显页码加不可用说明，不再永久转圈。 */
    fun pdfThumbPlaceholderLine(pageIndex: Int): String =
        (pageIndex + 1).coerceAtLeast(1).toString() + " 页 · 暂不可用"

    /** 第279批：本次会话内缩略图失败页集合的追加口径——已失败页不再纳入重试，已在集合内原样返回新集合。 */
    fun pdfThumbFailedWith(failed: Set<Int>, page: Int): Set<Int> =
        if (page < 0 || failed.contains(page)) failed else failed + page

    /** 第279批：某页是否应展示失败占位——不在缓存且已标记失败时为真，可用页与未试页走既有占位。 */
    fun pdfThumbShouldShowFailure(hasBitmap: Boolean, failed: Set<Int>, page: Int): Boolean =
        !hasBitmap && failed.contains(page)

}