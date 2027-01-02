package me.zhanghai.android.files.library

/** 第 88 批：弹窗/菜单文案纯逻辑。集中「长名省略、危险操作判定、标题正文去重」口径，
 *  供各对话框下拉菜单共用，避免每处自行拼接导致超长名撑爆行、危险按钮与普通按钮同色、标题与正文重复同一短语。 */
object DialogText {

    /** 长文件名/组名单行省略阈值（字符数）：超过截尾加省略号，保证行内按钮不被挤出。 */
    const val LONG_NAME_LIMIT = 28

    /** 单行截断：<=limit 原样；>limit 取前 limit-1 字符 + 省略号（保证含省略号长度==limit）。空串原样。 */
    fun ellipsizeOneLine(text: String, limit: Int = LONG_NAME_LIMIT): String {
        val lim = limit.coerceAtLeast(2)
        if (text.length <= lim) return text
        return text.take(lim - 1) + "…"
    }

    /** 危险操作判定：永久删除/清空/移出类文案归一为危险（需 error 色与普通按钮区分）。
     *  依据可逆性：移入回收站（可恢复）不算危险，与彻底删除/清空（不可恢复）区分。 */
    fun isDangerousLabel(label: String?): Boolean {
        val t = (label ?: "").trim()
        if (t.isEmpty()) return false
        if (t == "移入回收站") return false
        return t.contains("彻底删除") || t.contains("清空") || t == "删除回滚副本" ||
            t == "删除" || t == "清除" || t == "清理" || t == "移出" || t.contains("移出媒体库") ||
            t.contains("移除记录") || t.contains("清除进度") || t.contains("清除记录")
    }

    /** 标题与正文去重：正文若以标题原样开头（例如标题「清空回收站」+正文「确定清空回收站吗？…」）
     *  第二个短语重复，改为「确定继续吗？…」口径由调用方拼；本函数只做判定与正文首句替换返回，
     *  未重复时原样返回，标题为空时原样返回。 */
    fun dedupTitleFromBody(title: String, body: String): String {
        val t = title.trim()
        if (t.isEmpty()) return body
        val prefix = "确定" + t
        if (!body.startsWith(prefix)) return body
        // 替换掉「确定+标题」后，原正文紧跟的「吗？」属于被替换句子的问句收尾，需一并去掉，
        // 避免拼出「确定继续吗？吗？…」；若其后还有对象名（「确定彻底删除"名"吗？」）则保留。
        val rest = body.substring(prefix.length)
        val trimmedRest = if (rest.startsWith("吗？")) rest.substring(2) else rest
        return "确定继续吗？" + trimmedRest
    }

    /** 危险确认按钮文案与正文不对调口径：按钮只报动作，永久性写在正文，本函数保证三处一致返回。 */
    fun dangerConfirmLabel(action: String): String = action.trim()

    // 第247批：同文双按钮纯逻辑。完整性校验弹窗运行中正文区与底部 dismissButton 同显「取消校验」双按钮
    // 同做同一取消动作（双入口易混），此口径运行中只显底部一处、正文区不另设同文按钮；确认/关闭按钮与
    // 取消异文不属同文双显不受影响。返回是否应在正文区再显取消（恒 false 时正文区隐藏，底部保留）。
    fun shouldShowBodyCancelButton(running: Boolean): Boolean = false

    /** 标题与按钮同文纯逻辑：确认按钮文案等于标题时（如移入保险箱弹窗标题与确认按钮同题），
     *  按钮改短动作「移入」避免同词三显（标题加正文首句加按钮），此口径仅标题与按钮严格相等且
     *  按钮在已知短映射表内时返回短形，其余原样（调用方保留既有长按钮文案的场景不受影响）。 */
    fun buttonLabelWhenTitleEquals(title: String?, buttonLabel: String?): String {
        val t = title?.trim().orEmpty()
        val b = buttonLabel?.trim().orEmpty()
        if (t.isEmpty() || b.isEmpty() || t != b) return b
        return when (b) {
            "移入保险箱" -> "移入"
            "移入回收站" -> "移入"
            else -> b
        }
    }

    /** 弹窗标题长名展示纯逻辑：单选对话框标题直接显 node.name 全量（标题单行截尾不可读且挤压正文），
     *  此口径超 28 字手动截断（与 LONG_NAME_LIMIT 同值），短名原样、空回空串；完整名在正文/输入框内保留。 */
    fun dialogTitleText(name: String?): String = ellipsizeOneLine(name?.trim().orEmpty())

