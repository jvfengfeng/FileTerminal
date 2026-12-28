package me.zhanghai.android.files.library

import me.zhanghai.android.files.core.media.MediaTypes
import org.json.JSONArray
import org.json.JSONObject

/** 备份纯数据（与落盘 JSON 对应部分）。保险箱条目导出的 title 必须为空（见 toJson）。 */
data class LibraryBackupGroup(val group: MediaGroup, val itemKeys: List<String>, val itemAddedAt: Map<String, Long> = emptyMap())
data class LibraryBackupData(val items: List<MediaItem>, val groups: List<LibraryBackupGroup>, val progresses: List<MediaProgress>, val titles: Map<String, String> = emptyMap())
data class LibraryBackupMergeResult(val itemsAdded: Int = 0, val itemsUpdated: Int = 0, val progressesUpdated: Int = 0, val groupsAdded: Int = 0)
data class MergedBackup(val items: List<MediaItem>, val groups: List<LibraryBackupGroup>, val progresses: List<MediaProgress>, val result: LibraryBackupMergeResult)

object LibraryBackupMerge {
    const val BACKUP_VERSION = 1
    const val APP = "FileTerminal"

    /** Batch114: strict group-field gate for backup parse (id/type required; scope normalized to local/vault). Pure. */
    fun isValidGroupFields(id: String, type: String): Boolean = id.isNotBlank() && type.isNotBlank()

    fun normalizeScope(raw: String?): String = if (raw == MediaTypes.SCOPE_VAULT) MediaTypes.SCOPE_VAULT else MediaTypes.SCOPE_LOCAL

    fun merge(current: LibraryBackupData, incoming: LibraryBackupData): MergedBackup {
        var itemsAdded = 0; var itemsUpdated = 0; var progUpdated = 0; var groupsAdded = 0
        val items = LinkedHashMap<String, MediaItem>()
        current.items.forEach { items[it.key] = it }
        for (inc in incoming.items) {
            val old = items[inc.key]
            if (old == null) { items[inc.key] = inc; itemsAdded++ }
            else {
                // 同 key 以导入为准，但保留较大的 spentMs、非空本地标题（保险箱标题本就为空，解锁回填）
                val title = when { inc.key.startsWith("v:") -> old.title; inc.title.isNotBlank() -> inc.title; else -> old.title }
                items[inc.key] = inc.copy(title = title, spentMs = maxOf(old.spentMs, inc.spentMs), addedAt = if (inc.addedAt > 0L) inc.addedAt else old.addedAt)
                itemsUpdated++
            }
        }
        val progs = LinkedHashMap<String, MediaProgress>()
        current.progresses.forEach { progs[it.key] = it }
        for (inc in incoming.progresses) {
            val old = progs[inc.key]
            if (old == null || inc.updatedAt >= old.updatedAt) { progs[inc.key] = inc; if (old != null) progUpdated++ }
        }
        val groups = LinkedHashMap<String, LibraryBackupGroup>()
        current.groups.forEach { groups[it.group.id] = it }
        for (inc in incoming.groups) {
            val old = groups[inc.group.id]
            if (old == null) { groups[inc.group.id] = inc.copy(itemKeys = inc.itemKeys.filter { items.containsKey(it) }); groupsAdded++ }
            else {
                val keys = LinkedHashSet<String>(old.itemKeys); keys.addAll(inc.itemKeys.filter { items.containsKey(it) })
                groups[inc.group.id] = old.copy(itemKeys = keys.toList(), itemAddedAt = old.itemAddedAt + inc.itemAddedAt)
            }
        }
        // Batch114: drop progress rows whose key has no item in merged set (orphan progress for deleted/restored-away entries must not resurrect)
        val keptProgs = progs.values.filter { items.containsKey(it.key) }
        return MergedBackup(items.values.toList(), groups.values.toList(), keptProgs, LibraryBackupMergeResult(itemsAdded, itemsUpdated, progUpdated, groupsAdded))
    }
}

