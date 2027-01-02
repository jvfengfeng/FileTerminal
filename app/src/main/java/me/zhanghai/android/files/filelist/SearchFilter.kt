package me.zhanghai.android.files.filelist

import java.util.Locale

/** 本地文件搜索筛选纯逻辑（第 78 批）：在既有文件名搜索结果之上按类型/大小范围/修改时间组合筛选，不做 IO、不读盘。
 *  类型口径与文件列表既有扩展名口径一致（小写、去点；目录类型为空串，筛选类型时目录仅在未选类型或选「全部」时保留）；
 *  大小：字节区间 [minBytes, maxBytes]，null=不限；负值钳 0，min 大于 max 时交换；目录大小在部分平台为 0/不可靠，
 *  设了大小范围时目录不纳入（与「按大小找文件」口径一致）；修改时间：毫秒闭区间 [fromMs, toMs]，null=不限，
 *  from 大于 to 时交换；时间用调用方传入的 epoch 毫秒（FileItem.attributes.lastModifiedTime().toMillis()），不用 java.time。 */
object SearchFilter {

    enum class Kind(val label: String) {
        ALL("全部"),
        FILE("仅文件"),
        DIRECTORY("仅文件夹"),
        IMAGE("图片"),
        VIDEO("视频"),
        AUDIO("音频"),
        DOCUMENT("文档"),
        ARCHIVE("压缩包"),
        OTHER("其他")
    }