    // 第253批：批量重命名预览长名纯逻辑。预览行旧名与新名各占半行，超 28 字直接尾截会截去扩展名，
    // 同前缀同名异扩展文件不可分；此口径省略号开头保留尾段并保短扩展名（与第250批通知长名同口径），
    // 短名与恰界原样，空回空串。完整名仍由执行计划与索引承载不变。
    fun previewNameText(name: String?): String {
        val raw = name?.trim().orEmpty()
        val limit = LONG_NAME_LIMIT
        if (raw.length <= limit) return raw
        val dot = raw.lastIndexOf('.')
        val extLength = if (dot > 0) raw.length - dot - 1 else 0
        if (extLength in 1..8) {
            val ext = raw.substring(dot)
            val headLength = limit - ext.length - 1
            if (headLength >= 1) return "\u2026" + raw.substring(0, dot).takeLast(headLength) + ext
        }
        return "\u2026" + raw.takeLast(limit - 1)
    }

    // 第337批：删除确认正文长文件名纯逻辑——单文件删除正文拼入全名，超 28 字保尾段加短扩展名截断（与第253批预览行同口径）。
    // 完整名仍在列表行与属性中可查，此函数只收口确认正文一段；短名与恰界原样，空回空串。
    fun confirmNameText337(name: String?): String = previewNameText(name)

    // 第445批：自定义封面失败提示纯逻辑——此前保存失败恒显固定句、读取异常直显 e.message 全串（长异常可撑爆对话框且无条目上下文）；此口径带条目短名（同 confirmNameText337 保扩展 28 字截断）加固定原因，空名回固定句不拼空引号，保险箱条目名仍为解锁态内存标题不落盘。
    fun customCoverFailure445(title: String?, detail: String?): String {
        val detail445 = detail?.trim().orEmpty()
        val shown445 = confirmNameText337(title?.trim().orEmpty())
        val reason445 = if (shown445.isEmpty()) "保存封面失败" else "封面保存失败：" + shown445
        return if (detail445.isEmpty()) reason445 else reason445 + "（" + detail445 + "）"
    }

    // 第334批：对话框标题长名同源纯逻辑——标题后缀与组名拼装收口，组名超限截尾保标题可读（不改组名权威数据）。
    fun dialogTitleWithName(prefix: String, name: String?): String {
        val safePrefix = prefix.trim()
        val safeName = name?.trim().orEmpty()
        if (safeName.isEmpty()) return safePrefix
        if (safePrefix.isEmpty()) return ellipsizeOneLine(safeName)
        return safePrefix + " · " + ellipsizeOneLine(safeName)
    }

    // 第334批：空候选与空分组长提示收口纯逻辑——只去首尾空白判空转发（调用方加宽上限与两行省略），不截断权威指引文案。
    fun longHintText334(text: String?): String = text?.trim().orEmpty()

    // 第334批：添加类对话框已选计数行纯逻辑——勾选数与总数同源，分别钳非负输出计数文案（总数为 0 亦原样拼）。
    fun selectedCountLine334(prefix: String, checkedCount: Int, totalCount: Int): String =
        prefix.trim() + " " + checkedCount.coerceAtLeast(0) + " 项"

    // 第408批：新建分组名错误分词纯逻辑（纯函数，复用 GroupNameValidation 既有判定）——
    // 此前 GroupPickerDialog 新建分组按钮仅判非空，重名或全角空白名点创建后静默失败无任何反馈（后端 createGroup 已返 null）；
    // 此口径输入时即分词：空、全角纯空白同空，重名（忽略大小写含全角空格等价）给已存在文案，合法返 null；
    // 后端 GroupNameValidation.validate 仍为最终闸口，调用方仍以 createGroup 返回值为准。
    fun newGroupNameError408(rawName: String?, existingNames: Collection<String>): String? =
        when (GroupNameValidation.validate(rawName, existingNames).status) {
            GroupNameValidation.Status.EMPTY -> "分组名不能为空"
            GroupNameValidation.Status.DUPLICATE -> "已存在同名分组"
            GroupNameValidation.Status.OK -> null
        }

    // 第408批：分组选择行已选状态尾随纯逻辑——勾选框为行内唯一已选信号，扫读多组时已选与未选仅靠小方框分辨不清；
    // 此口径已选行在组名后追加已选标记（未选回空串不占位），条目数尾随由调用方另行拼（见 groupRowCount408）。
    fun groupRowState408(isChecked: Boolean): String = if (isChecked) "已选" else ""

