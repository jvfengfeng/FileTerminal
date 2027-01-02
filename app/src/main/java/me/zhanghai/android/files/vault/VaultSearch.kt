package me.zhanghai.android.files.vault

import java.util.Locale

/** 保险箱内按文件名/标签搜索的纯逻辑：只对已解密的内存节点列表做关键词匹配（锁定时界面不渲染、结果不可见）。 */
object VaultSearch {
    const val MAX_RESULTS = 200

    /** 第143批：命中总数（截断判定用，与 search() 同一匹配口径，不做排序/取前 N）。 */
    fun countMatches(nodes: List<VaultNode>, keyword: String): Int {
        val kw = normalizeKeyword(keyword)
        if (kw.isEmpty()) return 0
        return activeSearchNodes(nodes).count { matches(it.name, kw) || VaultTags.matchesKeyword(it.tags, kw) }
    }

    // 第495批：搜索层自包含回收站守卫——调用方误传全量节点（含回收站子树）时也不得命中回收站条目，
    // 与 VaultManager.listAllNodes 的活动节点口径（activeNodes）一致。按父链判定（含后代、悬空父链防御），
    // 不改 VaultManager.listAllNodes 既有口径向后兼容。
    fun activeSearchNodes(nodes: List<VaultNode>): List<VaultNode> {
        if (nodes.isEmpty()) return nodes
        val byId495 = nodes.associateBy { it.id }
        fun inTrash495(node495: VaultNode): Boolean {
            var cur495: VaultNode? = node495
            val seen495 = HashSet<String>()
            while (cur495 != null && seen495.add(cur495.id)) {
                if (cur495.parentId == VaultTrash.TRASH_ROOT_ID || cur495.trashedAt > 0L) return true
                cur495 = cur495.parentId?.let { byId495[it] }
            }
            return false
        }
        return nodes.filter { !inTrash495(it) }
    }

    /** 搜索结果：节点与其所在文件夹路径（根目录用空串表示）。 */
    data class Hit(val node: VaultNode, val pathLabel: String)

    /** 第283批：保险箱搜索查询归一与本地搜索统一走 SearchKeywordGuard.normalizeQuery（全角转半角、截断 255），避免全角词在保险箱搜不到、本地搜得到的不一致；空/纯全角空格归空。 */
    fun normalizeKeyword(raw: String?): String = SearchKeywordGuard.normalizeQuery(raw)

    /** 第 117 批：保险箱搜索空状态文案（纯逻辑）：空关键词提示下一步、关键词无命中带关键词回显与下一步，真空与搜不到分开说。 */
    // 第403批：空提示内长关键词截断纯逻辑（与文件列表 SearchFilter 同口径：超 24 字时首尾保留中间省略号）；短词原样、空词空串。
    fun displayKeyword403(rawKeyword: String?): String {
        val kw = normalizeKeyword(rawKeyword)
        if (kw.length <= 24) return kw
        val head = 11
        val tail = 12
        return kw.substring(0, head) + "…" + kw.substring(kw.length - tail)
    }
    // 第403批：空关键词提示文案纯逻辑——只报输入指引，不再把搜索框标签同义复述（标签在上、指引在下仅一处口径由调用方承载）；非空走无命中回显（长词经 displayKeyword403 截断）。
    fun searchEmptyGuideText403(rawKeyword: String?): String {
        val kw = displayKeyword403(rawKeyword)
        return if (kw.isEmpty()) "在保险箱全部文件夹中按文件名搜索" else "没有找到匹配「" + kw + "」的文件。换个关键词，或返回浏览查看全部文件。"
    }
    // Batch452 vault search field label pure logic; guide line no longer repeats file name only scope.
    fun searchFieldLabel452(): String = "搜索文件名或标签"
    // Batch452 vault search empty guide pure logic; empty keyword guides scope only, non-empty echoes keyword.
    fun searchEmptyGuide452(rawKeyword: String?): String {
        val kw452 = displayKeyword403(rawKeyword)
        return if (kw452.isEmpty()) "在保险箱全部文件夹中搜索" else "没有找到匹配「" + kw452 + "」的文件。换个关键词，或返回浏览查看全部文件。"
    }
    // Batch452 hit row secondary line pure logic; long path keeps tail with leading ellipsis.
    fun hitSecondaryLine452(pathLabel: String?, tagsText: String?): String {
        val path452 = pathLabel?.trim().orEmpty()
        val tags452 = tagsText?.trim().orEmpty()
        val pathShown452 = if (path452.isEmpty()) "保险箱根目录" else if (path452.length <= 28) path452 else "…" + path452.substring(path452.length - 27)
        return if (tags452.isEmpty()) pathShown452 else pathShown452 + " · " + tags452
    }
    // Batch452 hit node tags text pure logic; reuse normalized tags with overflow summary.
    fun hitTagsText452(tags: Collection<String>?): String = VaultTags.tagOverflowSummary425(tags)
    fun searchEmptyHint(rawKeyword: String?): String {
        val kw = displayKeyword403(rawKeyword)
        return if (kw.isEmpty()) "输入关键词，在保险箱全部文件夹中按文件名搜索" else "没有找到匹配「" + kw + "」的文件。换个关键词，或返回浏览查看全部文件。"
    }