    val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif")
    val VIDEO_EXTS = setOf("mp4", "mkv", "avi", "mov", "3gp", "webm", "m4v")
    val AUDIO_EXTS = setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "opus")
    val DOCUMENT_EXTS = setOf("txt", "md", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "epub", "mobi", "csv", "json", "xml", "html", "htm")
    val ARCHIVE_EXTS = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "cbz")

    /** 规范化扩展名：trim、去前导点、小写（Locale.ROOT）。 */
    fun normalizeExt(ext: String?): String {
        if (ext.isNullOrEmpty()) return ""
        return ext.trim().removePrefix(".").lowercase(Locale.ROOT)
    }

    /** 按扩展名归类（目录由调用方先判 isDirectory，不走此函数）。 */
    fun kindOfExt(ext: String?): Kind {
        return when (normalizeExt(ext)) {
            in IMAGE_EXTS -> Kind.IMAGE
            in VIDEO_EXTS -> Kind.VIDEO
            in AUDIO_EXTS -> Kind.AUDIO
            in DOCUMENT_EXTS -> Kind.DOCUMENT
            in ARCHIVE_EXTS -> Kind.ARCHIVE
            else -> Kind.OTHER
        }
    }

    data class Filter(
        val kind: Kind = Kind.ALL,
        val minBytes: Long? = null,
        val maxBytes: Long? = null,
        val fromMs: Long? = null,
        val toMs: Long? = null
    ) {
        /** 规范化后筛选（大小/时间区间交换并钳非负），供判定与展示共用。 */
        val normalized: Filter get() = normalize(this)

        val isEmpty: Boolean get() = normalized.kind == Kind.ALL && normalized.minBytes == null && normalized.maxBytes == null && normalized.fromMs == null && normalized.toMs == null
    }

    fun normalize(f: Filter): Filter {
        var minB = f.minBytes?.coerceAtLeast(0L)
        var maxB = f.maxBytes?.coerceAtLeast(0L)
        if (minB != null && maxB != null && minB > maxB) {
            val tmp = minB; minB = maxB; maxB = tmp
        }
        var from = f.fromMs
        var to = f.toMs
        if (from != null && to != null && from > to) {
            val tmp = from; from = to; to = tmp
        }
        return Filter(f.kind, minB, maxB, from, to)
    }

    /** 单项是否通过筛选：目录在选类型（非 ALL/DIRECTORY）时不通过；设了大小范围时目录不通过；其余按区间闭包含判定。 */
    fun matchesExt(
        isDirectory: Boolean,
        ext: String?,
        sizeBytes: Long,
        lastModifiedMs: Long,
        filter: Filter
    ): Boolean {
        val f = filter.normalized
        if (f.kind == Kind.DIRECTORY && !isDirectory) return false
        if (f.kind != Kind.ALL && f.kind != Kind.DIRECTORY && isDirectory) return false
        if (f.kind == Kind.FILE && isDirectory) return false
        if (!isDirectory) {
            if (f.kind != Kind.ALL && f.kind != Kind.FILE && f.kind != Kind.DIRECTORY) {
                if (kindOfExt(ext) != f.kind) return false
            }
        }
        if (f.minBytes != null || f.maxBytes != null) {
            if (isDirectory) return false
            val size = sizeBytes.coerceAtLeast(0L)
            if (f.minBytes != null && size < f.minBytes) return false
            if (f.maxBytes != null && size > f.maxBytes) return false
        }
        if (f.fromMs != null && lastModifiedMs < f.fromMs) return false
        if (f.toMs != null && lastModifiedMs > f.toMs) return false
        return true
    }

    /** 整批筛选（保持输入顺序）：返回 (通过项数, 总数) 供结果计数；filter 为空时原样全部通过。 */
    fun applyTo(entries: List<Entry>, filter: Filter): List<Entry> {
        if (filter.isEmpty) return entries
        return entries.filter { matchesExt(it.isDirectory, it.ext, it.sizeBytes, it.lastModifiedMs, filter) }
    }

    data class Entry(
        val name: String,
        val ext: String?,
        val sizeBytes: Long,
        val lastModifiedMs: Long,
        val isDirectory: Boolean
    )

    /** 第283批：结果计数钳制——shown 与 total 均负值归零、shown 不超过 total，避免计数大于列表实际（长路径重名合并、进度回调重发等口径漂移时计数虚高）。 */
    fun clampShown(shown: Int, total: Int): Int {
        val t = total.coerceAtLeast(0)
        return shown.coerceIn(0, t)
    }

    /** 结果计数文案：筛选中「符合 X / 共 Y 项」；未筛选「共 Y 项」。 */
    fun countLine(shown: Int, total: Int, filter: Filter): String {
        val t = total.coerceAtLeast(0)
        return if (filter.isEmpty) "共 " + t + " 项" else "符合 " + clampShown(shown, t) + " / 共 " + t + " 项"
    }

    /** 第 117 批：文件列表空状态文案口径（纯逻辑）。工具栏计数行已区分「符合 X / 共 Y」，
     *  空状态跟随同一口径：搜索中且无结果与真空文件夹分开说，避免「无文件」掩盖搜索无命中误以为文件夹真空。 */
    // 第349批：搜索无命中提示里的搜索词钳制纯逻辑——长搜索词原串直拼（40 字以上）把空提示撑成多行挤压确定区；
    // trim 后超 24 字首 11 加省略号加尾 12 共 24 字，短词与空词口径不变，实际搜索词不变。
    const val MAX_EMPTY_HINT_QUERY_CHARS: Int = 24
    fun emptyHintQuery349(query: String?): String {
        val raw = query?.trim().orEmpty()
        if (raw.length <= MAX_EMPTY_HINT_QUERY_CHARS) return raw
        val head = (MAX_EMPTY_HINT_QUERY_CHARS - 1) / 2
        val tail = MAX_EMPTY_HINT_QUERY_CHARS - 1 - head
        return raw.substring(0, head) + "…" + raw.substring(raw.length - tail)
    }

    fun emptyHint(isSearching: Boolean, hasActiveFilter: Boolean, query: String?): String {
        val q = emptyHintQuery349(query)
        return when {
            isSearching && q.isNotEmpty() -> "没有找到「" + q + "」。换个关键词，或清除搜索查看全部文件。"
            isSearching && hasActiveFilter -> "没有符合筛选条件的文件。调整筛选或清除筛选试试。"
            else -> "这里还没有文件。点工具栏新建文件/文件夹，或把文件移到这里。"
        }
    }

    /** 第306批：全部命中均被隐藏开关过滤时的空状态文案——文件夹并非真空，旧口径误报「这里还没有文件」。 */
    fun hiddenOnlyEmptyHint(): String =
        "这里只有隐藏文件。打开工具栏菜单里的「显示隐藏文件」就能看到它们。"

    // 第412批：文件列表失败重试入口显隐纯逻辑——与工具栏刷新、下拉刷新同走 reload，仅失败且无文件（错误区可见）时显，
    // 与加载、成功、空状态三态互斥不同时在场，避免错误区与刷新圈同显双入口。
    fun shouldShowErrorRetry412(isFailure: Boolean, hasFiles: Boolean): Boolean = isFailure && !hasFiles

    // 第412批：失败副标题泛化标记显隐纯逻辑——有文件失败走 Toast 详细文案时副标题再显 Error 与 Toast 同义双报（第255批已收口无文件分支）；
    // 此口径有文件失败也不再显泛化标记，无文件失败错误区已显详细文案同样不显，恒 false 保留函数供回归对照。
    fun shouldShowFailureSubtitle412(isFailure: Boolean, hasFiles: Boolean): Boolean = false

    // 第586批：筛选摘要字节格式化纯逻辑——与 CacheUsage.format 同算法同 Locale.ROOT 口径（负钳 0 B、千字节内整字节、恰千进制一位小数加单位），
    // 供 summaryLine 复用（对话框头部与工具栏副标题共用此摘要，旧口径直拼原始字节数在十一位数时把筛选段挤出折外）。不 import library 层保持 SearchFilter 纯逻辑零依赖。
    fun formatBytes586(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1024L) return bytes.toString() + " B"
        val units = listOf("KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var unit = "B"
        for (u in units) {
            if (v < 1024.0) break
            v /= 1024.0
            unit = u
        }
        return String.format(Locale.ROOT, "%.1f %s", v, unit)
    }

    /** 筛选摘要（供对话框头部/工具栏）：空筛选空串；非空拼类型 + 大小 + 时间片段。 */
    fun summaryLine(filter: Filter): String {
        val f = filter.normalized
        if (f.isEmpty) return ""
        val parts = ArrayList<String>()
        if (f.kind != Kind.ALL) parts.add(f.kind.label)
        if (f.minBytes != null || f.maxBytes != null) {
            parts.add("大小 " + (f.minBytes?.let { formatBytes586(it) } ?: "0 B") + "–" + (f.maxBytes?.let { formatBytes586(it) } ?: "不限"))
        }
        if (f.fromMs != null || f.toMs != null) {
            parts.add("时间 " + (f.fromMs?.toString() ?: "不限") + "–" + (f.toMs?.toString() ?: "不限"))
        }
        return parts.joinToString(" · ")
    }

    // 第239批：搜索副标题单行拼接纯逻辑。基础计数行 getSubtitle 已含总数（目录加文件数），
    // 旧口径再拼 countLine 的「共 Y 项」使总数同行重复；此口径仅在有筛选时补「符合 X 项」加筛选摘要，
    // 无筛选时只留基础计数行，空段过滤避免悬空分隔符。countLine 与 summaryLine 既有口径不变。
    fun subtitleLine(base: String, shown: Int, total: Int, filter: Filter): String {
        val parts = ArrayList<String>()
        val baseText = base.trim()
        if (baseText.isNotEmpty()) parts.add(baseText)
        if (!filter.isEmpty) parts.add("符合 " + clampShown(shown, total) + " 项")
        val summary = summaryLine(filter)
        if (summary.isNotEmpty()) parts.add(summary)
        return parts.joinToString(" · ")
    }

    // 第261批：搜索展开态显隐纯逻辑——展开时工具栏标题与搜索框同为当前输入上下文，只留搜索框；收起时标题恢复。筛选摘要与副标题计数在展开态同屏时仍由副标题承载，不另设第二处计数。
    fun shouldShowToolbarTitle(searchExpanded: Boolean): Boolean = !searchExpanded

    fun shouldShowSubtitleWhileSearching(searchExpanded: Boolean, isSearching: Boolean): Boolean = isSearching && !searchExpanded

    fun searchedEmptyShouldClearSubtitle(isSearching: Boolean, shownCount: Int, isSuccess: Boolean): Boolean = isSearching && shownCount <= 0 && isSuccess

    // 第502批：搜索控件三态呈现纯逻辑——展开搜索框时工具栏副标题区与搜索框同屏，计数行藏起只留搜索框
    // （shouldShowSubtitleWhileSearching 口径接线：展开恒藏、收起且搜索中保留），与第261批同源，补齐接线后展开态不再双显。
    fun shouldShowSearchSubtitle502(searchExpanded: Boolean, isSearching: Boolean): Boolean = isSearching && !searchExpanded

    // 第502批：去抖改词防旧结果残留纯逻辑——改词为纯空格/空时须 stopSearching 的谓词；
    // 去抖回调见空白直接 return 会留上一个关键词的搜索结果与计数冒充新（空）词结果。
    fun blankQueryShouldStopSearching502(isSearching: Boolean, queryIsBlank: Boolean): Boolean = isSearching && queryIsBlank

    // 第502批：搜索结果行所属目录纯逻辑——结果名行只显文件名、副行前置所属目录帮助分辨同名不同目录。
    // 父路径为空/null/根路径回空串（根目录直属结果不带目录前缀）；非空父路径超 40 字保尾截断（…加尾 39 字）防长路径撑行；短路径原样。
    fun parentPathLine502(parentPath: String?): String {
        val raw = parentPath?.trim().orEmpty()
        if (raw.isEmpty() || raw == "/") return ""
        val cleaned = raw.trimEnd('/')
        if (cleaned.isEmpty()) return ""
        if (cleaned.length <= 40) return cleaned
        return "…" + cleaned.substring(cleaned.length - 39)
    }

    // 第502批：搜索结果副行拼接纯逻辑——目录前缀与既有时间/大小段用分隔符连接，空段过滤（根目录结果只有时间大小、加密目录只有目录与加密标记），不留悬空分隔符。
    // 第542批：搜索结果行读屏纯逻辑——行名单行省略（长名只剩可见尾）、副行含 502 保尾截断的父路径与既有时间/大小段，
    // 行 TextView 无整句读屏时同名不同目录靠副行才可分辨却听不全；此口径拼「完整文件名，完整父路径（非根时），基础副行段」
    // （父路径用完整原值非 502 截断形，各段 trim、空段过滤），视觉省略与 502 行内口径不变（搜索行专属，非搜索行由调用方不走此处）。
    fun searchHitRowContentDescription542(fileName: String?, parentPath: String?, baseDescription: String?): String {
        val name542 = fileName?.trim().orEmpty()
        val parent542 = parentPath?.trim()?.trimEnd('/').orEmpty()
        val base542 = baseDescription?.trim().orEmpty()
        val parts542 = ArrayList<String>()
        if (name542.isNotEmpty()) parts542.add(name542)
        if (parent542.isNotEmpty() && parent542 != "/") parts542.add(parent542)
        if (base542.isNotEmpty()) parts542.add(base542)
        return parts542.joinToString("，")
    }
    // 第542批：搜索计数副标题整句读屏纯逻辑——副标题经 subtitleLine 拼「计数 · 符合数 · 筛选摘要」单行省略，
    // Toolbar subtitle 无整句读屏时筛选段常被截到折外；此口径与 subtitleLine 同源整句（空筛选不拼符合数），
    // 供副标题 contentDescription 承接，视觉行不变（与 525/540 省略行补整句同分工）。
    fun searchSubtitleContentDescription542(base: String?, shown: Int, total: Int, filter: Filter): String = subtitleLine(base ?: "", shown, total, filter)

    // 第586批：搜索框标签读屏纯逻辑——SearchView 展开后输入框无可见标签（AppCompat 默认提示仅英文 Search），
    // 读屏只听 search 不知在本文件夹按文件名或暗码搜索；此口径回中文标签整句供输入框 contentDescription 承载（筛选活跃时同句后加筛选已启用尾缀），视觉提示不变。
    fun searchFieldContentDescription586(hasActiveFilter: Boolean): String =
        if (hasActiveFilter) "搜索文件名，筛选已启用" else "搜索文件名"

    // 第586批：搜索筛选入口显隐纯逻辑——收起态筛选仅藏于溢出菜单（showAsAction never 且收起时显隐未显式开启），
    // 用户只能从排序菜单间接发现如何先筛后看全部；此口径回恒 true 供 updateViewSortMenuItems 改走（展开态由既有排序钮互斥维持，只留搜索框）。
    fun shouldShowSearchFilterItem586(searchExpanded: Boolean): Boolean = true
    fun searchResultDescription502(parentPath: String?, baseDescription: String?, separator: String): String {
        val parent = parentPathLine502(parentPath)
        val base = baseDescription?.trim().orEmpty()
        val parts = ArrayList<String>()
        if (parent.isNotEmpty()) parts.add(parent)
        if (base.isNotEmpty()) parts.add(base)
        return parts.joinToString(separator)
    }

    /** 清空筛选结果：永远回到空筛选。 */
    fun cleared(): Filter = Filter()
    /** 第283批：搜索结果按路径去重纯逻辑——保留首次顺序，路径比较区分大小写（与文件系统路径口径一致），空路径丢弃。供遍历回调多次发出同路径（符号链接别名、进度重发）时去重，避免列表重复行与计数虚高。 */
    fun dedupPaths(paths: List<String>): List<String> {
        val seen = HashSet<String>()
        val out = ArrayList<String>()
        for (path in paths) {
            if (path.isEmpty()) continue
            if (seen.add(path)) out.add(path)
        }
        return out
    }
}
