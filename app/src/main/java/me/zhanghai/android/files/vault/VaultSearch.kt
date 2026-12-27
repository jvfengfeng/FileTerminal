package me.zhanghai.android.files.vault

import java.util.Locale

/** 保险箱内按文件名/标签搜索的纯逻辑：只对已解密的内存节点列表做关键词匹配（锁定时界面不渲染、结果不可见）。 */
object VaultSearch {
    const val MAX_RESULTS = 200

    /** 搜索结果：节点与其所在文件夹路径（根目录用空串表示）。 */
    data class Hit(val node: VaultNode, val pathLabel: String)

    fun normalizeKeyword(raw: String?): String = (raw ?: "").trim()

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
        return nodes.filter { matches(it.name, kw) || VaultTags.matchesKeyword(it.tags, kw) }
            .sortedWith(compareBy<VaultNode> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.id })
            .take(MAX_RESULTS)
            .map { Hit(it, pathLabel(it)) }
    }
}
