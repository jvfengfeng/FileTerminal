package me.zhanghai.android.files.library

import me.zhanghai.android.files.core.media.MediaTypes
import org.json.JSONArray
import org.json.JSONObject

/** 备份纯数据（与落盘 JSON 对应部分）。保险箱条目导出的 title 必须为空（见 toJson）。 */
data class LibraryBackupGroup(val group: MediaGroup, val itemKeys: List<String>, val itemAddedAt: Map<String, Long> = emptyMap())
data class LibraryBackupData(val items: List<MediaItem>, val groups: List<LibraryBackupGroup>, val progresses: List<MediaProgress>, val titles: Map<String, String> = emptyMap(), val dailySpent: Map<String, Map<String, Long>> = emptyMap())
data class LibraryBackupMergeResult(val itemsAdded: Int = 0, val itemsUpdated: Int = 0, val progressesUpdated: Int = 0, val groupsAdded: Int = 0)
data class MergedBackup(val items: List<MediaItem>, val groups: List<LibraryBackupGroup>, val progresses: List<MediaProgress>, val result: LibraryBackupMergeResult, val dailySpent: Map<String, Map<String, Long>> = emptyMap(), val titles: Map<String, String> = emptyMap())

object LibraryBackupMerge {
    const val BACKUP_VERSION = 1
    const val APP = "FileTerminal"

    /** 第137批：备份文本上限（字符数 ≈ UTF-8 字节上界粗判）——现有媒体库量级（万条）远低于此，越界整包拒绝。 */
    const val MAX_BACKUP_CHARS: Int = 16 * 1024 * 1024

    /** Batch114: strict group-field gate for backup parse (id/type required; scope normalized to local/vault). Pure. */
    fun isValidGroupFields(id: String, type: String): Boolean = id.isNotBlank() && type.isNotBlank()

    fun normalizeScope(raw: String?): String = if (raw == MediaTypes.SCOPE_VAULT) MediaTypes.SCOPE_VAULT else MediaTypes.SCOPE_LOCAL

