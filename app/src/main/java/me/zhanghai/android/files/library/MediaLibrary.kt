/*
 * 本地媒体库：小说 / 漫画 / 视频 共用的分组与阅读/播放进度（仅存于应用私有目录 library.json）。
 */

package me.zhanghai.android.files.library

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.media.MediaFileClassifier
import me.zhanghai.android.files.core.media.MediaTypes
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.Executors

data class MediaGroup(
    val id: String,
    val type: String,
    val name: String,
    val createdAt: Long,
    val scope: String = MediaLibrary.SCOPE_LOCAL
)

data class MediaItem(
    val key: String,
    val type: String,
    val title: String,
    val addedAt: Long,
    /** 用户手动收藏标记（与分组独立）；旧 library.json 无此字段时为 false。 */
    val favorite: Boolean = false,
    /** 手动已读状态：true=已读完、false=未读、null=按进度自动判定；旧文件无此字段时为 null。 */
    val readOverride: Boolean? = null
)

data class MediaProgress(
    val key: String,
    val type: String,
    val title: String,
    val value: Long,
    val extra: String?,
    val updatedAt: Long,
    /** 进度总量（小说=总章节、漫画=总页数、视频=总时长 ms）；旧记录/未知时为 0（百分比不可用）。 */
    val total: Long = 0
)

/** 批量加入媒体库的结果：只统计实际新增与已存在的唯一条目。 */
data class MediaLibraryAddResult(
    val added: Int,
    val alreadyPresent: Int
)

object MediaLibrary {
    const val TYPE_NOVEL = MediaTypes.TYPE_NOVEL
    const val TYPE_MANGA = MediaTypes.TYPE_MANGA
    const val TYPE_VIDEO = MediaTypes.TYPE_VIDEO
    /** 分组作用域：普通媒体库 / 保险箱媒体库（互相隔离，保险箱分组不会出现在普通媒体库里）。 */
    const val SCOPE_LOCAL = MediaTypes.SCOPE_LOCAL
    const val SCOPE_VAULT = MediaTypes.SCOPE_VAULT

    fun keyScope(key: String): String = MediaTypes.keyScope(key)

    private class GroupRecord(var group: MediaGroup) {
        val itemKeys = mutableListOf<String>()
        val itemAddedAt = HashMap<String, Long>()
    }

