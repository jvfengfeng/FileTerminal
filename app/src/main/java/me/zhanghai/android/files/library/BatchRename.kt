package me.zhanghai.android.files.library

import me.zhanghai.android.files.util.FileNameRules

/** 本地文件批量重命名的纯逻辑（第 56 批）：三种命名规则生成 + 冲突检测。只处理文件名（不含目录），不触文件系统。
 * 冲突策略：冲突项标红并阻止整批执行（UNCHANGED 不算冲突，只是该项跳过不改名）。 */
object BatchRename {
    enum class Mode { REPLACE, AFFIX, SEQUENCE }

    /** 命名规则。参数全部显式：find/replacement 仅 REPLACE 用；prefix/suffix 仅 AFFIX 用；baseName/startIndex/digits 仅 SEQUENCE 用。 */
    data class Rule(
        val mode: Mode,
        val findText: String = "",
        val replacementText: String = "",
        val includeExtension: Boolean = true,
        val prefix: String = "",
        val suffix: String = "",
        val baseName: String = "",
        val startIndex: Int = 1,
        val digits: Int = 2
    )

    enum class Issue { EMPTY_NAME, INVALID_CHARS, TOO_LONG, DUPLICATE_IN_BATCH, EXISTS_IN_DIRECTORY, UNCHANGED }

    /** 计划中的一项：旧名、新名、冲突（null=可执行；UNCHANGED=跳过）。 */
    data class PlanEntry(val oldName: String, val newName: String, val issue: Issue? = null) {
        val isConflict: Boolean get() = issue != null && issue != Issue.UNCHANGED
        val willRename: Boolean get() = issue == null
    }

    // ---- 第140批：序号起始/位数边界（与保险箱 VaultBatchRename.normalizeRule 同口径）----
    const val MAX_SEQ_START: Int = 999999
    const val MAX_SEQ_WIDTH: Int = 6

    /** SEQUENCE 序号规范化：起始钳到 [0, 999999]、补零位数钳到 [1, 6]。
     *  钳制前负数/超大值经 padStart 会产出畸形长名（含负号）或溢出静默回绕，此处先钳后算。 */
    fun normalizeSeq(startIndex: Int, digits: Int): Pair<Int, Int> =
        Pair(startIndex.coerceIn(0, MAX_SEQ_START), digits.coerceIn(1, MAX_SEQ_WIDTH))

    /** 序号值：钳制后的起始 + 批次下标，下标负值按 0；溢出由钳制上限保证不回绕。 */
    fun seqValue(startIndex: Int, index: Int): Int =
        normalizeSeq(startIndex, 1).first + index.coerceAtLeast(0)