    fun merge(current: LibraryBackupData, incoming: LibraryBackupData): MergedBackup {
        var itemsAdded = 0; var itemsUpdated = 0; var progUpdated = 0; var groupsAdded = 0
        val items = LinkedHashMap<String, MediaItem>()
        current.items.forEach { items[it.key] = it }
        // 第137批：重复 key 先去重（同 key 保留首条非空标题条目、spentMs 取较大者、addedAt 取较大者），
        // 再与现有库合并计数——重复条目不得虚增 itemsUpdated、标题不取末条覆盖。
        val dedupedInc = LinkedHashMap<String, MediaItem>()
        for (inc in incoming.items) {
            val prev = dedupedInc[inc.key]
            if (prev == null) { dedupedInc[inc.key] = inc }
            else {
                val title = when { inc.key.startsWith("v:") -> prev.title; prev.title.isNotBlank() -> prev.title; inc.title.isNotBlank() -> inc.title; else -> prev.title }
                dedupedInc[inc.key] = prev.copy(title = title, spentMs = maxOf(prev.spentMs, inc.spentMs), addedAt = maxOf(prev.addedAt, inc.addedAt))
            }
        }
        for (inc in dedupedInc.values) {
            val old = items[inc.key]
            if (old == null) { items[inc.key] = inc; itemsAdded++ }
            else {
                // 同 key 以导入为准，但保留较大的 spentMs、非空本地标题（保险箱标题本就为空，解锁回填）
                val title = when { inc.key.startsWith("v:") -> old.title; inc.title.isNotBlank() -> inc.title; else -> old.title }
                // 第484批：保险箱条目的标签/备注/封面在导出时恒为空（脱敏），导入覆盖会把现库密文对应的明文清空且落盘时清密文缓存、永久丢失；已存在时保留现值。本地条目仍以导入为准（可清空）。sizeBytes 亦同理：导入为未知(-1)时保留旧大小。
                val mergedTags = if (inc.key.startsWith("v:")) old.tags else inc.tags
                val mergedNote = if (inc.key.startsWith("v:")) old.note else inc.note
                val mergedCover = if (inc.key.startsWith("v:")) old.customCover else inc.customCover
                val mergedSize = if (inc.sizeBytes >= 0L) inc.sizeBytes else old.sizeBytes
                items[inc.key] = inc.copy(title = title, tags = mergedTags, note = mergedNote, customCover = mergedCover, sizeBytes = mergedSize, spentMs = maxOf(old.spentMs, inc.spentMs), addedAt = if (inc.addedAt > 0L) inc.addedAt else old.addedAt)
                itemsUpdated++
            }
        }
        val progs = LinkedHashMap<String, MediaProgress>()
        current.progresses.forEach { progs[it.key] = it }
        // 第137批：重复 key 进度先去重（updatedAt 较大者胜出，平局保留首条），再与现有库判定更新（计数与胜出值一致）。
        val dedupedProg = LinkedHashMap<String, MediaProgress>()
        for (inc in incoming.progresses) {
            val prev = dedupedProg[inc.key]
            if (prev == null || inc.updatedAt > prev.updatedAt) dedupedProg[inc.key] = inc
        }
        for (inc in dedupedProg.values) {
            val old = progs[inc.key]
            if (old == null || inc.updatedAt >= old.updatedAt) {
                // 第484批：保险箱进度导入标题恒为占位串，覆盖会使进度标题丢失（进度本身无 titleEnc 之外的回填面）。已存在且为保险箱条目时保留旧标题。
                val mergedProg = if (old != null && inc.key.startsWith("v:")) inc.copy(title = old.title) else inc
                progs[inc.key] = mergedProg; if (old != null) progUpdated++
            }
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
        // 第494批：未登记条目的进度（如直接播放未入媒体库的视频经 setProgress 落盘的进度）不再整行丢弃——
        // 此前 keptProgs 按 items 存在性过滤使这类进度在备份合并/导入后整行消失、续播丢失；现口径：仅丢弃键为空串的无效进度行。
        // 注意：此变化仅保留进度行本身不凭空造条目，画面仍以条目表为准（见 MediaLibrary.importBackupData）。
        val keptProgs = progs.values.filter { it.key.isNotEmpty() }
        // 第 172 批：按日时长随备份一同合并（同 key 同日取较大者，与 spentMs 取较大同口径），并丢弃无对应条目的幽灵 key，
        // 否则导入后条目累计时长已恢复而日历表全空、日历汇总与累计对不上。此前备份不带 dailySpent 是对账缺口。
        val mergedDaily = LinkedHashMap<String, Map<String, Long>>()
        val dailyKeys = LinkedHashSet<String>()
        dailyKeys.addAll(current.dailySpent.keys)
        dailyKeys.addAll(incoming.dailySpent.keys)
        for (k2 in dailyKeys) {
            if (!items.containsKey(k2)) continue
            val mergedInner = LinkedHashMap<String, Long>()
            val innerCur = ReadingCalendar.normalize(current.dailySpent[k2])
            val innerInc = ReadingCalendar.normalize(incoming.dailySpent[k2])
            val dayKeys = LinkedHashSet<String>()
            dayKeys.addAll(innerCur.keys)
            dayKeys.addAll(innerInc.keys)
            for (dk in dayKeys) {
                mergedInner[dk] = maxOf(innerCur[dk] ?: 0L, innerInc[dk] ?: 0L).coerceAtMost(ReadingCalendar.MAX_DAY_MS)
            }
            if (mergedInner.isNotEmpty()) mergedDaily[k2] = mergedInner
        }
        // 第484批：titles 表随合并返回。保险箱条目标题不进备份，现库 titles 明文回填值须保留，否则导入后展示回退占位。本地条目以现库/导入非空标题为准（与条目 title 同口径）。
        val mergedTitles = LinkedHashMap<String, String>()
        mergedTitles.putAll(current.titles)
        for ((tk, tv) in incoming.titles) {
            if (tk.startsWith("v:")) continue
            if (tv.isNotBlank() || !mergedTitles.containsKey(tk)) mergedTitles[tk] = tv
        }
        val liveTitleKeys = items.keys
        val keptTitles = LinkedHashMap<String, String>()
        for ((tk, tv) in mergedTitles) if (liveTitleKeys.contains(tk)) keptTitles[tk] = tv
        return MergedBackup(items.values.toList(), groups.values.toList(), keptProgs, LibraryBackupMergeResult(itemsAdded, itemsUpdated, progUpdated, groupsAdded), mergedDaily, keptTitles)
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
            // 第169批：自定义封面文件名/大小/最近打开随本机备份导出（仅文件名与数字，无图像内容）；旧版本忽略此三字段，新版本缺字段按默认读。
            // 第311批：保险箱条目的自定义封面文件名不导出（与标题、备注、标签同口径，文件名由真实标题派生带离设备即泄露）；本地条目照常导出供换机恢复。
            if (!item.key.startsWith("v:")) item.customCover?.let { if (it.isNotEmpty()) o.put("customCover", it) }
            if (item.sizeBytes >= 0L) o.put("sizeBytes", item.sizeBytes)
            if (item.lastOpenedAt > 0L) o.put("lastOpenedAt", item.lastOpenedAt)
            item.readOverride?.let { o.put("read", it) }
            // 第169批：保险箱条目的标签绝不导出明文（与标题/备注同口径，导出文件可被带离设备）；本地标签原样。
            if (!item.key.startsWith("v:") && item.tags.isNotEmpty()) o.put("tags", JSONArray(item.tags))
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
        // 第 172 批：按日时长随备份导出（仅 key 与日期数字，无标题/正文）；旧版本忽略此字段，新版本缺字段时按空表读，向后兼容
        val dsObj = JSONObject()
        for ((k, inner) in data.dailySpent) {
            val norm = ReadingCalendar.normalize(inner)
            if (norm.isEmpty()) continue
            val io = JSONObject()
            for ((dk, v) in norm) io.put(dk, v)
            dsObj.put(k, io)
        }
        if (dsObj.length() > 0) root.put("dailySpent", dsObj)
        return root.toString()
    }

    /** 第137批：数值字段的严格取值——仅当值为 Number 时返回其 longValue，否则 null（字符串冒充数字在此被拒）。 */
    private fun numField(o: JSONObject, name: String): Long? {
        val v = o.opt(name)
        return if (v is Number) v.toLong() else null
    }

    fun parse(text: String): LibraryBackupData {
        // 第137批：超大备份整包拒绝（调用方整读后先判，否则内存/解析双倍占用且提示不可读）。
        // MAX_BACKUP_CHARS 常量收敛在 LibraryBackupMerge，空备份提示在调用方（MediaLibraryActivity）。
        if (text.length > LibraryBackupMerge.MAX_BACKUP_CHARS) throw IllegalArgumentException("备份文件过大，请确认选择的是媒体库备份文件")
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
            // 第137批：类型错误字段整包拒绝（字符串冒充数字/数字冒充布尔），避免 opt* 静默改义
            // （readOverride 被误设已读、favorite 被吞、rating 被清零）且导入后无从察觉；错误信息带项号。
            val ratingVal = o.optInt("rating", 0)
            if (o.has("rating") && !o.isNull("rating") && ratingVal.toLong() != numField(o, "rating")) throw IllegalArgumentException("备份字段类型错误（第 ${i + 1} 项 rating）")
            if (o.has("favorite") && !o.isNull("favorite") && o.opt("favorite") !is Boolean) throw IllegalArgumentException("备份字段类型错误（第 ${i + 1} 项 favorite）")
            if (o.has("read") && !o.isNull("read") && o.opt("read") !is Boolean) throw IllegalArgumentException("备份字段类型错误（第 ${i + 1} 项 read）")
            val spentVal = o.optLong("spentMs", 0L)
            if (o.has("spentMs") && !o.isNull("spentMs") && spentVal != numField(o, "spentMs")) throw IllegalArgumentException("备份字段类型错误（第 ${i + 1} 项 spentMs）")
            val addedVal = o.optLong("addedAt", 0L)
            if (o.has("addedAt") && !o.isNull("addedAt") && addedVal != numField(o, "addedAt")) throw IllegalArgumentException("备份字段类型错误（第 ${i + 1} 项 addedAt）")
            if (o.has("customCover") && !o.isNull("customCover") && o.opt("customCover") !is String) throw IllegalArgumentException("备份字段类型错误（第 ${i + 1} 项 customCover）")
            // 第311批：保险箱条目导入时恒丢弃 customCover（旧导出或外部构造备份带了该字段也不得把裸文件名挂到保险箱条目上），本地条目照常归一恢复。
            val customCoverVal = if (key.startsWith("v:") || o.isNull("customCover")) null else EntryNotes.normalizeCoverName(o.optString("customCover"))
            val sizeVal = o.optLong("sizeBytes", -1L)
            if (o.has("sizeBytes") && !o.isNull("sizeBytes") && sizeVal != numField(o, "sizeBytes")) throw IllegalArgumentException("备份字段类型错误（第 ${i + 1} 项 sizeBytes）")
            val openedVal = o.optLong("lastOpenedAt", 0L)
            if (o.has("lastOpenedAt") && !o.isNull("lastOpenedAt") && openedVal != numField(o, "lastOpenedAt")) throw IllegalArgumentException("备份字段类型错误（第 ${i + 1} 项 lastOpenedAt）")
            items.add(MediaItem(key = key, type = type, title = if (key.startsWith("v:")) "保险箱文件" else o.optString("title"), addedAt = addedVal, favorite = o.optBoolean("favorite", false), readOverride = if (o.isNull("read")) null else o.optBoolean("read"), tags = if (key.startsWith("v:")) emptyList() else tags, customCover = customCoverVal, spentMs = spentVal, rating = ratingVal.coerceIn(0, 5), note = if (key.startsWith("v:")) "" else EntryNotes.normalize(o.optString("note")), sizeBytes = if (sizeVal < 0L) -1L else sizeVal, lastOpenedAt = openedVal))
        }
        val groups = ArrayList<LibraryBackupGroup>()
        val gArr = root.optJSONArray("groups") ?: JSONArray()
        for (i in 0 until gArr.length()) {
            val o = gArr.optJSONObject(i) ?: throw IllegalArgumentException("备份分组损坏（第 ${i + 1} 组）")
            val ia = o.optJSONArray("items") ?: JSONArray(); val keys = ArrayList<String>(); val added = HashMap<String, Long>()
            // 第169批：分组 createdAt 与条目 addedAt 同包严格校验（字符串冒充数字整包拒绝，与条目字段同口径）
            val createdVal = o.optLong("createdAt", 0L)
            if (o.has("createdAt") && !o.isNull("createdAt") && createdVal != numField(o, "createdAt")) throw IllegalArgumentException("备份字段类型错误（第 ${i + 1} 组 createdAt）")
            for (j in 0 until ia.length()) { val io = ia.optJSONObject(j) ?: continue; val k = io.optString("key"); if (k.isNotEmpty()) { keys.add(k); added[k] = io.optLong("addedAt") } }
            val gid = o.optString("id"); val gtype = o.optString("type")
            if (!LibraryBackupMerge.isValidGroupFields(gid, gtype)) throw IllegalArgumentException("备份分组缺少 id/type（第 ${i + 1} 组）")
            groups.add(LibraryBackupGroup(MediaGroup(gid, gtype, o.optString("name"), createdVal, LibraryBackupMerge.normalizeScope(o.optString("scope"))), keys, added))
        }
        val progs = ArrayList<MediaProgress>()
        val pObj = root.optJSONObject("progress") ?: JSONObject()
        for (key in pObj.keys()) {
            val o = pObj.optJSONObject(key) ?: throw IllegalArgumentException("备份进度损坏（" + key + "）")
            // 第169批：进度数值字段同包严格校验；损坏进度行整包拒绝（旧口径 optLong 静默归零会把损坏文件误判为可导入）
            val valueVal = o.optLong("value", 0L); val updatedVal = o.optLong("updatedAt", 0L); val totalVal = o.optLong("total", 0L); val progSpentVal = o.optLong("spentMs", 0L)
            if (o.has("value") && !o.isNull("value") && valueVal != numField(o, "value")) throw IllegalArgumentException("备份字段类型错误（进度 " + key + " value）")
            if (o.has("updatedAt") && !o.isNull("updatedAt") && updatedVal != numField(o, "updatedAt")) throw IllegalArgumentException("备份字段类型错误（进度 " + key + " updatedAt）")
            if (o.has("total") && !o.isNull("total") && totalVal != numField(o, "total")) throw IllegalArgumentException("备份字段类型错误（进度 " + key + " total）")
            if (o.has("spentMs") && !o.isNull("spentMs") && progSpentVal != numField(o, "spentMs")) throw IllegalArgumentException("备份字段类型错误（进度 " + key + " spentMs）")
            progs.add(MediaProgress(key = key, type = o.optString("type"), title = if (key.startsWith("v:")) "保险箱文件" else o.optString("title"), value = valueVal, extra = if (o.isNull("extra")) null else o.optString("extra"), updatedAt = updatedVal, total = totalVal, spentMs = progSpentVal))
        }
        val titles = HashMap<String, String>(); val tObj = root.optJSONObject("titles") ?: JSONObject()
        for (k in tObj.keys()) if (!k.startsWith("v:")) titles[k] = tObj.optString(k)
        // 第 172 批：按日时长解析（缺字段=空表兼容旧备份；非法日期键丢弃、正值钳单日上限，与 library.json 读取同口径）；
        // 值须为数字方计入（字符串冒充数字的单日值丢弃，不整包拒绝——该字段为辅助日历数据且旧备份恒无此字段）
        val dailySpent = LinkedHashMap<String, Map<String, Long>>()
        val dsObj = root.optJSONObject("dailySpent")
        if (dsObj != null) {
            for (k in dsObj.keys()) {
                val io = dsObj.optJSONObject(k) ?: continue
                val inner = HashMap<String, Long>()
                for (dk in io.keys()) {
                    val dayVal = numField(io, dk) ?: continue
                    ReadingCalendar.parseDay(dk)?.let { inner[ReadingCalendar.dayKeyOf(it)] = dayVal }
                }
                val norm = ReadingCalendar.normalize(inner)
                if (norm.isNotEmpty()) dailySpent[k] = norm
            }
        }
        return LibraryBackupData(items, groups, progs, titles, dailySpent)
    }
}