    /** 第 117 批：保险箱当前文件夹空状态文案（纯逻辑）：根目录真空说明如何导入；子文件夹为空说明该文件夹为空、导入入口仍在工具栏，避免误以为整个保险箱为空。 */
    fun vaultFolderEmptyHint(isRoot: Boolean): String =
        if (isRoot) "保险箱是空的\n在文件管理器中长按选择文件夹或文件，点“移入保险箱”" else "这个文件夹是空的\n点右上角菜单导入文件，或返回上级文件夹查看"

    // 第368批：空状态是否提供导入引导按钮纯逻辑——根目录与子文件夹皆给可点引导（根走文件管理移入说明、子文件夹走新建文件夹同一入口），
    // 仅空搜索结果不给（搜索态走搜索空提示另分支），避免空状态只读文案无入口可达。
    fun emptyStateHasIngestGuide368(isFolderEmpty: Boolean, isSearchEmpty: Boolean): Boolean = isFolderEmpty && !isSearchEmpty

    // 第401批：空状态引导按钮纯逻辑——根目录与子文件夹同显新建文件夹（与顶栏新建入口同名同动作），避免第368批引导钮仅在子目录可达时与工具栏入口分叉。
    fun emptyGuideButtonText401(): String = "新建文件夹"

    /** 第143批：截断提示纯逻辑：真实命中数超过上限时界面需明示「仅显示前 N 项」，否则「找到 200 项」会被误读为全部命中。 */
    fun isTruncated(matchCount: Int): Boolean = matchCount > MAX_RESULTS

    fun truncatedHint(matchCount: Int): String =
        if (isTruncated(matchCount)) "命中过多，仅显示前 " + MAX_RESULTS + " 项；请缩小关键词范围" else ""

    // 第234批：搜索命中计数行单行口径——截断时计数与截断提示合并为一行，避免计数行与下方截断提示同义重复两行
    fun matchCountLine(matchCount: Int, shownCount: Int): String {
        val matches = matchCount.coerceAtLeast(0)
        val shown = shownCount.coerceIn(0, if (isTruncated(matches)) MAX_RESULTS else matches)
        return if (isTruncated(matches)) "找到多于 " + MAX_RESULTS + " 项，仅显示前 " + shown + " 项；请缩小关键词范围" else "找到 " + matches + " 项"
    }

    // 第246批：搜索命中行长名手动截断纯逻辑。命中行名走 Compose 单行省略已安全，但命中行点击前需
    // 人工扫读区分同前缀长名，单行省略截去尾段扩展名不可分同名文件；此口径超 28 字以省略号开头截断
    // 并保留短扩展名（与编辑器/归档同口径），短名原样。与 DialogText 长名阈同值 28。
    fun displayHitName(name: String?): String {
        val raw = name?.trim().orEmpty()
        val cap = 28
        if (raw.length <= cap) return raw
        val dotIndex = raw.lastIndexOf('.')
        val extLength = if (dotIndex > 0) raw.length - dotIndex else 0
        val keepExt = if (extLength in 1..9) extLength else 0
        val headBudget = cap - 1 - keepExt
        val head = if (headBudget > 0) raw.substring(0, headBudget) else ""
        val ext = if (keepExt > 0) raw.substring(raw.length - keepExt) else ""
        val cut = '\u2026' + head + ext
        return if (cut.length > cap) raw.substring(0, cap - 1) + '\u2026' else cut
    }

    /** 关键词匹配：不区分大小写、包含匹配；空关键词返回空结果（界面显示为空状态）。 */
    fun matches(name: String, keyword: String): Boolean {
        val kw = normalizeKeyword(keyword)
        if (kw.isEmpty()) return false
        return name.lowercase(Locale.ROOT).contains(kw.lowercase(Locale.ROOT))
    }

    /**
     * 在全部节点（任意顺序）里按文件名搜索，返回命中的节点及其所在路径。
     * 路径由 parentId 链回溯拼成（根目录下为 ""），文件夹在前、名字升序，与浏览列表排序一致；上限 [MAX_RESULTS]。
     */
    fun search(nodes: List<VaultNode>, keyword: String): List<Hit> {
        val kw = normalizeKeyword(keyword)
        if (kw.isEmpty()) return emptyList()
        val byId = nodes.associateBy { it.id }
        fun pathLabel(node: VaultNode): String {
            val parts = mutableListOf<String>()
            var current = node.parentId?.let { byId[it] }
            val seen = HashSet<String>()
            while (current != null && seen.add(current.id)) {
                parts.add(0, current.name)
                current = current.parentId?.let { byId[it] }
            }
            return parts.joinToString(" / ")
        }
        // 第495批：先剔回收站子树再匹配；排序与浏览列表 VaultPin.compareNodes 同口径（置顶组在前、置顶时间倒序、再文件夹优先与名称升序、id 终局稳定），
        // 不再是旧的纯文件夹优先加名称升序（置顶条目在搜索结果中被沉到普通组，与浏览列表置顶展示不一致）。
        val matched = activeSearchNodes(nodes).filter { matches(it.name, kw) || VaultTags.matchesKeyword(it.tags, kw) }
            .sortedWith(Comparator { a495, b495 ->
                val cmp495 = VaultPin.compareNodes(a495.pinnedAt, a495.isDirectory, a495.name, b495.pinnedAt, b495.isDirectory, b495.name)
                if (cmp495 != 0) cmp495 else a495.id.compareTo(b495.id)
            })
        return matched.take(MAX_RESULTS).map { Hit(it, pathLabel(it)) }
    }
}