    private lateinit var file: File
    private val groups = LinkedHashMap<String, GroupRecord>()
    // 已加入媒体库的条目（可不属于任何分组）；分组条目也会同步登记到这里
    private val libraryItems = LinkedHashMap<String, MediaItem>()
    private val progress = LinkedHashMap<String, MediaProgress>()
    private val titles = HashMap<String, String>()
    private val lock = Any()
    // 后台单线程写盘：合并高频更新，避免在 UI 线程做 JSON 序列化 + fsync
    private val writerLock = Any()
    private var writeScheduled = false
    private var writeDirty = false
    // 非预期异常（Throwable）的连续失败次数，用于指数退避与停止重试
    private var unexpectedWriterFailures = 0
    private const val MAX_UNEXPECTED_WRITER_FAILURES = 8
    @Volatile
    private var mainFileValid = false
    @Volatile
    private var saveFailureNotified = false
    private var appContext: Context? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val writerExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "MediaLibraryWriter").apply { isDaemon = true }
    }
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        file = File(appContext!!.filesDir, "library.json")
        // 清理异常退出遗留的写盘临时文件（此时后台 writer 尚未启动，不会删到正在写的文件）
        runCatching {
            File(appContext!!.filesDir, "library.json.tmp").delete()
            File(appContext!!.filesDir, "library.json.bak.tmp").delete()
        }
        load()
    }

    // ---- 分组 ----

    fun groups(type: String, scope: String = SCOPE_LOCAL): List<MediaGroup> = synchronized(lock) {
        groups.values.map { it.group }
            .filter { it.type == type && it.scope == scope }
            .sortedBy { it.createdAt }
    }

    fun createGroup(
        type: String,
        rawName: String,
        scope: String = SCOPE_LOCAL
    ): MediaGroup? = synchronized(lock) {
        val name = rawName.trim()
        if (name.isEmpty()) return null
        val group = MediaGroup(
            UUID.randomUUID().toString(), type, name, System.currentTimeMillis(), scope
        )
        groups[group.id] = GroupRecord(group)
        scheduleSaveLocked()
        bump()
        group
    }

    fun renameGroup(groupId: String, rawName: String): Boolean = synchronized(lock) {
        val name = rawName.trim()
        val record = groups[groupId] ?: return false
        if (name.isEmpty()) return false
        val old = record.group
        record.group = MediaGroup(old.id, old.type, name, old.createdAt, old.scope)
        scheduleSaveLocked()
        bump()
        true
    }

    fun deleteGroup(groupId: String): Boolean = synchronized(lock) {
        if (groups.remove(groupId) == null) return false
        scheduleSaveLocked()
        bump()
        true
    }

    fun addToGroup(groupId: String, key: String, title: String): Boolean = synchronized(lock) {
        val record = groups[groupId] ?: return false
        registerLibraryItemLocked(record.group.type, key, title)
        if (!record.itemKeys.contains(key)) {
            record.itemKeys.add(key)
            record.itemAddedAt[key] = System.currentTimeMillis()
        }
        scheduleSaveLocked()
        bump()
        true
    }

    /** 用给定的 (key -> title) 列表整体替换分组条目（媒体库内“添加内容”用）。 */
    fun setGroupItems(groupId: String, items: List<Pair<String, String>>): Boolean = synchronized(lock) {
        val record = groups[groupId] ?: return false
        val wanted = LinkedHashMap<String, String>()
        for ((key, title) in items) wanted[key] = title
        val existing = record.itemKeys.toList()
        for (key in existing) {
            if (!wanted.containsKey(key)) {
                record.itemKeys.remove(key)
                record.itemAddedAt.remove(key)
            }
        }
        for ((key, title) in wanted) {
            registerLibraryItemLocked(record.group.type, key, title)
            if (!record.itemKeys.contains(key)) {
                record.itemKeys.add(key)
                record.itemAddedAt[key] = System.currentTimeMillis()
            }
        }
        scheduleSaveLocked()
        bump()
        true
    }

    /** 登记到“媒体库条目”（可由分组、最近或其他入口调用，调用方负责保存与 bump）。 */
    private fun registerLibraryItemLocked(type: String, key: String, title: String) {
        titles[key] = title
        val old = libraryItems[key]
        libraryItems[key] = if (old == null) {
            MediaItem(key, type, title, System.currentTimeMillis())
        } else {
            old.copy(type = type, title = title)
        }
    }

    /**
     * 直接把条目加入媒体库（不加入任何分组）。重复调用只更新标题/类型，不重复添加。
     * 保存失败由后台 writer 重试，内存中立即可见。
     */
    fun addToLibrary(type: String, key: String, title: String): Boolean = synchronized(lock) {
        val old = libraryItems[key]
        val now = old?.addedAt ?: System.currentTimeMillis()
        registerLibraryItemLocked(type, key, title)
        if (old == null || old.type != type || old.title != title) {
            libraryItems[key] = (old ?: MediaItem(key, type, title, now)).copy(type = type, title = title)
            scheduleSaveLocked()
            bump()
        }
        true
    }

    /**
     * 批量直接把条目加入媒体库（不加入任何分组）。
     * 先按 key 去重，再跳过已经在媒体库中的条目；只更新已有条目的类型/标题，不重复登记。
     * 返回实际新增数与已存在数，调用方可据此给出准确提示。
     */
    fun addToLibrary(type: String, items: List<Pair<String, String>>): MediaLibraryAddResult =
        synchronized(lock) {
            val unique = LinkedHashMap<String, String>()
            for ((key, title) in items) {
                if (!unique.containsKey(key)) unique[key] = title
            }
            var added = 0
            var alreadyPresent = 0
            var changed = false
            for ((key, title) in unique) {
                val old = libraryItems[key]
                val now = old?.addedAt ?: System.currentTimeMillis()
                titles[key] = title
                if (old == null) {
                    libraryItems[key] = MediaItem(key, type, title, now)
                    added++
                    changed = true
                } else {
                    alreadyPresent++
                    if (old.type != type || old.title != title) {
                        libraryItems[key] = old.copy(type = type, title = title)
                        changed = true
                    }
                }
            }
            if (changed) {
                scheduleSaveLocked()
                bump()
            }
            MediaLibraryAddResult(added, alreadyPresent)
        }

    /** 把条目移出媒体库：同时从所有分组中移除。 */
    fun removeFromLibrary(key: String): Boolean = synchronized(lock) {
        var changed = libraryItems.remove(key) != null
        for (record in groups.values) {
            if (record.itemKeys.remove(key)) {
                record.itemAddedAt.remove(key)
                changed = true
            }
        }
        if (changed) {
            scheduleSaveLocked()
            bump()
        }
        changed
    }

    /**
     * 媒体库中指定类型与作用域的全部条目（含已分组与未分组）。
     * 兼容旧版 library.json：仅存在于分组中的条目也会被纳入。
     */
    fun libraryItems(type: String, scope: String = SCOPE_LOCAL): List<MediaItem> = synchronized(lock) {
        val merged = LinkedHashMap<String, MediaItem>()
        for (item in libraryItems.values) {
            if (item.type == type && keyScope(item.key) == scope) merged[item.key] = item
        }
        for (record in groups.values) {
            if (record.group.type != type || record.group.scope != scope) continue
            for (key in record.itemKeys) {
                if (keyScope(key) != scope || merged.containsKey(key)) continue
                merged[key] = MediaItem(
                    key = key,
                    type = type,
                    title = titles[key] ?: key.substringAfterLast('/'),
                    addedAt = record.itemAddedAt[key] ?: 0L,
                    favorite = libraryItems[key]?.favorite ?: false,
                    readOverride = libraryItems[key]?.readOverride
                )
            }
        }
        merged.values.sortedByDescending { it.addedAt }
    }

    /** 已加入媒体库但未加入任何分组的条目。 */
    fun ungroupedItems(type: String, scope: String = SCOPE_LOCAL): List<MediaItem> = synchronized(lock) {
        val grouped = HashSet<String>()
        for (record in groups.values) {
            if (record.group.type == type && record.group.scope == scope) grouped.addAll(record.itemKeys)
        }
        libraryItems(type, scope).filter { it.key !in grouped }
    }

    fun removeFromGroup(groupId: String, key: String): Boolean = synchronized(lock) {
        val record = groups[groupId] ?: return false
        val removed = record.itemKeys.remove(key)
        record.itemAddedAt.remove(key)
        if (removed) {
            scheduleSaveLocked()
            bump()
        }
        removed
    }

    fun groupItems(groupId: String): List<MediaItem> = synchronized(lock) {
        val record = groups[groupId] ?: return emptyList()
        record.itemKeys.map { key ->
            MediaItem(
                key = key,
                type = record.group.type,
                title = titles[key] ?: key.substringAfterLast('/'),
                addedAt = record.itemAddedAt[key] ?: 0L,
                favorite = libraryItems[key]?.favorite ?: false,
                readOverride = libraryItems[key]?.readOverride
            )
        }
    }

    /** 该条目在指定类型与作用域下已加入的分组 id。 */
    fun itemGroupIds(
        key: String,
        type: String,
        scope: String = keyScope(key)
    ): Set<String> = synchronized(lock) {
        groups.values
            .filter { it.group.type == type && it.group.scope == scope && it.itemKeys.contains(key) }
            .map { it.group.id }
            .toSet()
    }

    fun setItemGroups(
        type: String,
        key: String,
        title: String,
        groupIds: Set<String>,
        scope: String = keyScope(key)
    ) {
        synchronized(lock) {
            // 只要保存就视为已加入媒体库（不勾选任何分组时即为“仅加入媒体库、不分组”）
            registerLibraryItemLocked(type, key, title)
            for (record in groups.values) {
                if (record.group.type != type || record.group.scope != scope) continue
                val want = record.group.id in groupIds
                val has = record.itemKeys.contains(key)
                if (want && !has) {
                    record.itemKeys.add(key)
                    record.itemAddedAt[key] = System.currentTimeMillis()
                } else if (!want && has) {
                    record.itemKeys.remove(key)
                    record.itemAddedAt.remove(key)
                }
            }
            scheduleSaveLocked()
            bump()
        }
    }

    // ---- 进度 ----

    fun getProgress(key: String): MediaProgress? = synchronized(lock) { progress[key] }

    fun setProgress(key: String, type: String, title: String, value: Long, extra: String? = null, total: Long = 0) {
        synchronized(lock) {
            titles[key] = title
            // total<=0 时保留此前已知总量，避免旧调用方（未传总量）把总量清零
            val resolvedTotal = if (total > 0) total else (progress[key]?.total ?: 0L)
            progress[key] = MediaProgress(key, type, title, value, extra, System.currentTimeMillis(), resolvedTotal)
            scheduleSaveLocked()
            bump()
        }
    }

    /** 切换收藏标记（仅对已登记的媒体条目生效；未登记条目返回 false）。 */
    fun setFavorite(key: String, favorite: Boolean): Boolean = synchronized(lock) {
        val old = libraryItems[key] ?: return false
        if (old.favorite == favorite) return true
        libraryItems[key] = old.copy(favorite = favorite)
        scheduleSaveLocked()
        bump()
        true
    }

    /** 设置手动已读标记：true=已读完、false=未读、null=清除手动标记改按进度自动判定。 */
    fun setReadOverride(key: String, read: Boolean?): Boolean = synchronized(lock) {
        val old = libraryItems[key] ?: return false
        if (old.readOverride == read) return true
        libraryItems[key] = old.copy(readOverride = read)
        scheduleSaveLocked()
        bump()
        true
    }

    /** 批量移出媒体库（同时从所有分组移除），返回实际移除数。 */
    fun removeFromLibrary(keys: Collection<String>): Int = synchronized(lock) {
        var removed = 0
        var changed = false
        for (key in keys) {
            if (libraryItems.remove(key) != null) { removed++; changed = true }
            for (record in groups.values) {
                if (record.itemKeys.remove(key)) { record.itemAddedAt.remove(key); changed = true }
            }
        }
        if (changed) { scheduleSaveLocked(); bump() }
        removed
    }

    fun recent(
        type: String,
        limit: Int = 30,
        scope: String = SCOPE_LOCAL
    ): List<MediaProgress> = synchronized(lock) {
        progress.values
            .filter { it.type == type && keyScope(it.key) == scope }
            .sortedByDescending { it.updatedAt }
            .take(limit)
    }

    /** 指定类型与作用域下的全部进度记录（供继续观看/百分比展示批量关联）。 */
    fun progresses(
        type: String,
        scope: String = SCOPE_LOCAL
    ): List<MediaProgress> = synchronized(lock) {
        progress.values.filter { it.type == type && keyScope(it.key) == scope }
    }

    fun titleOf(key: String): String = synchronized(lock) { titles[key] ?: key.substringAfterLast('/') }

    /** 清除指定分类与作用域下的全部最近浏览记录（阅读/播放进度随之清空），返回清除条数。 */
    fun clearRecent(type: String, scope: String = SCOPE_LOCAL): Int = synchronized(lock) {
        val keys = progress.values
            .filter { it.type == type && keyScope(it.key) == scope }
            .map { it.key }
        if (keys.isEmpty()) return 0
        keys.forEach { progress.remove(it) }
        scheduleSaveLocked()
        bump()
        keys.size
    }

    // ---- 持久化 ----

    private fun bump() {
        _version.value = _version.value + 1
    }

    private fun load() {
        synchronized(lock) {
            groups.clear()
            libraryItems.clear()
            progress.clear()
            titles.clear()
            mainFileValid = false
            if (!::file.isInitialized) return
            if (parseFileLocked(file)) {
                mainFileValid = true
                return
            }
            // 主文件读取失败：尝试从上一份备份恢复
            val backup = File(file.parentFile, "library.json.bak")
            if (backup.exists() && parseFileLocked(backup)) {
                // 已从有效备份恢复：立即重建主文件，避免损坏主文件在下次保存时覆盖唯一的有效备份
                val corrupt = File(file.parentFile, "library.json.corrupt")
                runCatching {
                    corrupt.delete()
                    if (file.exists()) file.renameTo(corrupt)
                }
                writeJsonFile(buildJsonLocked())
                return
            }
            // 主文件损坏且没有可用备份：先保留损坏文件（便于排查），再从空库开始
            if (file.exists()) {
                val corrupt = File(file.parentFile, "library.json.corrupt")
                runCatching {
                    corrupt.delete()
                    file.renameTo(corrupt)
                }
            }
        }
    }

    /** 解析一个库文件到临时结构，全部成功后才替换内存数据；失败返回 false 且不动现有数据。 */
    private fun parseFileLocked(source: File): Boolean {
        if (!source.exists()) return false
        return try {
            val root = JSONObject(source.readText(Charsets.UTF_8))
            val newGroups = LinkedHashMap<String, GroupRecord>()
            val groupsArray = root.optJSONArray("groups") ?: JSONArray()
            for (i in 0 until groupsArray.length()) {
                val obj = groupsArray.getJSONObject(i)
                val group = MediaGroup(
                    obj.getString("id"), obj.getString("type"),
                    obj.getString("name"), obj.optLong("createdAt"),
                    obj.optString("scope", SCOPE_LOCAL).ifEmpty { SCOPE_LOCAL }
                )
                val record = GroupRecord(group)
                val items = obj.optJSONArray("items") ?: JSONArray()
                for (j in 0 until items.length()) {
                    val item = items.getJSONObject(j)
                    val key = item.getString("key")
                    record.itemKeys.add(key)
                    record.itemAddedAt[key] = item.optLong("addedAt")
                }
                newGroups[group.id] = record
            }
            val newLibraryItems = LinkedHashMap<String, MediaItem>()
            val itemsArray = root.optJSONArray("items") ?: JSONArray()
            for (i in 0 until itemsArray.length()) {
                val item = itemsArray.getJSONObject(i)
                val key = item.optString("key")
                val itemType = item.optString("type")
                if (key.isEmpty() || itemType.isEmpty()) continue
                newLibraryItems[key] = MediaItem(
                    key = key,
                    type = itemType,
                    title = item.optString("title").ifEmpty { key.substringAfterLast('/') },
                    addedAt = item.optLong("addedAt"),
                    favorite = item.optBoolean("favorite", false),
                    readOverride = if (item.isNull("read")) null else item.optBoolean("read")
                )
            }
            // 兼容旧版 library.json：把只存在于分组中的条目补登记为媒体库条目
            for (record in newGroups.values) {
                for (key in record.itemKeys) {
                    if (!newLibraryItems.containsKey(key)) {
                        newLibraryItems[key] = MediaItem(
                            key = key,
                            type = record.group.type,
                            title = key.substringAfterLast('/'),
                            addedAt = record.itemAddedAt[key] ?: 0L,
                            favorite = newLibraryItems[key]?.favorite ?: false,
                            readOverride = newLibraryItems[key]?.readOverride
                        )
                    }
                }
            }
            val newTitles = HashMap<String, String>()
            val titlesObj = root.optJSONObject("titles") ?: JSONObject()
            for (key in titlesObj.keys()) {
                newTitles[key] = titlesObj.getString(key)
            }
            val newProgress = LinkedHashMap<String, MediaProgress>()
            val progressObj = root.optJSONObject("progress") ?: JSONObject()
            for (key in progressObj.keys()) {
                val obj = progressObj.getJSONObject(key)
                newProgress[key] = MediaProgress(
                    key = key,
                    type = obj.getString("type"),
                    title = obj.optString("title"),
                    value = obj.optLong("value"),
                    extra = if (obj.isNull("extra")) null else obj.optString("extra"),
                    updatedAt = obj.optLong("updatedAt"),
                    total = obj.optLong("total", 0L)
                )
            }
            groups.clear(); groups.putAll(newGroups)
            libraryItems.clear(); libraryItems.putAll(newLibraryItems)
            titles.clear(); titles.putAll(newTitles)
            progress.clear(); progress.putAll(newProgress)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 在锁内把当前内存状态序列化为 JSON 字符串。 */
    private fun buildJsonLocked(): String {
        val root = JSONObject()
        val groupsArray = JSONArray()
        for (record in groups.values) {
            val obj = JSONObject()
            obj.put("id", record.group.id)
            obj.put("type", record.group.type)
            obj.put("name", record.group.name)
            obj.put("createdAt", record.group.createdAt)
            obj.put("scope", record.group.scope)
            val items = JSONArray()
            for (key in record.itemKeys) {
                items.put(JSONObject().put("key", key).put("addedAt", record.itemAddedAt[key] ?: 0L))
            }
            obj.put("items", items)
            groupsArray.put(obj)
        }
        root.put("groups", groupsArray)
        val itemsArray = JSONArray()
        for (item in libraryItems.values) {
            val obj = JSONObject().put("key", item.key).put("type", item.type)
                .put("title", item.title).put("addedAt", item.addedAt)
            // 仅在非默认值时写入：旧版本不识这些字段会自动忽略，新版本缺字段时按默认值读
            if (item.favorite) obj.put("favorite", true)
            item.readOverride?.let { obj.put("read", it) }
            itemsArray.put(obj)
        }
        root.put("items", itemsArray)
        val titlesObj = JSONObject()
        for ((key, title) in titles) titlesObj.put(key, title)
        root.put("titles", titlesObj)
        val progressObj = JSONObject()
        for ((key, p) in progress) {
            progressObj.put(
                key,
                JSONObject().put("type", p.type).put("title", p.title)
                    .put("value", p.value).put("extra", p.extra ?: JSONObject.NULL)
                    .put("updatedAt", p.updatedAt)
                    .put("total", p.total)
            )
        }
        root.put("progress", progressObj)
        return root.toString()
    }

    /** 标记数据已变更并调度后台写盘（调用方需持有 [lock]）。高频更新会合并为较少的落盘次数。 */
    private fun scheduleSaveLocked() {
        if (!::file.isInitialized) return
        synchronized(writerLock) {
            writeDirty = true
            if (writeScheduled) return
            writeScheduled = true
        }
        writerExecutor.execute {
            try {
                var retryDelay = 500L
                while (true) {
                    synchronized(writerLock) { writeDirty = false }
                    val json = synchronized(lock) { buildJsonLocked() }
                    val ok = writeJsonFile(json)
                    if (!ok) {
                        // 写盘失败（如存储空间不足）：保留待写标记并退避重试，直到成功或进程结束
                        synchronized(writerLock) { writeDirty = true }
                        try {
                            Thread.sleep(retryDelay)
                        } catch (e: InterruptedException) {
                            synchronized(writerLock) { writeScheduled = false }
                            return@execute
                        }
                        retryDelay = (retryDelay * 2).coerceAtMost(30_000L)
                        continue
                    }
                    retryDelay = 500L
                    val again = synchronized(writerLock) {
                        if (!writeDirty) writeScheduled = false
                        writeDirty
                    }
                    if (!again) return@execute
                }
            } catch (t: Throwable) {
                // 非预期异常（如序列化时的 Error/运行时异常）：保留待写标记，指数退避后重新调度；
                // 连续失败超过上限则停止自动重试（保留内存数据与 dirty 标记，等待用户下一次修改重新触发）
                val attempts: Int
                val delayMs: Long
                synchronized(writerLock) {
                    unexpectedWriterFailures++
                    attempts = unexpectedWriterFailures
                    delayMs = (500L shl (attempts - 1).coerceAtMost(6)).coerceAtMost(30_000L)
                    writeDirty = true
                    writeScheduled = false
                }
                android.util.Log.w(
                    "MediaLibrary",
                    "后台写盘异常（第 $attempts 次），退避 ${delayMs}ms 后重试",
                    t
                )
                if (attempts > MAX_UNEXPECTED_WRITER_FAILURES) {
                    android.util.Log.e("MediaLibrary", "后台写盘连续异常超过 $MAX_UNEXPECTED_WRITER_FAILURES 次，停止自动重试")
                    onWriteAborted()
                    return@execute
                }
                runCatching { Thread.sleep(delayMs) }
                scheduleSaveLocked()
            }
        }
    }

    /** 写盘失败时提示一次用户（同一失败周期内不重复打扰），成功后复位。 */
    private fun onWriteFailed() {
        if (saveFailureNotified) return
        saveFailureNotified = true
        val ctx = appContext ?: return
        mainHandler.post {
            runCatching {
                Toast.makeText(ctx, "媒体库保存失败，正在重试（请检查存储空间）", Toast.LENGTH_LONG).show()
            }
        }
    }

    /** 连续非预期异常超过上限、停止自动重试时提示用户一次。 */
    private fun onWriteAborted() {
        if (saveFailureNotified) return
        saveFailureNotified = true
        val ctx = appContext ?: return
        mainHandler.post {
            runCatching {
                Toast.makeText(ctx, "媒体库保存失败，请检查存储空间", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun onWriteSuccess() {
        saveFailureNotified = false
        synchronized(writerLock) { unexpectedWriterFailures = 0 }
    }

        /**
     * 把 JSON 原子写入主文件并维护 .bak，返回是否成功。
     * 只有当前主文件被确认可解析（[mainFileValid]）时才把它备份为 .bak，
     * 避免损坏的主文件覆盖唯一有效的备份。
     */
    private fun writeJsonFile(json: String): Boolean {
        if (!::file.isInitialized) return true
        try {
            val bytes = json.toByteArray(Charsets.UTF_8)
            val tmp = File(file.parentFile, "library.json.tmp")
            FileOutputStream(tmp).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            // 仅当主文件有效时更新备份：写临时文件后同目录 rename 原子替换 .bak
            val backup = File(file.parentFile, "library.json.bak")
            val mainExists = file.exists()
            if (mainExists && mainFileValid) {
                try {
                    val bakTmp = File(file.parentFile, "library.json.bak.tmp")
                    file.copyTo(bakTmp, overwrite = true)
                    if (!bakTmp.renameTo(backup)) {
                        // 退化路径（极少触发）：先删旧备份再改名，失败则丢弃临时文件保留旧备份
                        if (backup.delete() && bakTmp.renameTo(backup)) {
                            // ok
                        } else {
                            bakTmp.delete()
                        }
                    }
                } catch (e: Exception) {
                    // 备份失败不影响主写入
                }
            }
            // 同目录 rename 是原子替换；失败时退化为删除旧文件再改名（旧文件仍可从 .bak 恢复）
            if (tmp.renameTo(file)) {
                mainFileValid = true
                onWriteSuccess()
                return true
            }
            if (mainExists && file.delete() && tmp.renameTo(file)) {
                mainFileValid = true
                onWriteSuccess()
                return true
            }
            tmp.delete()
            if (!file.exists()) mainFileValid = false
            onWriteFailed()
            return false
        } catch (e: Exception) {
            // 写入失败：保留旧文件与备份，交给调用方退避重试
            onWriteFailed()
            return false
        }
    }

}

/** 按文件名与 MIME 判断可加入媒体库的分类（小说/漫画/视频）；非媒体文件返回 null。 */
fun mediaLibraryTypeOf(name: String, mime: String): String? =
    MediaFileClassifier.mediaLibraryTypeOf(name, mime)
