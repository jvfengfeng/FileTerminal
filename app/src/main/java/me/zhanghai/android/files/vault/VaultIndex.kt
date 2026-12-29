/*
 * 保险箱索引：目录树节点（明文仅存在于内存，落盘时整体用主密钥加密）。
 */

package me.zhanghai.android.files.vault

import android.util.Base64
import me.zhanghai.android.files.core.content.ContentNode
import org.json.JSONArray
import org.json.JSONObject

class VaultNode(
    override val id: String,
    override var parentId: String?,
    override var name: String,
    override val isDirectory: Boolean,
    override val size: Long,
    override val lastModified: Long,
    val wrappedKey: ByteArray?,
    var trashedAt: Long = 0L,
    var originalParentId: String? = null,
    var pinnedAt: Long = 0L,
    /** 用户标签（已规范化，见 VaultTags）；旧索引 JSON 无此字段时为空。随加密索引落盘、锁定时不可见。 */
    var tags: List<String> = emptyList(),
    /** 用户备注（trim + 至多 200 字，见 VaultTags.normalizeNote）；旧 JSON 无此字段时为空串。随加密索引落盘。 */
    var note: String = ""
) : ContentNode {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("parentId", parentId ?: JSONObject.NULL)
        put("name", name)
        put("dir", isDirectory)
        put("size", size)
        put("mtime", lastModified)
        put("key", wrappedKey?.let { Base64.encodeToString(it, Base64.NO_WRAP) } ?: JSONObject.NULL)
        if (trashedAt > 0L) put("trashedAt", trashedAt)
        if (pinnedAt > 0L) put("pinnedAt", pinnedAt)
        originalParentId?.let { put("origParent", it) }
        if (tags.isNotEmpty()) put("tags", JSONArray(tags))
        if (note.isNotEmpty()) put("note", note)
    }

    companion object {
        fun fromJson(obj: JSONObject): VaultNode = VaultNode(
            id = obj.getString("id"),
            parentId = if (obj.isNull("parentId")) null else obj.getString("parentId"),
            name = obj.getString("name"),
            isDirectory = obj.getBoolean("dir"),
            size = obj.getLong("size"),
            lastModified = obj.getLong("mtime"),
            wrappedKey = if (obj.isNull("key")) null
            else Base64.decode(obj.getString("key"), Base64.NO_WRAP),
            trashedAt = obj.optLong("trashedAt", 0L),
            pinnedAt = VaultPin.clampedPinnedAt(obj.optLong("pinnedAt", 0L)),
            originalParentId = if (obj.isNull("origParent")) null else obj.optString("origParent").ifEmpty { null },
            tags = run { val arr = obj.optJSONArray("tags"); if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it) } },
            note = obj.optString("note", "")
        )
    }
}

internal class VaultIndex {
    private val nodes = LinkedHashMap<String, VaultNode>()

    fun get(id: String): VaultNode? = nodes[id]

    fun allNodes(): List<VaultNode> = nodes.values.toList()

    fun add(node: VaultNode) {
        nodes[node.id] = node
    }

    fun inTrash(node: VaultNode): Boolean {
        var current: VaultNode? = node
        val seen = HashSet<String>()
        while (current != null && seen.add(current.id)) {
            if (current.parentId == VaultTrash.TRASH_ROOT_ID || current.trashedAt > 0L) return true
            current = current.parentId?.let { nodes[it] }
        }
        return false
    }

    fun activeNodes(): List<VaultNode> = nodes.values.filter { !inTrash(it) }

    fun children(parentId: String?): List<VaultNode> =
        nodes.values.filter { it.parentId == parentId && !inTrash(it) }
            .sortedWith(Comparator { a: VaultNode, b: VaultNode ->
                VaultPin.compareNodes(a.pinnedAt, a.isDirectory, a.name, b.pinnedAt, b.isDirectory, b.name)
            })

    /** 删除节点及其整个子树，返回被删除的节点。 */
    fun remove(nodeId: String): List<VaultNode> {
        val ids = mutableListOf<String>()
        fun collect(id: String) {
            if (!nodes.containsKey(id)) return
            ids += id
            nodes.values.filter { it.parentId == id }.forEach { collect(it.id) }
        }
        collect(nodeId)
        return ids.mapNotNull { nodes.remove(it) }
    }

    fun rename(nodeId: String, newName: String) {
        nodes[nodeId]?.name = newName
    }

    fun setPinnedAt(nodeId: String, pinnedAt: Long) {
        nodes[nodeId]?.pinnedAt = VaultPin.clampedPinnedAt(pinnedAt)
    }

    fun setTags(nodeId: String, tags: List<String>) {
        nodes[nodeId]?.tags = VaultTags.normalizeAll(tags)
    }

    fun setNote(nodeId: String, note: String) {
        nodes[nodeId]?.note = VaultTags.normalizeNote(note)
    }

    /** 回滚用：仅移除单个节点（不递归子树）。 */
    fun removeSingle(nodeId: String) {
        nodes.remove(nodeId)
    }

    fun move(nodeId: String, newParentId: String?, newName: String) {
        val node = nodes[nodeId] ?: return
        node.parentId = newParentId
        node.name = newName
    }

    /** 同级中不重名的名称：重名时追加 " (1)"、" (2)"…；excludeNodeId 用于重命名时排除自身。 */
    fun uniqueName(parentId: String?, desired: String, excludeNodeId: String? = null): String {
        val siblings = nodes.values
            .filter { it.parentId == parentId && it.id != excludeNodeId }
            .map { it.name }.toMutableSet()
        // 第220批：编号保 255 字节上限与导入预检同口径（VaultImportCheck.cappedNumberedName 原生编号逐值不变）
        if (desired !in siblings) return desired
        val dot = desired.lastIndexOf('.')
        val base = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = VaultImportCheck.cappedNumberedName(base, ext, i)
            if (candidate !in siblings) return candidate
            i++
        }
    }

    fun pathOf(node: VaultNode): List<VaultNode> {
        val result = mutableListOf<VaultNode>()
        var current: VaultNode? = node
        while (current != null) {
            result.add(0, current)
            current = current.parentId?.let { nodes[it] }
        }
        return result
    }

    fun fileCount(): Int = activeNodes().count { !it.isDirectory }
    fun folderCount(): Int = activeNodes().count { it.isDirectory }
    fun totalSize(): Long = activeNodes().sumOf { if (it.isDirectory) 0L else it.size }

    fun toJson(): String {
        val array = JSONArray()
        nodes.values.forEach { array.put(it.toJson()) }
        return JSONObject().put("version", 1).put("nodes", array).toString()
    }

    companion object {
        fun fromJson(json: String): VaultIndex {
            val index = VaultIndex()
            val array = JSONObject(json).getJSONArray("nodes")
            for (i in 0 until array.length()) {
                index.add(VaultNode.fromJson(array.getJSONObject(i)))
            }
            return index
        }
    }
}