    /** 扩展名（含点，如 ".txt"；无扩展名、点在开头或点在末尾时为 ""）。
     *  第293批：末尾点号（如 a.）不再把单点当扩展名，与 FileExtensionRules（末尾点扩展为空）
     *  及保险箱 VaultBatchRename.splitName（末尾点整名作基名）同口径，避免后缀模式把 a. 拆出空基名再拼点产出游离尾点名。 */
    fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0 && dot < name.length - 1) name.substring(dot) else ""
    }

    fun baseOf(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0 && dot < name.length - 1) name.substring(0, dot) else name
    }

    /** 按规则生成单个新名；[index] 为该项在批次中的序号（SEQUENCE 模式用）。 */
    fun generate(oldName: String, rule: Rule, index: Int): String = when (rule.mode) {
        Mode.REPLACE -> {
            if (rule.findText.isEmpty()) oldName
            else if (rule.includeExtension) oldName.replace(rule.findText, rule.replacementText)
            else baseOf(oldName).replace(rule.findText, rule.replacementText) + extensionOf(oldName)
        }
        Mode.AFFIX -> rule.prefix + baseOf(oldName) + rule.suffix + extensionOf(oldName)
        Mode.SEQUENCE -> {
            // 第140批：序号先经 normalizeSeq 钳制（负起始/超大位数不产畸形长名），位数 0 亦钳到 1
            val (start, width) = normalizeSeq(rule.startIndex, rule.digits)
            val padded = seqValue(start, index).toString().padStart(width, '0')
            rule.baseName + padded + extensionOf(oldName)
        }
    }

    /** 文件名合法性：非空、不是保留名、不含路径分隔符与控制字符。
     *  第314批：尾随点号拒绝与本地单名校验同口径（委托 FileNameRules.isReservedName）。 */
    fun isValidName(name: String): Boolean =
        name.isNotEmpty() && !FileNameRules.isReservedName(name) && name.none { it == '/' || it == '\\' || it.code < 0x20 }

    // 第293批：批量新名合法性补 255 UTF-8 字节上限（纯逻辑，与 FileNameRules 及保险箱 VaultBatchRename 同口径）。
    // 原仅判字符合法，序号加长或前缀后缀叠加可产出超长新名直达执行才抛 ENAMETOOLONG 且无明细。
    fun isWithinMaxBytes(name: String): Boolean = name.toByteArray(Charsets.UTF_8).size <= 255

    /** 冲突原因的界面文案（与单测逐字对齐）。 */
    fun issueText(issue: Issue): String = when (issue) {
        Issue.EMPTY_NAME -> "新名为空"
        Issue.INVALID_CHARS -> "新名含非法字符"
        Issue.TOO_LONG -> "新名过长"
        Issue.DUPLICATE_IN_BATCH -> "批内新名重复"
        Issue.EXISTS_IN_DIRECTORY -> "同目录已有同名文件"
        Issue.UNCHANGED -> "名称未变，将跳过"
    }

    // 第253批：本地批量重命名弹窗底部冲突脚注去重纯逻辑。弹窗顶行已说明冲突标红并阻止整批执行，
    // 每行预览又逐项标出具体冲突原因，按钮上方再显「存在冲突项请先修正」为第三份同义提示；
    // 此口径底部不再另显冲突脚注（恒空串），冲突拦截仍由执行按钮禁用与逐行原因承载。
    fun conflictFooterText(hasConflict: Boolean): String = ""

    // 第406批：本地批量预览新名侧纯逻辑——未改名项此前预览仍拼旧名箭头同名与旧名列逐字重复，
    // 且冲突原因另起一小段与新名同行挤压；此处未改且无冲突时只显不变标记，已改时显截断新名，
    // 冲突项保留新名与原因（完整新名与原因由执行计划承载，展示走既有 previewNameText 同口径截断保扩展名）。
    fun previewNewText406(oldName: String, newName: String, issue: Issue?): String = when {
        issue != null && issue != Issue.UNCHANGED -> newName
        newName == oldName -> "（不变）"
        else -> newName
    }

    /** 是否存在阻止执行的冲突（UNCHANGED 不阻止）。 */
    fun hasBlockingConflict(plan: List<PlanEntry>): Boolean = plan.any { it.isConflict }

    /** 执行结果汇总文案。 */
    fun resultText(succeeded: Int, failed: List<String>): String =
        if (failed.isEmpty()) "批量重命名完成：成功 $succeeded 项"
        else "批量重命名完成：成功 $succeeded 项，失败 ${failed.size} 项（${failed.joinToString("；") }）"

    /**
     * 生成整批计划并逐项检测冲突。
     * @param oldNames 原文件名（顺序即预览顺序）
     * @param dirKeys 每项所属目录的键（多个目录批量时分别判重；同目录才互查）
     * @param existingByDir 每目录现有文件名集合（含被改名项自身的旧名）
     * 优先级：EMPTY_NAME > TOO_LONG > INVALID_CHARS > UNCHANGED > DUPLICATE_IN_BATCH > EXISTS_IN_DIRECTORY。
     * UNCHANGED（新名与旧名相同）不算冲突，执行时跳过。
     * 第140批 CI #249：批内重复计数只统计会改名项（新名 != 旧名），未改名项不入批内统计——
     * 否则「a→b」与未动的 b 本身同名会被误标 DUPLICATE_IN_BATCH，遮蔽更准确的 EXISTS_IN_DIRECTORY
     * （与保险箱 VaultBatchRename.preview 同口径）。
     * 第314批：批内与目录已存冲突一律忽略大小写判定（与保险箱 VaultBatchRename.preview 及本地已存口径一致），
     * 原精确相等在不敏感卷上可把 A.txt 与 a.txt 放进同一批执行才撞名；名称未变项仍精确相等判 UNCHANGED，
     * 仅大小写变化在敏感卷上是合法改名、在不敏感卷上仅平台层noop，两端皆不误杀、不再按冲突处理前置。
     * 计数改以小写名分组，若同批两名仅大小写不同与改名项撞小写仍判批内重复，正由既有优先级次序在精确相等时给出。
     * 第140批口径“未改名项不入统计”逐字保留：计数仍只计会改名项，新增仅大小写变化项算会改名项并照常入统计，
     * 与未改名项的同名占用仍由 EXISTS_IN_DIRECTORY（忽略大小写且排除自身）覆盖。
     */
    fun buildPlan(
        oldNames: List<String>,
        dirKeys: List<String>,
        existingByDir: Map<String, Set<String>>,
        rule: Rule
    ): List<PlanEntry> {
        require(oldNames.size == dirKeys.size) { "oldNames 与 dirKeys 数量不一致" }
        val newNames = oldNames.mapIndexed { i, old -> generate(old, rule, i) }
        // 第140批 CI #249：只计会改名项（新名 != 旧名）的批内同名数，未改名项不参与互撞统计
        // 第314批：分组键改小写名（Locale.ROOT）做忽略大小写批内判重，与保险箱 VaultBatchRename.preview 同口径
        val counts = newNames.mapIndexed { i, n -> dirKeys[i] to n.lowercase(java.util.Locale.ROOT) }
            .filterIndexed { i, _ -> newNames[i] != oldNames[i] }
            .groupingBy { it }.eachCount()
        return oldNames.mapIndexed { i, old ->
            val dir = dirKeys[i]
            val newName = newNames[i]
            val issue = when {
                newName.isEmpty() -> Issue.EMPTY_NAME
                !isWithinMaxBytes(newName) -> Issue.TOO_LONG
                !isValidName(newName) -> Issue.INVALID_CHARS
                newName == old -> Issue.UNCHANGED
                (counts[dir to newName.lowercase(java.util.Locale.ROOT)] ?: 0) > 1 -> Issue.DUPLICATE_IN_BATCH
                // 第314批：目录已存冲突忽略大小写且排除自身旧名（与保险箱 preview 同口径），仅大小写变化不自撞
                existingByDir[dir].orEmpty().any { it.lowercase(java.util.Locale.ROOT) == newName.lowercase(java.util.Locale.ROOT) && it != old } -> Issue.EXISTS_IN_DIRECTORY
                else -> null
            }
            PlanEntry(oldName = old, newName = newName, issue = issue)
        }
    }
}
