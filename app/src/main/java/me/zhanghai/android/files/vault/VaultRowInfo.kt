package me.zhanghai.android.files.vault


import java.util.Locale

/** 保险箱条目行信息合并纯逻辑（第 81 批 UI 修复）：决定 VaultNodeRow 副行的合并文案与显隐，避免名称/大小/标签/备注四行堆叠重复挤压。
 *  副行口径（单行，省略号截断不挤右侧菜单/复选框）：
 *    文件：大小 + 时间（格式由调用方传入，已是既有 formatSize/formatTime 口径）；
 *    文件夹：文件夹 + 子项数；
 *    标签（#a #b）与备注同优先级时只显示标签，备注进详情/菜单查看（tags 已在主行视觉区时不再重复备注行）；
 *    无标签有备注：显示备注片段（调用方已 normalize，此处只拼不截字符数，截断交给 Compose maxLines/Ellipsis）。 */
object VaultRowInfo {

    /** Batch113: child counts for directory rows computed once per list version (map id->count); non-dirs absent. Pure. */
    fun childCountsOf(directories: List<Pair<String, Int>>): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for ((id, count) in directories) {
            if (id.isNotBlank()) out[id] = count.coerceAtLeast(0)
        }
        return out
    }

    fun needsChildCount(isDirectory: Boolean): Boolean = isDirectory

    /** 第197批：行时间文本门控：已知时间才交调用方格式化，未知由 baseLine 省略该段（不再显示 1970-01-01）。
     *  上限与 library.DateBoundRules 同值 253402300799999（9999 年末毫秒），vault 包禁反向依赖 library 故此处本地同口径判定。 */
    fun isKnownRowTime(epochMs: Long): Boolean = epochMs > 0L && epochMs <= 253402300799999L

    /** 副行基础文案：文件夹用子项数，文件用大小与时间（时间为空只显示大小）。 */
    fun baseLine(isDirectory: Boolean, childCount: Int, sizeText: String, timeText: String): String {
        val count = childCount.coerceAtLeast(0)
        if (isDirectory) {
            return "文件夹 · " + count + " 项"
        }
        val size = sizeText.trim()
        val time = timeText.trim()
        return when {
            size.isNotEmpty() && time.isNotEmpty() -> size + " · " + time
            size.isNotEmpty() -> size
            time.isNotEmpty() -> time
            else -> ""
        }
    }

    /** 标签文本：规范化后以空格拼接 #标签，空列表空串（调用方决定是否占一行）。 */
    fun tagsText(tags: List<String>): String {
        if (tags.isEmpty()) return ""
        return tags.joinToString(" ") { "#" + it }
    }

    /** 副行第二段：有标签显示标签（无备注），无标签有备注显示备注片段，皆无空串。
     *  这样标签与备注不再各占一行堆叠，行信息只保留最高优先级一段。 */
    fun secondaryLine(tags: List<String>, note: String): String {
        val tagText = tagsText(tags)
        if (tagText.isNotEmpty()) return tagText
        return note.trim()
    }

    /** 是否需要显示第二段行：标签或备注任一非空才占行，避免空白占位行挤压右侧控件。 */
    fun hasSecondaryLine(tags: List<String>, note: String): Boolean {
        return tagsText(tags).isNotEmpty() || note.trim().isNotEmpty()
    }

    /** 第234批：顶栏常驻按钮分组（多选时）：文字按钮易挤压，只留「移动到…」常驻（最常用），
     *  其余文字操作（批量重命名/标签备注）收进溢出菜单；图标按钮（加入媒体库/导出/删除）常驻不变。 */
    fun selectionResidentLabels(): List<String> = listOf("移动到…")

    // 第368批：多选批量动作危险等级纯逻辑——批量导出与批量删除只在已选非空时同排常驻，删除为危险动作，
    // 界面据此把删除钮走错误色并在两钮之间加竖分隔，使危险与普通导出不在同一视觉簇里混排；未选或无待选时无危险动作可达。
    fun hasDangerousSelectionAction368(selectedCount: Int): Boolean = selectedCount > 0

    // 第368批：多选计数行文案纯逻辑——选零项时计数只显已选零项（与全选入口同屏可辨空选），非空与既有格式逐字一致；
    // 恒定格式确保顶栏主行与批量对话框标题同数来源，只出一处计数避免同义双显。
    fun selectionCountLine368(selectedCount: Int): String = "已选择 " + selectedCount.coerceAtLeast(0) + " 项"

    // 第234批：行副行基础文案截断门控——单行省略由界面截断交给 Compose，此处仅决定是否占行：大小与时间皆空才不占行，避免空副行与标签副行叠加挤压右侧菜单
    fun hasBaseLine(isDirectory: Boolean, sizeText: String, timeText: String): Boolean {
        if (isDirectory) return true
        return sizeText.trim().isNotEmpty() || timeText.trim().isNotEmpty()
    }

    // 第246批：顶栏统计行与搜索命中行同数双显问题——搜索态顶栏已显当前目录标题，统计行全局计数与
    // 命中数行语义不同但同屏叠床（文件夹数/文件数与找到 N 项读为同一计数），此口径统计行只报占用量
    // （明文/密文已由调用方格式化传入），计数段交命中行/标题各司其职；非搜索态全量行保留既有口径另函数。
    fun statsLineWithoutCounts(plaintextText: String?, ciphertextText: String?): String {
        val plain = plaintextText?.trim().orEmpty()
        val cipher = ciphertextText?.trim().orEmpty()
        val parts = ArrayList<String>()
        if (plain.isNotEmpty()) parts.add("明文 " + plain)
        if (cipher.isNotEmpty()) parts.add("密文 " + cipher)
        return parts.joinToString(" · ")
    }

    /** 置顶文字标记纯逻辑：置顶条目行内仅以小图钉图标单点位区分（文件夹图标与置顶图标同色系易混），
     *  此口径副行尾追加置顶字与图标并行可分；未置顶空串，非置顶行逐字不变。 */
    fun pinnedSuffix(isPinned: Boolean): String = if (isPinned) " · 已置顶" else ""

    // 第333批：多选顶栏窄屏横滑门控纯逻辑——顶栏动作总宽超可用宽时整行横滑触达远端按钮；本函数只判是否需要横滑。
    fun shouldScrollSelectionBar333(contentWidthDp: Int, barWidthDp: Int): Boolean =
        contentWidthDp.coerceAtLeast(0) > barWidthDp.coerceAtLeast(0) && barWidthDp > 0

    // 第333批：解锁与创建长错误提示收口纯逻辑——只去首尾空白判空转发，不截断权威错误文案（截断交给调用方省略渲染）。
    fun unlockErrorText333(error: String?): String = error?.trim().orEmpty()

    // 第333批：导入进度当前文件名行文案纯逻辑——文件名与项序同源拼接，名缺失时只显项序；调用方对结果加省略渲染不撑框。
    fun ingestCurrentLine333(currentName: String, index: Int, total: Int): String {
        val safeIndex = index.coerceAtLeast(0) + 1
        val name = currentName.trim()
        val order = safeIndex.toString() + "/" + total.coerceAtLeast(0)
        return if (name.isEmpty()) order else name + "（" + order + "）"
    }


    // 第506批：导入进度百分比纯逻辑——旧界面只显 LinearProgressIndicator 比例条无百分比文字，
    // 且 fraction 用 toFloat 比除（processed/total）在超大字节数下精度丢失与下方已处理/总字节文字不一致；
    // 此口径用 Long 整数除法算百分比（钳 0..100），进度条与文字同源，总字节为 0/负时回 null 走不确定型，处理量超总钳 100。
    fun ingestPercent506(processedBytes: Long, totalBytes: Long): Int? {
        if (totalBytes <= 0L) return null
        val p506 = processedBytes.coerceIn(0L, totalBytes)
        return ((p506 * 100L) / totalBytes).toInt().coerceIn(0, 100)
    }

    // 第506批：完成 Snackbar 失败名列示纯逻辑——旧界面结果文案用 take(3) 原名直拼（长名撑爆通知区）且无截尾标记语义自洽，
    // 此口径复用 341 失败钳制（120 字首尾省略经 VaultBackupRules 同源不可达时回退名截断 28 字），只列前 3 项余项报另有 N 项未列出；
    // 全成功与空失败回空串（界面只显汇总行不拼冒号明细）。纯逻辑供单测手工核算。
    fun ingestFailedNamesText506(failedNames: List<String>): String {
        if (failedNames.isEmpty()) return ""
        val shown506 = failedNames.take(3).map { it.trim() }.filter { it.isNotEmpty() }
        if (shown506.isEmpty()) return ""
        val rest506 = failedNames.size - shown506.size
        val base506 = shown506.joinToString("、")
        return if (rest506 > 0) base506 + "…另有 " + rest506 + " 项未列出" else base506
    }

    // 第506批：进口文件名长截断纯逻辑——进度行当前名此前原串拼入 ingestCurrentLine333，60+ 字长名依赖 Compose 两行 Ellipsis 硬裁且与项序同行时挤掉项序；
    // 此口径拼装前把名截至 28 字尾截（与 DialogText/BackupProgressName 同值），项序「（i/total）」始终后缀完整，短名与空名口径不变。
    fun ingestCurrentName506(currentName: String?): String {
        val raw506 = currentName?.trim().orEmpty()
        val limit506 = 28
        if (raw506.length <= limit506) return raw506
        return raw506.take(limit506 - 1) + "…"
    }
    /** Locale.ROOT 固定行数提示（与 VaultTrashReminder.formatBytes 同口径的入口，供锁定时提示复用）。 */
    fun formatCount(count: Int): String = String.format(Locale.ROOT, "%d", count.coerceAtLeast(0))


    // 第513批：行副行三色分档纯逻辑——基础行（时间/大小）此前用 onSurface 全强度主文色，
    // 与主行名称同级抢眼，标签行又用 primary 与置顶图钉同色，整行三段同抢一层分辨不清。
    // 此口径基础行回次要文色（onSurfaceVariant）、标签行回主文色强调、备注行回次要文色，
    // 置顶后缀并入基础行同色不另起一档；仅定档位键供界面映射 Material 色，不改文案口径。
    fun rowLineColorRole513(isTagsLine: Boolean): String = if (isTagsLine) "primary" else "onSurfaceVariant"

    // 第513批：行主行长名尾截纯逻辑——主行文件名此前直显 node.name 仅靠 Compose 单行 Ellipsis
    // 尾截，长名截去扩展名与同前缀异扩展名不可分（搜索命中行已有 246 保扩展名截断口径）。
    // 此口径主行先经本函数保尾截断（复用搜索命中行同源 VaultSearch.displayHitName 二十八字），
    // 短名与恰界原样、空回空串；完整名在预览标题与详情可查，a11y 标签仍用完整名不变。
    fun rowDisplayName513(name: String?): String = VaultSearch.displayHitName(name)
    // B425_SECONDARY_LINE
    fun secondaryLine425(tags: List<String>, note: String): String {
        val tagText425 = VaultTags.tagOverflowSummary425(tags)
        if (tagText425.isNotEmpty()) return tagText425
        return note.trim()
    }
}