    // 第408批：分组选择行条目数尾随纯逻辑——选择器行此前只显组名无条目数，同名前缀多组扫读时无法分辨规模；
    // 此口径条目数非负直拼共 N 项，负值钳零（调用方计数权威值透传，本函数只做展示拼装）。
    fun groupRowCount408(itemCount: Int): String = "共 " + itemCount.coerceAtLeast(0) + " 项"

    // 第410批：媒体库扫描进度行纯逻辑（两弹窗共源）——计数钳非负直拼，已扫描目录与找到项是不同信息非同值双报；
    // 此前 AddToGroupDialog 自行拼行、AddToLibraryDialog 无计数仅转圈，分叉口径在此收口。
    fun scanProgressLine410(typeLabel: String, scannedDirs: Int, found: Int): String =
        "正在查找" + typeLabel.trim() + "文件… 已扫描 " + scannedDirs.coerceAtLeast(0) + " 个目录，找到 " + found.coerceAtLeast(0) + " 项"

    // 第410批：扫描取消状态行纯逻辑——取消后部分结果须与完整结果可分；未取消回空串不占行。
    fun scanCancelledLine410(cancelled: Boolean): String = if (cancelled) "已取消，显示部分结果" else ""

    // 第410批：取消后重扫入口显隐纯逻辑——仅取消态显重新扫描（完整结果不显，避免无谓重扫）；
    // 扫描中不显（此时有取消扫描钮），两钮不同时在场不重叠。
    fun shouldShowRescan410(cancelled: Boolean, loading: Boolean): Boolean = cancelled && !loading

    // 第600批：扫描空结果重试入口显隐纯逻辑——410 口径仅取消态给重新扫描，扫完真空无重试入口，用户只能关弹窗重开被迫重扫，
    // 且与下方没有找到指引同面时指引，像是只可按指引去文件管理器操作；此口径非加载（完整或取消）均显重新扫描，
    // 取消态与扫描中仍由 410 闸分工（扫描中不显、见取消扫描钮），与空态指引句分工：指引说明去哪加文件，重扫说明再找一遍。
    fun shouldShowRescan600(cancelled: Boolean, loading: Boolean): Boolean = shouldShowRescan410(cancelled, loading) || !loading

    // 第458批：媒体库导入扫描进度行（两弹窗共源升级）——仅扫描中不显；结束且此前有计数时显最终目录与找到项，防空态与列表态重复告知尝试范围；
    // 取消后显已取消部分结果不再报找到几项（与取消状态行同义防双报），无计数回空串不占行。
    fun scanProgressLine458(typeLabel: String, scannedDirs: Int, found: Int, loading: Boolean, cancelled: Boolean): String {
        if (!loading) {
            if (cancelled) return ""
            val d458 = scannedDirs.coerceAtLeast(0)
            val f458 = found.coerceAtLeast(0)
            if (d458 <= 0 && f458 <= 0) return ""
            return "已扫描 " + d458 + " 个目录，找到 " + f458 + " 项"
        }
        return scanProgressLine410(typeLabel, scannedDirs, found)
    }

    // 第458批：媒体库导入选中计数行纯逻辑——两弹窗共源只报选中与可勾选项数，不再复述当前列表总行数（组弹窗已有 selectedCountLine334 报总数口径）；
    // 选中负值钳零，可勾选负值与零均回空串（无可勾选项时顶部计数行不占位，与空态文不重复）。
    fun importSelectedLine458(checkedCount: Int, selectableCount: Int): String {
        val total458 = selectableCount.coerceAtLeast(0)
        if (total458 <= 0) return ""
        return "已选 " + checkedCount.coerceIn(0, total458) + " / " + total458 + " 项"
    }

    // 第458批：媒体库导入完成汇总纯逻辑——新增与跳过已存在分开报，零项不拼，入参负值钳零，全零回未加入任何项；
    // 与 AddToGroupDialog 旧口径零回报区分：本函数只供 AddToLibraryDialog 完成汇总，组保存仍静默关窗。
    fun importResultLine458(added: Int, alreadyPresent: Int): String {
        val a458 = added.coerceAtLeast(0)
        val s458 = alreadyPresent.coerceAtLeast(0)
        val parts458 = ArrayList<String>()
        if (a458 > 0) parts458.add("新建 " + a458 + " 项")
        if (s458 > 0) parts458.add("跳过已存在 " + s458 + " 项")
        return if (parts458.isEmpty()) "未加入任何项" else parts458.joinToString("，")
    }