object LibraryBackupJson {
    fun toJson(data: LibraryBackupData, exportedAt: Long): String {
        val root = JSONObject()
        root.put("app", LibraryBackupMerge.APP); root.put("backupVersion", LibraryBackupMerge.BACKUP_VERSION); root.put("exportedAt", exportedAt)
        val items = JSONArray()
        for (item in data.items) {
            val o = JSONObject().put("key", item.key).put("type", item.type).put("addedAt", item.addedAt)
            // 保险箱条目：绝不导出明文/密文标题，只留 key/类型/进度数值等非敏感字段
            if (!item.key.startsWith("v:")) {
                o.put("title", item.title)
                // 本地备注随备份导出；保险箱备注绝不导出（见下方跳过）
                if (item.note.isNotEmpty()) o.put("note", item.note)
            }
            if (item.favorite) o.put("favorite", true)
            item.readOverride?.let { o.put("read", it) }
            if (item.tags.isNotEmpty()) o.put("tags", JSONArray(item.tags))
            if (item.rating in 1..5) o.put("rating", item.rating)
            if (item.spentMs > 0) o.put("spentMs", item.spentMs)
            items.put(o)
        }
        root.put("items", items)
        val groups = JSONArray()
        for (g in data.groups) {
            val o = JSONObject().put("id", g.group.id).put("type", g.group.type).put("name", g.group.name).put("createdAt", g.group.createdAt).put("scope", g.group.scope)
            val ia = JSONArray(); for (k in g.itemKeys) ia.put(JSONObject().put("key", k).put("addedAt", g.itemAddedAt[k] ?: 0L))
            o.put("items", ia); groups.put(o)
        }
        root.put("groups", groups)
        val progs = JSONObject()
        for (p in data.progresses) {
            val o = JSONObject().put("type", p.type).put("value", p.value).put("updatedAt", p.updatedAt).put("total", p.total).put("spentMs", p.spentMs)
            if (!p.key.startsWith("v:")) o.put("title", p.title)
            if (p.extra != null) o.put("extra", p.extra)
            progs.put(p.key, o)
        }
        root.put("progress", progs)
        val titles = JSONObject(); for ((k, v) in data.titles) if (!k.startsWith("v:")) titles.put(k, v)
        root.put("titles", titles)
        return root.toString()
    }

    fun parse(text: String): LibraryBackupData {
        val root = try { JSONObject(text) } catch (e: Exception) { throw IllegalArgumentException("备份文件不是有效的 JSON") }
        if (root.optString("app") != LibraryBackupMerge.APP) throw IllegalArgumentException("备份文件格式不正确（缺少 app 标识）")
        val ver = root.optInt("backupVersion", -1)
        if (ver != LibraryBackupMerge.BACKUP_VERSION) throw IllegalArgumentException("不支持的备份版本：$ver")
        val itemsArr = root.optJSONArray("items") ?: throw IllegalArgumentException("备份缺少 items 字段，文件已损坏")
        val items = ArrayList<MediaItem>()
        for (i in 0 until itemsArr.length()) {
            val o = itemsArr.optJSONObject(i) ?: throw IllegalArgumentException("备份条目损坏（第 ${i + 1} 项）")
            val key = o.optString("key"); val type = o.optString("type")
            if (key.isEmpty() || type.isEmpty()) throw IllegalArgumentException("备份条目缺少 key/type（第 ${i + 1} 项）")
            val tagsArr = o.optJSONArray("tags"); val tags = if (tagsArr == null) emptyList() else (0 until tagsArr.length()).map { tagsArr.optString(it) }
            items.add(MediaItem(key = key, type = type, title = if (key.startsWith("v:")) "保险箱文件" else o.optString("title"), addedAt = o.optLong("addedAt"), favorite = o.optBoolean("favorite", false), readOverride = if (o.isNull("read")) null else o.optBoolean("read"), tags = tags, spentMs = o.optLong("spentMs", 0L), rating = o.optInt("rating", 0).coerceIn(0, 5), note = if (key.startsWith("v:")) "" else EntryNotes.normalize(o.optString("note"))))
        }
        val groups = ArrayList<LibraryBackupGroup>()
        val gArr = root.optJSONArray("groups") ?: JSONArray()
        for (i in 0 until gArr.length()) {
            val o = gArr.optJSONObject(i) ?: throw IllegalArgumentException("备份分组损坏（第 ${i + 1} 组）")
            val ia = o.optJSONArray("items") ?: JSONArray(); val keys = ArrayList<String>(); val added = HashMap<String, Long>()
            for (j in 0 until ia.length()) { val io = ia.optJSONObject(j) ?: continue; val k = io.optString("key"); if (k.isNotEmpty()) { keys.add(k); added[k] = io.optLong("addedAt") } }
            val gid = o.optString("id"); val gtype = o.optString("type")
            if (!LibraryBackupMerge.isValidGroupFields(gid, gtype)) throw IllegalArgumentException("备份分组缺少 id/type（第 ${i + 1} 组）")
            groups.add(LibraryBackupGroup(MediaGroup(gid, gtype, o.optString("name"), o.optLong("createdAt"), LibraryBackupMerge.normalizeScope(o.optString("scope"))), keys, added))
        }
        val progs = ArrayList<MediaProgress>()
        val pObj = root.optJSONObject("progress") ?: JSONObject()
        for (key in pObj.keys()) {
            val o = pObj.optJSONObject(key) ?: continue
            progs.add(MediaProgress(key = key, type = o.optString("type"), title = if (key.startsWith("v:")) "保险箱文件" else o.optString("title"), value = o.optLong("value"), extra = if (o.isNull("extra")) null else o.optString("extra"), updatedAt = o.optLong("updatedAt"), total = o.optLong("total", 0L), spentMs = o.optLong("spentMs", 0L)))
        }
        val titles = HashMap<String, String>(); val tObj = root.optJSONObject("titles") ?: JSONObject()
        for (k in tObj.keys()) if (!k.startsWith("v:")) titles[k] = tObj.optString(k)
        return LibraryBackupData(items, groups, progs, titles)
    }
}
