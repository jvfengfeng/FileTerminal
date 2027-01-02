package me.zhanghai.android.files.fileproperties

import java.util.Locale

/** 第145批：文件属性页文本口径纯逻辑（文件大小/文件夹内容/修改时间三处与列表页、占用分析同源判定）。
 *  列表页大小走 Formatter.formatFileSize(context,value)（文件 FileSize.formatHumanReadable），
 *  占用分析走 CacheUsage.format（1024 进位、一位小数、<=0 显示 0 B）；属性页文件分支沿用 FileSize 口径不变，
 *  文件夹内容分支原先以「0 项」冒充空夹且大小格式化与占用分析不同源——此处统一纯判定，不触 Context/资源。 */
object FilePropertiesText {

    /** 文件夹内容行是否为空：计数为 0 才判空（与占用分析 fileCount/dirCount 口径同源：文件夹本身不计入内容）。
     *  修复前属性页以 count==0 显示空夹文案，但 count 由 walkFileTree 含子目录与文件——空夹与仅含空子目录夹子的
     *  显示需区分（后者 count>0 但大小 0）。本判定只收紧空夹文案范围，计数/大小本体不变。 */
    fun isEmptyContents(count: Int): Boolean = count <= 0

    /** 文件夹内容大小文本档位：与占用分析 CacheUsage.format 同口径（1024 进位、恰 1KB 显示 1.0 KB、<=0 显示 0 B）。
     *  属性页原走 FileSize.formatHumanReadable(Formatter) 与列表页同口径——列表页大小确与占用分析长期存在
     *  小数位/单位阈差异（Formatter 二进制/十进制混排），本批不改全局格式化器，仅让属性页文件夹分支与
     *  占用分析同源（两者同为「总量」语义），文件分支保持 FileSize.formatHumanReadable 不变。 */
    fun folderSizeText(bytes: Long): String {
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

    /** 媒体元数据零值是否为已知缺失：时长 0ms / 分辨率任一维 0 均视为未知（MediaMetadataRetriever 对缺失键
     *  常返回 "0"，属性页原以非空字符串直显「0:00」「0 × 1080」为已知值，与音频页同字段空值整行省略口径不一致）。 */
    fun isZeroDurationMillis(durationMs: Long): Boolean = durationMs <= 0L

    fun isZeroDimension(width: Int, height: Int): Boolean = width <= 0 || height <= 0

    // 第219批：文件夹遍历大小饱和累加（纯逻辑）。原基本页无界累加异常属性值时回绕为负被误显零，负大小按零求和钳上限。
    fun saturatingAdd(acc: Long, size: Long): Long {
        val cur = acc.coerceAtLeast(0L)
        val addv = size.coerceAtLeast(0L)
        return if (cur > Long.MAX_VALUE - addv) Long.MAX_VALUE else cur + addv
    }

    // 第245批：详情弹窗标题与名称行同名重复——标题已用 file_properties_title_format 显文件名，
    // 基本页首行名称行又整显同一文件名纯复制。标题截断安全：超长名在标题单行截尾不可读，
    // 此口径仅标题与名称行严格相等时判定可省名称行（标题截断后两者不等保留名称行全名），纯逻辑不触资源。
    fun shouldOmitNameRow(titleText: String?, nameText: String?): Boolean {
        val title = titleText?.trim().orEmpty()
        val name = nameText?.trim().orEmpty()
        // 长名截断安全门：名称超 28 字时标题单行截尾会丢字符，此时保留名称行全名（与 DialogText 长名阈同口径）
        return title.isNotEmpty() && title == name && name.length <= 28
    }

    /** 类型行去重纯逻辑：MimeType.getName 对未知类型常返回扩展名大写形（如 JPG 文件）与括注 MIME 重叠，
     *  当类型名等于扩展名（不区分大小写）或等于 MIME 本身时只显 MIME 一份；其余原类型名加括注 MIME 口径不变；
     *  两者皆空回退空串。链接行走既有符号链接格式资源由调用方拼，本函数只服务普通类型行。 */
    fun typeLine(typeName: String?, mime: String?, extension: String?): String {
        val name = typeName?.trim().orEmpty()
        val mimeText = mime?.trim().orEmpty()
        val ext = extension?.trim()?.trimStart('.').orEmpty()
        val lastExt = ext.substringAfterLast('.')
        if (mimeText.isEmpty()) return name
        val nameClashesExt = name.isNotEmpty() && lastExt.isNotEmpty() && name.equals(lastExt, ignoreCase = true)
        val nameClashesMime = name.equals(mimeText, ignoreCase = true)
        if (nameClashesExt || nameClashesMime) return mimeText
        if (name.isEmpty()) return mimeText
        return name + " (" + mimeText + ")"
    }

    /** 签名摘要展示纯逻辑：APK 页原以换行拼接多条完整摘要直显单行文本框，长摘要溢出遮挡后续行且不可横滚；
     *  此口径多条时只显第一条并附其余条数后缀（摘要本身单条已长，完整值仍走既有对话框逐条查看），
     *  单条原样、空回空串（空态文案由调用方走既有空串资源）。 */
    fun digestLine(digests: List<String>?): String {
        val first = digests?.firstOrNull()?.trim().orEmpty()
        if (first.isEmpty()) return ""
        val rest = (digests!!.size - 1).coerceAtLeast(0)
        return if (rest <= 0) first else first + " × " + (rest + 1) + " · 其余 " + rest
    }

    // 第338批：详情行长值展示行数纯逻辑。长路径与长条目名与长签名摘要原以整值流入无行数上限的只读输入框多行撑高详情框并遮挡后续行；
    // 此口径按字符数分档一行至三行，超出三行由绑定层椭圆化收口（可选中复制原值语义不变，只限展示行数）。
    fun displayLineCount338(text: String?): Int {
        val len = text?.length ?: 0
        return when {
            len <= DETAIL_LINE_ONE_MAX_CHARS -> 1
            len <= DETAIL_LINE_TWO_MAX_CHARS -> 2
            else -> DETAIL_LINE_MAX_LINES
        }
    }

    const val DETAIL_LINE_ONE_MAX_CHARS: Int = 56
    const val DETAIL_LINE_TWO_MAX_CHARS: Int = 120
    const val DETAIL_LINE_MAX_LINES: Int = 3

    fun sumFolderSizes(sizes: Collection<Long>): Long = sizes.fold(0L) { acc, s -> saturatingAdd(acc, s) }

    // Folder contents size contribution (batch 316): directories contribute 0 (platform dependent),
    // files contribute their own size, failed or negative sizes contribute 0.
    fun folderFileSizeContribution(isDirectory: Boolean, size: Long): Long =
        if (isDirectory || size <= 0L) 0L else size

    // Whether a traversal entry should be counted as contents: failed entries are excluded.
    fun countsAsContents(hasFailure: Boolean): Boolean = !hasFailure

    // Trailing note for partial folder traversal; empty when nothing failed.
    fun failedNote(failedCount: Int): String =
        if (failedCount <= 0) "" else "（" + failedCount + " 项无法访问，未计入）"

    // B427_PARENT_DISPLAY
    fun parentDisplay427(parentPath: String?): String {
        val raw427 = parentPath?.trim().orEmpty()
        if (raw427.isEmpty()) return ""
        if (raw427.length <= DETAIL_LINE_ONE_MAX_CHARS) return raw427
        val head427 = (DETAIL_LINE_ONE_MAX_CHARS - 1) / 2
        val tail427 = DETAIL_LINE_ONE_MAX_CHARS - 1 - head427
        return raw427.substring(0, head427) + "…" + raw427.substring(raw427.length - tail427)
    }

    // B427_SIZE_LINE
    fun sizeLine427(isDirectory: Boolean, fileSizeText: String?, folderContentsText: String?): String {
        if (isDirectory) {
            val folder427 = folderContentsText?.trim().orEmpty()
            return folder427
        }
        return fileSizeText?.trim().orEmpty()
    }

    // B427_LABEL_VALUE_DISTINCT
    // Batch449 long path-like value display pure logic; middle truncation keeps head and tail visible.
    fun middleTruncate449(value: String?, maxChars: Int): String {
        val raw449 = value?.trim().orEmpty()
        if (raw449.isEmpty()) return ""
        val limit449 = maxChars.coerceAtLeast(8)
        if (raw449.length <= limit449) return raw449
        val head449 = (limit449 - 1) / 2
        val tail449 = limit449 - 1 - head449
        return raw449.substring(0, head449) + "…" + raw449.substring(raw449.length - tail449)
    }
    // Batch449 clickable property row a11y description pure logic; non-clickable rows return empty.
    fun clickableRowDesc449(hint: String?, clickable: Boolean): String {
        val label449 = hint?.trim().orEmpty()
        if (!clickable || label449.isEmpty()) return ""
        return label449 + "，可点击修改"
    }

    // 第507批：文件夹内容统计态纯逻辑——基本页初值此前以 getDirectoryContentsText(0,0,0)
    // 在遍历开始前就显「空」，与真正空夹不可区分（统计中/已完成态混淆，用户会以为夹子空）。
    // 此口径：未完成且尚无计数样本 -> COUNTING_EMPTY（界面显加载文案）；已完成且计数为 0
    // 且无失败 -> EMPTY；其余（有计数/有失败/统计中已有样本）-> RESULT 显计数文本。
    // 失败条目不计入内容但使结果非空（既有口径不变）。
    enum class ContentsKind507 { COUNTING_EMPTY, EMPTY, RESULT }

    fun contentsKind507(count: Int, size: Long, failedCount: Int, completed: Boolean): ContentsKind507 {
        val hasSample507 = count > 0 || failedCount > 0
        if (!completed && !hasSample507) return ContentsKind507.COUNTING_EMPTY
        if (completed && isEmptyContents(count) && failedCount <= 0) return ContentsKind507.EMPTY
        return ContentsKind507.RESULT
    }

    // 第507批：媒体标题行去重纯逻辑——音频/视频页的元数据标题常与文件名相同（含不带扩展名形，
    // 播放器软件通常把标题回填为文件名），此时标题行与弹窗标题及基本页名称行三处同名重复。
    // 此口径：媒体标题为空、等于文件名或等于文件名去扩展名（不区分大小写、容忍首尾空白）时
    // 整行省略；真标题（与文件名不同）保留。点开文件、隐藏文件（首字符为点）不误剥扩展名。
    fun shouldShowMediaTitle507(mediaTitle: String?, fileName: String?): Boolean {
        val title507 = mediaTitle?.trim().orEmpty()
        if (title507.isEmpty()) return false
        val name507 = fileName?.trim().orEmpty()
        if (name507.isEmpty()) return true
        if (title507.equals(name507, ignoreCase = true)) return false
        val dot507 = name507.lastIndexOf('.')
        val base507 = if (dot507 > 0) name507.substring(0, dot507) else name507
        return !title507.equals(base507, ignoreCase = true)
    }
    // 第535批：属性详情行读屏纯逻辑——值行经 parentDisplay427/middleTruncate449 中段截断（56字）后又经 338 行数椭圆，
    // 读屏只剩截断值；此口径读屏回「标签：完整原值」（trim 后整值），视觉截断与可选中复制不变（与标签行同源）。
    fun valueRowContentDescription535(hint: String?, fullValue: String?): String {
        val label535 = hint?.trim().orEmpty()
        val value535 = fullValue?.trim().orEmpty()
        return when {
            label535.isEmpty() && value535.isEmpty() -> ""
            label535.isEmpty() -> value535
            value535.isEmpty() -> label535
            else -> label535 + "：" + value535
        }
    }
    // 第535批：全选复制口径纯逻辑（供长按/菜单全选复制时把截断值换回整值）——短值（≤56）与 427/449 同界原样，
    // 超界回完整原值；空回空串。界面层若调用须以整值替换编辑框文本后全选，视觉行值不变。
    fun fullValueForCopy535(fullValue: String?): String = fullValue?.trim().orEmpty()

    // 第582批：普通长行读屏纯逻辑——535 只给四个中截行回了完整值；图片/媒体/权限只读长行仍走
    // 基架现行的无描述口径，读屏只剩框内椭圆尾（338 至 3 行封顶后截尾处不可达），与 449 可点击行
    // 分叉。此口径视长分档：短值（56 字内一档）回空串保持现行由编辑框文本朗读，长值回「标签：完整值」
    // （与 535 同句式同 trim）；仅普通行（无点击语义）调用，点击与普通共存时点击文案优先见基架判定。
    fun longValueRowContentDescription582(hint: String?, fullValue: String?): String {
        val raw582 = fullValue?.trim().orEmpty()
        if (raw582.length <= DETAIL_LINE_ONE_MAX_CHARS) return ""
        return valueRowContentDescription535(hint, raw582)
    }

    // 第582批：地址异步回填读屏纯逻辑——图/视频页地址行先以 loading 入框，异步结果只设 text；
    // 此口径回「地址：真实地址或未知」（与值行 535 同句式、空回未知串由调用方既有未知资源传入）；
    // 地址字段为空或全空白时回未知串，不冒充空行。
    fun addressRowContentDescription582(hint: String?, address: String?, unknownText: String?): String {
        val raw582 = address?.trim().orEmpty()
        val unknown582 = unknownText?.trim().orEmpty()
        return if (raw582.isEmpty()) valueRowContentDescription535(hint, unknown582)
            else valueRowContentDescription535(hint, raw582)
    }

    // 第582批：媒体标题长行回退纯逻辑——507 去重只在与文件名同名时省略整行；真标题超长时整值入框
    // 经 338 三行椭圆封顶丢尾且无读屏完整值。此口径：标题trim后超 56 字回中截保头尾（与 449 同算法
    // 同上限），短标题原样、空回空串；是否显行仍由 507 闸判定、本函数只收显示值。
    fun mediaTitleDisplay582(title: String?): String = middleTruncate449(title, DETAIL_LINE_ONE_MAX_CHARS)
    fun labelDistinct427(label: String?, value: String?): Boolean {
        val labelText427 = label?.trim().orEmpty()
        val valueText427 = value?.trim().orEmpty()
        if (labelText427.isEmpty() || valueText427.isEmpty()) return false
        return labelText427 != valueText427 && !valueText427.contains(labelText427)
    }
}