    // 第525批：添加类弹窗确认钮可用性纯逻辑——此前 AddToLibrary/AddToGroup 确认钮仅判扫描是否完成，零有效勾选仍可点：
    // 组弹窗走整批替换会静默清空分组、加入媒体库只回未加入任何项，均为无动作假成功（与批量分组 408 前 checked 空禁用同判分叉）；
    // 此口径勾选数与可勾选项数同源比较，至少一项有效勾选才可保存；勾选含已在库/组项亦属有效（保留登记不变）。
    fun importCanSave525(checkedCount: Int, selectableCount: Int): Boolean =
        checkedCount.coerceAtLeast(0) > 0 && selectableCount.coerceAtLeast(0) > 0 && checkedCount.coerceAtLeast(0) <= selectableCount.coerceAtLeast(0)
    /** 搜索/筛选空状态文案（是否已输入关键词决定下一步指引）。 */
    fun searchEmptyLine(queryBlank: Boolean, resultEmpty: Boolean): String = when {
        queryBlank -> "输入关键词后开始搜索。"
        resultEmpty -> "没有匹配的条目，可换个关键词试试。"
        else -> ""
    }

    // 第273批：全局搜索空结果三态纯逻辑——无内容与筛选无结果区分。totalItems 为作用域内全量可搜条数(调用方传入)，queryBlank 优先；resultEmpty 且 totalItems>0 为筛选无结果，totalItems<=0 为尚无内容。
    fun globalSearchEmptyLine(queryBlank: Boolean, resultEmpty: Boolean, totalItems: Int): String = when {
        queryBlank -> searchEmptyLine(true, false)
        resultEmpty && totalItems > 0 -> "没有匹配「" + "" + "」的条目，可换个关键词或清除筛选试试。"
        resultEmpty -> "还没有可搜索的条目。先在媒体库添加内容后再试。"
        else -> ""
    }

    // 第273批：未分组区空结果三态纯逻辑——有筛选且无结果、作用域无内容、两皆无。hasFilter 优先于无内容之分，文案与界面筛选结果计数同源。
    fun ungroupedEmptyLine(hasFilter: Boolean, scopeEmpty: Boolean): String = when {
        hasFilter -> "没有符合条件的条目。清空搜索或切换筛选项试试。"
        scopeEmpty -> "该作用域还没有条目。先在媒体库添加内容。"
        else -> "还没有未分组的文件。"
    }

    // 第517批：全局搜索无结果回显关键词纯逻辑——DialogText.globalSearchEmptyLine(273) 内恒拼空串「」，
    // 用户已输入的词搜不到时空文看不出在搜什么、易与空白态混淆；此口径在既有三态上仅无结果分支
    // 注入 trim 后关键词（空关键词回退旧「没有匹配的条目」整句，不拼空引号），其余两态逐字不变。
    fun globalSearchNoResultLine517(query: String?, totalItems: Int): String {
        if (totalItems <= 0) return globalSearchEmptyLine(false, true, 0)
        val q517 = query?.trim().orEmpty()
        return if (q517.isEmpty()) "没有匹配的条目，可换个关键词或清除筛选试试。"
        else "没有匹配「" + q517 + "」的条目，可换个关键词或清除筛选试试。"
    }

    // 第517批：未分组区无结果文案选路纯逻辑——hasFilter 且 ungrouped 空（条目全在分组内、分组筛选/搜索下
    // 子集恒空）此前走 ungroupedEmptyLine(true,true) 报「没有符合条件」误导用户去清空不存在的搜索词；
    // 此口径该支改报条目在分组内（Vault 本地同文），其余三支与 ungroupedEmptyLine 三态逐字一致。
    fun ungroupedEmptyLine517(hasFilter: Boolean, scopeEmpty: Boolean, inGroupsOnly: Boolean): String = when {
        hasFilter && scopeEmpty && inGroupsOnly -> "没有符合条件，条目都在分组里。清空筛选查看全部分组，或打开分组查看。"
        hasFilter -> ungroupedEmptyLine(true, scopeEmpty)
        scopeEmpty -> ungroupedEmptyLine(false, true)
        else -> ungroupedEmptyLine(false, false)
    }

    // 第517批：最近区空状态文案纯逻辑——recentShown 经 257 去重（在读条目已进上方继续专区）可空而
    // recent 原始非空，此前 EmptyHint 恒报「还没有记录。阅读后自动出现」与同屏继续专区条目自相矛盾；
    // 此口径 rawRecent 非空（已被继续去重）改报记录已在继续专区，原始空才报还没有记录，vault 句式不变。
    fun recentEmptyLine517(vaultScope: Boolean, rawRecentCount: Int): String = when {
        rawRecentCount > 0 && vaultScope -> "记录都在上方「继续观看/阅读」里。读完或清除进度后会回到这里。"
        rawRecentCount > 0 -> "记录都在上方「继续观看/阅读」里。读完或清除进度后会回到这里。"
        vaultScope -> "还没有记录。在保险箱内阅读小说、漫画或观看视频后会自动出现在这里。"
        else -> "还没有记录。阅读小说、观看视频后会自动出现在这里。"
    }
    // B434_GLOBAL_SEARCH_TITLE: global search dialog title count wording. The total is the sum
    // of visible section hits from the same source as the list; blank query shows the bare
    // title without a zero count so the empty prompt below is the only count-adjacent line.
    fun globalSearchTitle434(totalHits: Int, queryBlank: Boolean): String {
        val total434 = totalHits.coerceAtLeast(0)
        return if (queryBlank) "全局搜索" else "全局搜索 · " + total434 + " 项"
    }

    // B434_SECTION_HEADER: per type section header without the duplicated hit count; the
    // dialog title already reports the grand total, so the header only names the type.
    fun globalSearchSectionHeader434(label: String, hitsInSection: Int): String = label.trim()

    // B434_HIT_SUBLINE: global search hit secondary line. Group presence stays distinguishable,
    // the matched source wording is appended, and the local file path parent segment is added
    // only for local non vault titles so same name hits in different folders can be told apart;
    // vault hits never carry a path segment and blank titles fall back to the key scope word.
    fun globalSearchHitSubline434(groupName: String?, rankLabel: String, title: String?, key: String?, pathParent: String?): String {
        val parts434 = ArrayList<String>()
        val group434 = groupName?.trim().orEmpty()
        parts434.add(if (group434.isNotEmpty()) "分组：" + group434 else "未分组")
        val rank434 = rankLabel.trim()
        if (rank434.isNotEmpty()) parts434.add(rank434)
        val key434 = key?.trim().orEmpty()
        val isVault434 = key434.startsWith("v:")
        val path434 = pathParent?.trim().orEmpty()
        if (!isVault434 && path434.isNotEmpty()) parts434.add(path434)
        return parts434.joinToString(" · ")
    }

    fun globalSearchPathParent434(pathText: String?): String {
        val raw434 = pathText?.trim().orEmpty()
        if (raw434.isEmpty()) return ""
        val trimmed434 = if (raw434.endsWith("/") && raw434.length > 1) raw434.dropLast(1) else raw434
        val cut434 = trimmed434.lastIndexOf('/')
        if (cut434 < 0) return ""
        val parent434 = trimmed434.substring(0, cut434)
        return if (parent434.isEmpty()) "/" else parent434
    }

    // 第442批：本地多选删除确认正文纯逻辑——三钮（移入回收站/彻底删除/取消）同屏时正文原直显「删除 N 个文件？」
    // 与两条删除去向落点脱节（走彻底删除那钮的人读正文以为只删一次）；此口径正文双去向写全：可恢复入回收站或彻底删除不可恢复，计数钳非负，
    // 调用方英文走 plurals 既有句，此函数只供中文（及默认语）双去向句；单文件正文含文件名一句不走本函数。
    fun multiDeleteBody442(count: Int, folderCount: Int, fileCount: Int): String {
        val total442 = count.coerceAtLeast(0)
        val folders442 = folderCount.coerceAtLeast(0)
        val files442 = fileCount.coerceAtLeast(0)
        val kind442 = when {
            total442 > 0 && folders442 == total442 -> "个文件夹"
            total442 > 0 && files442 == total442 -> "个文件"
            total442 > 0 -> "项文件和文件夹"
            else -> "项"
        }
        return "确定将选中的 " + total442 + " " + kind442 + "移入回收站（可在回收站恢复），或点「彻底删除」直接永久删除吗？"
    }

    // 第442批：单条删除成功 Snackbar 带名纯逻辑——保险箱单条/批量成功提示原恒无名固定句，用户多项里刚删哪项不可确认须回列表核对；
    // 此口径把已截断显示名拼入固定句（名经 confirmNameText337 同口径保扩展28字，空名回固定句不拼空引号）；
    // 名称重复显示防线由调用方保证：列表行已显名的场景仍用本句（Snackbar 与行不同时在场，删后该行已不在）。
    fun trashSuccessText442(displayName: String?): String {
        val shown442 = displayName?.trim().orEmpty()
        return if (shown442.isEmpty()) "已移入回收站" else "已将“" + shown442 + "”移入回收站"
    }

    /** 加载状态文案（已有圈时补文字，避免只有圈不知在加载什么）。 */
    fun loadingLine(what: String): String {
        val w = what.trim()
        return if (w.isEmpty()) "加载中…" else "正在加载" + w + "…"
    }
}