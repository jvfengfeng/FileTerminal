/*
 * 本地媒体库：小说 / 漫画 / 视频 共用的分组与阅读/播放进度（仅存于应用私有目录 library.json）。
 */

package me.zhanghai.android.files.library

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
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

/** 四类书签每条目计数快照（纯数字，无书签内容）。 */
data class BookmarkCountsByKey(
    val novel: Map<String, Int> = emptyMap(),
    val manga: Map<String, Int> = emptyMap(),
    val pdf: Map<String, Int> = emptyMap(),
    val video: Map<String, Int> = emptyMap()
)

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
    val readOverride: Boolean? = null,
    /** 用户标签（自由文本，已规范化：小写、去重、限长）；旧文件无此字段时为空。 */
    val tags: List<String> = emptyList(),
    /** 自定义封面文件名（相对 filesDir/library_covers/ 的文件名，无路径）；旧文件无此字段时为 null（用自动封面）。 */
    val customCover: String? = null,
    /** 累计阅读/观看时长（毫秒）；旧文件无此字段时为 0。 */
    val spentMs: Long = 0L,
    /** 用户评分 0~5，0=未评分；旧文件无此字段时为 0。 */
    val rating: Int = 0,
    /** 条目备注（≤200 字）；旧文件无此字段时为 ""。保险箱条目备注仅内存保留明文，落盘只写 noteEnc 密文。 */
    val note: String = "",
    /** 文件大小字节数（本地文件长度 / 保险箱节点明文大小）；未知时为 -1。旧文件无此字段时为 -1。
     *  仅存大小数字，不含标题等内容。 */
    val sizeBytes: Long = -1L,
    /** 最近打开时间戳（毫秒，与进度 updatedAt 同步刷新）；从未打开为 0，仅存数字。旧文件无此字段时为 0。 */
    val lastOpenedAt: Long = 0L
)

data class MediaProgress(
    val key: String,
    val type: String,
    val title: String,
    val value: Long,
    val extra: String?,
    val updatedAt: Long,
    /** 进度总量（小说=总章节、漫画=总页数、视频=总时长 ms）；旧记录/未知时为 0（百分比不可用）。 */
    val total: Long = 0,
    /** 累计阅读/观看时长（毫秒，冗余自条目 spentMs 便于最近列表直接展示）；旧记录为 0。 */
    val spentMs: Long = 0L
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
    const val TYPE_PDF = MediaTypes.TYPE_PDF
    /** 分组作用域：普通媒体库 / 保险箱媒体库（互相隔离，保险箱分组不会出现在普通媒体库里）。 */
    const val SCOPE_LOCAL = MediaTypes.SCOPE_LOCAL
    const val SCOPE_VAULT = MediaTypes.SCOPE_VAULT

    fun keyScope(key: String): String = MediaTypes.keyScope(key)

    /**
     * library.json 格式版本：
     * 1 = 历史格式（保险箱条目标题明文）；2 = 保险箱条目 title 加密写入 titleEnc
     *（主密钥不可用时只保留密文、绝不写明文；解锁后解密到内存供界面显示）。
     * 读取时两者都支持，写入时统一写 2；旧版程序读 v2 文件会忽略新字段、title 走默认回退（不崩）。
     */
    const val FORMAT_VERSION = 2
    private const val TITLE_ENC_FIELD = "titleEnc"
    private const val NOTE_ENC_FIELD = "noteEnc"
    private const val TAGS_ENC_FIELD = "tagsEnc"

    /** 保险箱条目在内存中保留「标题密文」（上锁时用，避免明文残留内存）。key -> Base64 密文。 */
    private val vaultTitleCipher = HashMap<String, String>()
    private fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    /**
     * 保险箱条目上锁时在内存中保留的占位标题（不含任何真实文件名信息）：
     * 界面在保险箱作用域下不会显示上锁条目，占位只用于内存状态不抛错。
     */
    private const val VAULT_LOCKED_TITLE = "保险箱文件"

    /** 当前内存标题是否可对外显示（保险箱条目须已解密）。 */
    private fun titleVisibleLocked(key: String): Boolean =
        !isVaultKey(key) || !vaultTitleCipher.containsKey(key)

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
    // 小说书签：key -> 书签列表（保险箱条目的摘录只在内存保留明文，落盘只写 excerptEnc 密文）
    private val bookmarks = LinkedHashMap<String, List<NovelBookmark>>()
    // 第209批：保险箱小说书签摘录+备注密文缓存（参照标题密文）。key -> (positionKey -> excerpt 或 noteEnc)。仅内存保留密文：上锁清明文留密文，下次落盘复用密文不丢数据，解锁经 open 回填。
    private val vaultBookmarkExcerptCipher = HashMap<String, HashMap<String, String>>()
    private val vaultBookmarkNoteCipher2 = HashMap<String, HashMap<String, String>>()
    // 漫画书签：只存页码/总页数/时间，无标题/摘录；保险箱条目上锁时内存清空（见 onVaultLocked），解锁时从磁盘恢复
    private val mangaBookmarks = LinkedHashMap<String, List<MangaBookmark>>()
    // 阅读日历按日累计（第61批）：key -> (yyyy-MM-dd -> 毫秒)。本地/保险箱按 key 隔离，落盘 library.json 可选 dailySpent 对象（旧文件无字段=空表）
    private val dailySpent = LinkedHashMap<String, MutableMap<String, Long>>()
    // 阅读周目标（第69批）：作用域 -> 分钟数；缺失即无目标。落盘 library.json 可选 weeklyGoalMinutes 对象。
    private val weeklyGoalMinutesByScope = HashMap<String, Int>()
    // PDF 书签：与漫画书签同策略，只含数字；保险箱条目上锁清内存、解锁重解析恢复
    private val pdfBookmarks = LinkedHashMap<String, List<PdfBookmark>>()
    // 视频时间点书签：与漫画/PDF 书签同策略，只含播放位置毫秒与创建时间；保险箱条目上锁清内存、解锁重解析恢复
    private val videoBookmarks = LinkedHashMap<String, List<VideoBookmark>>()
    // 条目备注的保险箱密文缓存（参照标题密文）：仅内存保留密文，上锁时条目明文清零、密文保留供落盘/解锁恢复
    private val vaultNoteCipher = HashMap<String, String>()
    // 第131批：保险箱条目标签密文缓存（旧口径 tags 明文落盘与标题/备注不一致，锁定态 library.json 可读出保险箱标签）。内存保留标签清单密文（逗号拼接整体密封），上锁清内存明文、解锁解密恢复；本地条目标签仍明文。
    private val vaultTagCipher = HashMap<String, String>()
    // 旧库保险箱条目明文标签迁移标记：仅记录「tags 明文待回写密文」的 key，解锁密封成功后清除（见 buildJsonLocked 的迁移分支）
    private val legacyVaultPlainTags = HashSet<String>()
    // 单漫画条目阅读偏好：key -> 偏好（模式/方向/适应方式）；未登记时阅读器回退全局 manga_prefs 默认
    private val mangaItemPrefs = HashMap<String, MangaItemPrefs>()
    // 视频最近观看（第71批）：key -> 最近观看记录；从 progress 派生展示，上限 30 条按更新时间裁剪
    private val recentWatched = LinkedHashMap<String, RecentWatchedEntry>()
    private val lock = Any()
    // 后台单线程写盘：合并高频更新，避免在 UI 线程做 JSON 序列化 + fsync
    private val writerLock = Any()
    private var writeScheduled = false
    private var writeDirty = false
    // 非预期异常（Throwable）的连续失败次数，用于指数退避与停止重试
    private var unexpectedWriterFailures = 0
    private const val MAX_UNEXPECTED_WRITER_FAILURES = 8
    const val MAX_SPENT_DELTA_MS = 60_000L
    const val MAX_SPENT_MS = 365L * 24 * 60 * 60 * 1000L
    @Volatile
    private var mainFileValid = false
    @Volatile
    private var saveFailureNotified = false
    private var appContext: Context? = null
    // 懒初始化：纯 JVM 单测（无 Robolectric）触碰本单例的纯逻辑方法时不应因 Looper Stub 失败；
    // 正式运行中首次写盘失败时才创建 Handler，语义不变。
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val writerExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "MediaLibraryWriter").apply { isDaemon = true }
    }
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun init(context: Context) {
        // 重 init 前先排空后台 writer，避免旧数据在 load() 后被写回覆盖
        flush()
        appContext = context.applicationContext
        file = File(appContext!!.filesDir, "library.json")
        // 清理异常退出遗留的写盘临时文件（此时后台 writer 尚未启动，不会删到正在写的文件）
        runCatching {
            File(appContext!!.filesDir, "library.json.tmp").delete()
            File(appContext!!.filesDir, "library.json.bak.tmp").delete()
        }
        load()
        // 第494批：启动自愈播放器续播孤儿键——键仅在 player_progress 里、媒体库三表（条目/进度/标题）皆无时
        // 视为已删条目残留（改名/删除未连带清理的历史存量），删之防永久残留且重进被旧位置拉回。
        // 仅处理形如 f: / v: 的条目键，设置键（双下划线前缀）逐值不动。
        runCatching {
            val prefs = playerPrefs()
            if (prefs != null) {
                val liveKeys494 = synchronized(lock) { LinkedHashSet<String>().apply { addAll(libraryItems.keys); addAll(progress.keys); addAll(titles.keys) } }
                val stale494 = prefs.all.keys.filter { k494 -> (k494.startsWith("f:") || k494.startsWith("v:")) && k494 !in liveKeys494 }
                if (stale494.isNotEmpty()) {
                    val ed494 = prefs.edit()
                    for (k494 in stale494) ed494.remove(k494)
                    ed494.apply()
                }
            }
        }
        // 第312批：启动清理 coversDir 孤儿封面文件——条目移出、恢复自动封面、改名迁移失败等路径
        // 在单条删除时清文件，但崩溃或旧命名批次可能留下不在存活集合内的文件；仅删不在
        // 当前 customCover 集合内的，存活条目封面逐值不动；.tmp 残留一并回收。
        runCatching {
            val dir = File(appContext!!.filesDir, "library_covers")
            val live = synchronized(lock) { libraryItems.values.mapNotNull { it.customCover?.substringAfterLast('/')?.takeIf { n -> n.isNotEmpty() } }.toSet() }
            dir.listFiles()?.forEach { f ->
                if (!f.isFile) return@forEach
                val orphan = f.name.endsWith(".tmp") || CoverFileNames.isOrphanCoverFileName(f.name, live)
                if (orphan) f.delete()
            }
            // 第487批：与孤儿文件清理对偶的记录侧自愈——封面文件缺失（备份恢复后记录指向不存在文件、
            // 外部清缓存删图等）时 customCoverFile 只回 null 走自动封面、悬空记录却永久留在库文件里反复携带；
            // 启动时逐条核对实存，缺失即清记录并落盘（存活封面逐值不动，锁定态只动文件名指针不涉内容）。
            synchronized(lock) {
                var healed487 = false
                for (healKey487 in libraryItems.keys.toList()) {
                    val healItem487 = libraryItems[healKey487] ?: continue
                    val healName487 = healItem487.customCover
                    if (healName487 != null && !File(dir, healName487.substringAfterLast('/')).isFile) {
                        libraryItems[healKey487] = healItem487.copy(customCover = null)
                        healed487 = true
                    }
                }
                if (healed487) { scheduleSaveLocked(); bump() }
            }
        }
    }

    /** 等待后台 writer 排空（可等待的 flush）：重 init/删数据目录前调用，避免旧数据被写回。超时返回 false。 */
    fun flush(timeoutMs: Long = 5000L): Boolean {
        val latch = java.util.concurrent.CountDownLatch(1)
        return try {
            writerExecutor.execute { latch.countDown() }
            latch.await(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (e: InterruptedException) { Thread.currentThread().interrupt(); false }
    }

    // ---- 自定义封面与时长 ----

    // 第494批：播放器自有续播存储文件（PlayerActivity.PlayerProgress）与媒体库进度双轨——
    // 此表以媒体库 key（f:绝对路径 / v:节点id）为键存各集续播位置，播放器读写。媒体库删除/清进度/迁移
    // 若不连带处理此表会出现：已清进度重进播放器仍被旧位置拉回（getProgress 已删但 prefs 尚在）、
    // 改名后旧键孤儿残留且新键无续播。以下助手统一处理三处联动。
    private const val PLAYER_PREFS_FILE = "player_progress"

    private fun playerPrefs() = appContext?.getSharedPreferences(PLAYER_PREFS_FILE, Context.MODE_PRIVATE)

    /** 删除播放器表里该 key 的续播键（无文件时静默）。 */
    private fun deletePlayerProgressKey(key: String) {
        runCatching { playerPrefs()?.edit()?.remove(key)?.apply() }
    }

    /** 迁移播放器表续播键：旧键值搬到新键并删除旧键；新键已有值时以新键为准只删旧键。 */
    private fun migratePlayerProgressKey(oldKey: String, newKey: String) {
        runCatching {
            val prefs = playerPrefs() ?: return
            if (!prefs.contains(oldKey)) return
            val v = prefs.getLong(oldKey, 0L)
            val ed = prefs.edit()
            if (!prefs.contains(newKey)) ed.putLong(newKey, v)
            ed.remove(oldKey).apply()
        }
    }

    /** 封面目录：filesDir/library_covers/（自定义封面以文件落盘，保险箱条目加密）。 */
    fun coversDir(): File? = appContext?.let { File(it.filesDir, "library_covers").apply { if (!exists()) mkdirs() } }

    fun coverFileName(key: String): String = CoverFileNames.coverFileName(key)

    // 第215批：删除该键自定义封面文件（当前名 + 记录内旧名），防第215批改名后旧图残留
    private fun deleteCoverFilesLocked(key: String) {
        runCatching {
            val dir = coversDir() ?: return
            File(dir, coverFileName(key)).delete()
            libraryItems[key]?.customCover?.let { File(dir, it.substringAfterLast('/')).delete() }
        }
    }

    /**
     * 设置/清除自定义封面：[bytes] 为 null 表示清除（恢复自动封面）；非 null 时落盘
     * （本地明文 jpeg，保险箱加密）。调用方负责在 IO 线程调用；失败返回 false 且不改记录。
     */
    fun setCustomCover(key: String, bytes: ByteArray?): Boolean {
        val dir = coversDir() ?: return false
        val name = coverFileName(key)
        val target = File(dir, name)
        if (bytes == null) {
            runCatching { target.delete() }
            // 第215批：清除时一并删记录内旧文件名文件（改名后新旧名不一致防残留）
            val oldName = synchronized(lock) { libraryItems[key]?.customCover }
            if (oldName != null) runCatching { File(dir, oldName.substringAfterLast('/')).delete() }
            return synchronized(lock) {
                val old = libraryItems[key] ?: return false
                if (old.customCover == null) return true
                libraryItems[key] = old.copy(customCover = null)
                scheduleSaveLocked(); bump(); true
            }
        }
        // 第132批：写入前校验可解码，拒绝零字节/损坏图落盘后永久空白（对话框已 bounds 校验，此为双保险）
        if (!isDecodableImage(bytes)) return false
        val tmp = File(dir, name + ".tmp")
        try {
            if (isVaultKey(key)) {
                val sealed = VaultMetadataCiphers.sealChunk(bytes, 0, bytes.size) ?: return false
                FileOutputStream(tmp).use { out -> out.write(sealed); out.flush(); out.fd.sync() }
            } else {
                FileOutputStream(tmp).use { out -> out.write(bytes); out.flush(); out.fd.sync() }
            }
            if (!tmp.renameTo(target)) { tmp.delete(); return false }
        } catch (e: Exception) { runCatching { tmp.delete() }; return false }
        val previousName = synchronized(lock) { libraryItems[key]?.customCover }
        val saved = synchronized(lock) {
            val old = libraryItems[key] ?: run { target.delete(); return false }
            if (old.customCover == name) return true
            libraryItems[key] = old.copy(customCover = name)
            scheduleSaveLocked(); bump(); true
        }
        // 第215批：换图成功后删旧文件名文件（新旧名不同时防旧图孤儿残留）
        if (saved && previousName != null && previousName != name) runCatching { File(dir, previousName.substringAfterLast('/')).delete() }
        return saved
    }

    /** 第132批：自定义封面字节可解码校验（bounds-first 只读头，损坏/零字节回 false）。 */
    fun isDecodableImage(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        return try {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            o.outWidth > 0 && o.outHeight > 0
        } catch (e: Exception) { false }
    }

    fun customCoverFile(key: String): File? {
        val name = synchronized(lock) { libraryItems[key]?.customCover } ?: return null
        val dir = coversDir() ?: return null
        val f = File(dir, name.substringAfterLast('/'))
        return if (f.exists()) f else null
    }

    /** 累计时长：查看器前台/播放时调用（已做下限与单次上限保护）。 */
    fun addSpentMs(key: String, deltaMs: Long): Long = synchronized(lock) {
        val clamped = deltaMs.coerceIn(0L, MAX_SPENT_DELTA_MS)
        if (clamped <= 0L) return (libraryItems[key]?.spentMs ?: 0L)
        val old = libraryItems[key]
        val newTotal = ((old?.spentMs ?: 0L) + clamped).coerceAtMost(MAX_SPENT_MS)
        // 阅读日历按日累计（第164批）：增量视为紧接记账时刻之前发生，按本地自然日拆分跨天部分，
        // 避免10秒批记账在午夜后把前一天最后时段的时长全记次日；总量口径与整批记今天时一致。
        val perKey = dailySpent.getOrPut(key) { LinkedHashMap() }
        // accumulate 返回只读 Map 视图口径，逐日累加须在可变副本上进行再写回原表。
        var dayMap: MutableMap<String, Long> = LinkedHashMap(perKey)
        for ((epochDay, partMs) in SpentDaySplit.splitByDay(System.currentTimeMillis(), clamped)) {
            val nextDay = ReadingCalendar.accumulate(dayMap, ReadingCalendar.dayKeyOf(epochDay), partMs)
            dayMap = LinkedHashMap(nextDay)
        }
        perKey.clear(); perKey.putAll(dayMap)
        if (old != null) libraryItems[key] = old.copy(spentMs = newTotal)
        progress[key]?.let { progress[key] = it.copy(spentMs = newTotal) }
        scheduleSaveLocked(); bump()
        newTotal
    }

    fun spentMsOf(key: String): Long = synchronized(lock) { libraryItems[key]?.spentMs ?: 0L }

    /** 阅读日历按日累计快照（仅数字，不含标题）：key 留空取全部按日汇总，key 非空取该条目；调用方按作用域过滤。 */
    fun dailySpentSnapshot(key: String? = null): Map<String, Long> = synchronized(lock) {
        if (key != null) return ReadingCalendar.normalize(dailySpent[key])
        val merged = LinkedHashMap<String, Long>()
        for (inner in dailySpent.values) for ((dk, v) in ReadingCalendar.normalize(inner)) merged[dk] = ((merged[dk] ?: 0L) + v).coerceAtMost(ReadingCalendar.MAX_DAY_MS)
        return merged
    }

    /** 按作用域取阅读日历汇总（数字口径，保险箱条目上锁时界面已门控；本地界面只见本地 key 汇总）。 */
    fun weeklyGoalMinutes(scope: String): Int = synchronized(lock) {
        ReadingWeekGoal.normalizeGoalMinutes(weeklyGoalMinutesByScope[scope] ?: 0)
    }

    fun setWeeklyGoalMinutes(scope: String, minutes: Int) {
        synchronized(lock) {
            val normalized = ReadingWeekGoal.normalizeGoalMinutes(minutes)
            if (normalized <= 0) weeklyGoalMinutesByScope.remove(scope) else weeklyGoalMinutesByScope[scope] = normalized
            scheduleSaveLocked(); bump()
        }
    }

    fun dailySpentForScope(scope: String): Map<String, Long> = synchronized(lock) {
        val merged = LinkedHashMap<String, Long>()
        for ((k, inner) in dailySpent) {
            if (keyScope(k) != scope) continue
            for ((dk, v) in ReadingCalendar.normalize(inner)) merged[dk] = ((merged[dk] ?: 0L) + v).coerceAtMost(ReadingCalendar.MAX_DAY_MS)
        }
        return merged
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
        val existingNames = groups.values.filter { it.group.type == type && it.group.scope == scope }.map { it.group.name }
        val validation = GroupNameValidation.validate(rawName, existingNames)
        val name = validation.normalizedName
        if (validation.status != GroupNameValidation.Status.OK || name.isEmpty()) return null
        val group = MediaGroup(
            UUID.randomUUID().toString(), type, name, System.currentTimeMillis(), scope
        )
        groups[group.id] = GroupRecord(group)
        scheduleSaveLocked()
        bump()
        group
    }

    fun renameGroup(groupId: String, rawName: String): Boolean = synchronized(lock) {
        val record = groups[groupId] ?: return false
        // 校验纯逻辑见 GroupNameValidation：trim 后非空、同类型同作用域内不与异组重名（排除自身，允许原名/仅改大小写）。
        // 只改分组记录的 name 字段（分组名按 id 索引，条目分组关系不变，保险箱条目标题等内容不触及）。
        val others = groups.values.filter { it.group.id != groupId && it.group.type == record.group.type && it.group.scope == record.group.scope }.map { it.group.name }
        val validation = GroupNameValidation.validate(rawName, others)
        val name = validation.normalizedName
        if (validation.status != GroupNameValidation.Status.OK || name.isEmpty()) return false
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
        // 第491批：作用域守卫——目标分组作用域与条目 key 前缀作用域必须一致（与 setItemGroups 按 scope 参数同口径）；
        // 此前可把保险箱 key 登记进本地分组（或反之），libraryItems 按 key 前缀过滤、分组页却按分组过滤，两侧计数长期不一致。
        if (keyScope(key) != record.group.scope) return false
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
        // 第491批：与单条 addToGroup 同作用域守卫过滤越界 key（越界条目不入组、不登记、也不误移出组内已有成员的登记）；
        // 混合作用域列表仅保留同作用域成员。整批替换语义下已有越界成员（旧数据）亦应一并剔除。
        val wanted = LinkedHashMap<String, String>()
        for ((key, title) in items) { if (keyScope(key) == record.group.scope) wanted[key] = title }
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

    /**
     * 保险箱条目标题写入内存：主密钥可用时顺带刷新密文缓存（供上锁保留、后续落盘复用）；
     * 主密钥不可用时不保存明文标题，只保留既有密文（没有密文则条目以占位标题登记）。
     */
    private fun rememberTitleLocked(key: String, title: String) {
        if (isVaultKey(key)) {
            if (VaultMetadataCiphers.isUnlocked()) {
                VaultMetadataCiphers.seal(title)?.let { vaultTitleCipher[key] = it }
                titles[key] = title
            }
            // 未解锁：不把标题放入 titles 明文表；已有密文保持不变
        } else {
            titles[key] = title
        }
    }

    /** 解析条目文件大小（仅数字）：本地取 File.length，保险箱仅在解锁时取节点 size。
     *  保险箱未解锁或节点缺失时返回 UNKNOWN，不读取标题等内容。 */
    private fun resolveSizeBytesLocked(key: String): Long {
        if (key.startsWith("v:")) {
            if (!VaultMetadataCiphers.isUnlocked()) return MediaSize.UNKNOWN
            val node = runCatching { ContentStores.vault?.findNode(key.removePrefix("v:")) }.getOrNull() ?: return MediaSize.UNKNOWN
            return MediaSize.normalize(node.size.toLong())
        }
        val path = key.removePrefix("f:")
        return try {
            val f = File(path)
            if (f.exists()) MediaSize.normalize(f.length()) else MediaSize.UNKNOWN
        } catch (e: Exception) {
            MediaSize.UNKNOWN
        }
    }

    /** 保险箱条目内存标题口径：未解锁时只放占位（明文不入内存），解锁时用真实标题。第325批：批量加入须与单条登记同口径，不得直写明文标题。 */
    private fun memTitleForLocked(key: String, title: String): String =
        if (isVaultKey(key) && !VaultMetadataCiphers.isUnlocked()) VAULT_LOCKED_TITLE else title

    /** 登记到“媒体库条目”（可由分组、最近或其他入口调用，调用方负责保存与 bump）。 */
    private fun registerLibraryItemLocked(type: String, key: String, title: String) {
        rememberTitleLocked(key, title)
        // 保险箱且未解锁时内存标题用占位（明文不入内存），解锁后 onVaultUnlocked 会回填真实标题
        val memTitle = memTitleForLocked(key, title)
        val old = libraryItems[key]
        val sizeBytes = if (old != null && old.sizeBytes >= 0L) old.sizeBytes else resolveSizeBytesLocked(key)
        libraryItems[key] = if (old == null) {
            MediaItem(key, type, memTitle, System.currentTimeMillis(), sizeBytes = sizeBytes)
        } else {
            old.copy(type = type, title = memTitle, sizeBytes = sizeBytes)
        }
    }

    /**
     * 直接把条目加入媒体库（不加入任何分组）。重复调用只更新标题/类型，不重复添加。
     * 保存失败由后台 writer 重试，内存中立即可见。
     */
    fun addToLibrary(type: String, key: String, title: String): Boolean = synchronized(lock) {
        val old = libraryItems[key]
        registerLibraryItemLocked(type, key, title)
        val cur = libraryItems[key]
        if (old == null || cur == null || cur.type != old.type || cur.title != old.title || cur.sizeBytes != old.sizeBytes) {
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
                // 第325批：与单条登记同口径走 registerLibraryItemLocked——保险箱未解锁时内存只放占位标题
                // （明文不入内存、后续落盘不写明文），且首次登记时解析大小（本地取文件长、保险箱解锁时取节点 size）；
                // 已有条目保留收藏/标签/进度关联字段，仅更新类型、内存标题与大小。
                registerLibraryItemLocked(type, key, title)
                val cur = libraryItems[key]
                if (old == null) {
                    added++
                    changed = true
                } else {
                    alreadyPresent++
                    if (cur == null || cur.type != old.type || cur.title != old.title || cur.sizeBytes != old.sizeBytes) {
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

    /** 把条目移出媒体库：同时从所有分组中移除，并清理该 key 的进度/标题/视频书签（与批量版 removeFromLibrary(keys) 同口径，避免单条移出后继续观看专区残留孤儿进度）。 */
    fun removeFromLibrary(key: String): Boolean = synchronized(lock) {
        val dailyRemoved = dailySpent.remove(key) != null
        val novelBmRemoved = bookmarks.remove(key) != null
        val bookmarkRemoved = novelBmRemoved || mangaBookmarks.remove(key) != null || pdfBookmarks.remove(key) != null || videoBookmarks.remove(key) != null
        // 第494批：移出媒体库连删播放器表续播键（条目删除无幽灵，与 purge 同口径）
        deletePlayerProgressKey(key)
        vaultTitleCipher.remove(key); vaultNoteCipher.remove(key); vaultTagCipher.remove(key); legacyVaultPlainTags.remove(key); mangaItemPrefs.remove(key); recentWatched.remove(key)
        vaultBookmarkExcerptCipher.remove(key); vaultBookmarkNoteCipher2.remove(key)
        val progressRemoved = progress.remove(key) != null
        val titleRemoved = titles.remove(key) != null
        deleteCoverFilesLocked(key)
        var changed = libraryItems.remove(key) != null || progressRemoved || titleRemoved || bookmarkRemoved || dailyRemoved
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

    /** 规范化标签：小写、trim、去重、单标签 ≤24 字符、最多 8 个（纯逻辑，单测覆盖）。 */
    // 第217批：与批量标签同口径，委托 BatchTags.normalizeAll（8个/24字符/全角空白兼容），避免单条24新口径与批量旧口径双标
    fun normalizeTags(raw: Collection<String>): List<String> = BatchTags.normalizeAll(raw)

    // 第131批：保险箱条目标签变更后刷新密文缓存（空=删密文；主密钥不可用时 seal 为空则保留旧密文、落盘沿用，解锁后回写刷新）
    private fun refreshVaultTagCipherLocked(key: String, tags: List<String>) {
        if (tags.isEmpty()) { vaultTagCipher.remove(key); legacyVaultPlainTags.remove(key); return }
        VaultMetadataCiphers.seal(tags.joinToString(","))?.let { vaultTagCipher[key] = it; legacyVaultPlainTags.remove(key) }
    }

    /** 批量收藏/取消收藏（只作用于已登记条目），返回实际变更数。 */
    fun setFavorite(keys: Collection<String>, favorite: Boolean): Int = synchronized(lock) {
        var changed = 0
        for (key in keys) {
            val old = libraryItems[key] ?: continue
            if (old.favorite != favorite) { libraryItems[key] = old.copy(favorite = favorite); changed++ }
        }
        if (changed > 0) { scheduleSaveLocked(); bump() }
        changed
    }

    /** 批量评分：对已登记条目统一设置评分（已钳制 0~5，0=清除），单批一次落盘；未登记条目跳过，返回实际变更数。
     *  保险箱条目仅改评分数字，不涉及标题/备注等明文。 */
    fun setRatingForKeys(keys: Collection<String>, rating: Int): Int = synchronized(lock) {
        val target = BatchRating.clamp(rating)
        var changed = 0
        for (key in keys) {
            val old = libraryItems[key] ?: continue
            if (old.rating == target) continue
            libraryItems[key] = old.copy(rating = target); changed++
        }
        if (changed > 0) { scheduleSaveLocked(); bump() }
        changed
    }

    /** 批量设置手动已读标记（true/false/null），返回实际变更数。 */
    fun setReadOverride(keys: Collection<String>, read: Boolean?): Int = synchronized(lock) {
        var changed = 0
        for (key in keys) {
            val old = libraryItems[key] ?: continue
            if (old.readOverride != read) { libraryItems[key] = old.copy(readOverride = read); changed++ }
        }
        if (changed > 0) { scheduleSaveLocked(); bump() }
        changed
    }

    /** 批量添加标签（并集；规范化/上限见 BatchTags）。返回实际变更条目数。第131批：保险箱条目同步刷新标签密文缓存（落盘不写明文）。 */
    fun addTagsToItems(keys: Collection<String>, tags: Collection<String>): Int = synchronized(lock) {
        var changed = 0
        // 第289批：入参去重收口，重复 key 不重复计入变更（纯逻辑见 BatchClearProgress.uniqueKeys）
        for (key in BatchClearProgress.uniqueKeys(keys)) {
            val old = libraryItems[key] ?: continue
            val next = BatchTags.added(old.tags, tags)
            if (old.tags != next) { libraryItems[key] = old.copy(tags = next); changed++; if (isVaultKey(key)) refreshVaultTagCipherLocked(key, next) }
        }
        if (changed > 0) { scheduleSaveLocked(); bump() }
        changed
    }

    /** 批量移除标签（差集）。返回实际变更条目数。第131批：保险箱条目同步刷新/清除标签密文缓存。 */
    fun removeTagsFromItems(keys: Collection<String>, tags: Collection<String>): Int = synchronized(lock) {
        var changed = 0
        for (key in BatchClearProgress.uniqueKeys(keys)) {
            val old = libraryItems[key] ?: continue
            val next = BatchTags.removed(old.tags, tags)
            if (old.tags != next) { libraryItems[key] = old.copy(tags = next); changed++; if (isVaultKey(key)) refreshVaultTagCipherLocked(key, next) }
        }
        if (changed > 0) { scheduleSaveLocked(); bump() }
        changed
    }

    /** 批量设置标签（覆盖式）。第131批：保险箱条目同步刷新/清除标签密文缓存。 */
    fun setTags(keys: Collection<String>, tags: Collection<String>): Int = synchronized(lock) {
        val normalized = normalizeTags(tags)
        var changed = 0
        for (key in BatchClearProgress.uniqueKeys(keys)) {
            val old = libraryItems[key] ?: continue
            if (old.tags != normalized) { libraryItems[key] = old.copy(tags = normalized); changed++; if (isVaultKey(key)) refreshVaultTagCipherLocked(key, normalized) }
        }
        if (changed > 0) { scheduleSaveLocked(); bump() }
        changed
    }

    /** 批量加入分组（含已加入的幂等）。返回真正新增到该分组的条目数。 */
    fun addToGroup(groupId: String, keys: Collection<String>): Int = synchronized(lock) {
        val record = groups[groupId] ?: return 0
        var added = 0
        var nowDirty = false
        // 第289批：批量入组先去重，重复 key 不重复计入新增（幂等口径不变）
        for (key in BatchClearProgress.uniqueKeys(keys)) {
            // 第491批：与单条 addToGroup 同作用域守卫——越界 key 跳过不计数、不登记（组内计数与列表页口径恒一致）
            if (keyScope(key) != record.group.scope) continue
            val title = if (isVaultKey(key) && !VaultMetadataCiphers.isUnlocked()) "" else (libraryItems[key]?.title ?: titles[key] ?: key.substringAfterLast('/'))
            registerLibraryItemLocked(record.group.type, key, title)
            if (!record.itemKeys.contains(key)) {
                record.itemKeys.add(key)
                record.itemAddedAt[key] = System.currentTimeMillis()
                added++
            }
            nowDirty = true
        }
        if (nowDirty) { scheduleSaveLocked(); bump() }
        added
    }

    /** 批量从分组移出（条目仍保留在媒体库）。返回实际移除数。 */
    fun removeFromGroup(groupId: String, keys: Collection<String>): Int = synchronized(lock) {
        val record = groups[groupId] ?: return 0
        var removed = 0
        for (key in BatchClearProgress.uniqueKeys(keys)) {
            if (record.itemKeys.remove(key)) { record.itemAddedAt.remove(key); removed++ }
        }
        if (removed > 0) { scheduleSaveLocked(); bump() }
        removed
    }

    /**
     * 重命名条目显示名（不改源文件）：本地写入 titles 明文；保险箱条目仅解锁时经主密钥加密
     * （rememberTitleLocked 同步刷新 vaultTitleCipher）后落盘 titleEnc，未解锁拒绝改名。
     * 校验见 DisplayNameValidation；未登记条目不可改，成功后同步 libraryItems 与最近记录标题。
     */
    fun renameDisplayName(key: String, rawName: String?): Boolean = synchronized(lock) {
        val old = libraryItems[key]
        val prog = progress[key]
        if (old == null && prog == null && !titles.containsKey(key)) return false
        val vault = isVaultKey(key)
        if (!DisplayNameValidation.canRename(entryExists = true, isVaultKey = vault, vaultUnlocked = VaultMetadataCiphers.isUnlocked(), rawName = rawName)) return false
        val name = DisplayNameValidation.normalize(rawName)
        rememberTitleLocked(key, name)
        if (old != null) libraryItems[key] = old.copy(title = name)
        if (prog != null) progress[key] = prog.copy(title = name)
        scheduleSaveLocked()
        bump()
        true
    }

    /**
     * 本地文件改名/移动后，把媒体库中该条目的 f: key 从旧绝对路径迁移到新绝对路径（第 56 批）。
     * 迁移范围：libraryItems 与条目内 key、分组 itemKeys/itemAddedAt、progress、titles、
     * 四类书签、mangaItemPrefs 与自定义封面文件（文件名随 key 改名）。
     * 标题口径：仅当登记标题与旧文件名相同（即标题由文件名派生）时才同步为新文件名；用户手动改过的标题保留。新 key 已存在则不迁移并返回 false；源 key 不存在时静默返回 false（单文件重命名对未入库文件无影响）。
     */
    fun migrateLocalKey(oldAbsPath: String, newAbsPath: String): Boolean {
        if (oldAbsPath == newAbsPath) return false
        // 第496批：仅大小写改名在大小写不敏感卷上为同一文件——旧新键仅大小写不同时允许迁移记录跟随新键大小写，
        // 不再因新键（大小写变体）被判已存在而整表拒绝；targetTaken 判定下方对仅大小写情形豁免新键自身。
        val onlyCaseChange496 = oldAbsPath.lowercase(java.util.Locale.ROOT) == newAbsPath.lowercase(java.util.Locale.ROOT)
        val oldKey = "f:$oldAbsPath"
        val newKey = "f:$newAbsPath"
        // 先在锁内取出旧自定义封面文件名，稍后（锁外）按新 key 改名封面文件，避免在锁内做 IO 太久。
        var oldCover: String? = null
        val migrated = synchronized(lock) {
            val hasEntry = libraryItems.containsKey(oldKey) || progress.containsKey(oldKey) ||
                titles.containsKey(oldKey) || bookmarks.containsKey(oldKey) || mangaBookmarks.containsKey(oldKey) ||
                pdfBookmarks.containsKey(oldKey) || videoBookmarks.containsKey(oldKey) || mangaItemPrefs.containsKey(oldKey) ||
                dailySpent.containsKey(oldKey) || recentWatched.containsKey(oldKey) ||
                groups.values.any { oldKey in it.itemKeys }
            if (!hasEntry) return false
            val targetTaken = libraryItems.containsKey(newKey) || progress.containsKey(newKey) ||
                titles.containsKey(newKey) || bookmarks.containsKey(newKey) || mangaBookmarks.containsKey(newKey) ||
                pdfBookmarks.containsKey(newKey) || videoBookmarks.containsKey(newKey) || mangaItemPrefs.containsKey(newKey) ||
                dailySpent.containsKey(newKey) || recentWatched.containsKey(newKey) ||
                groups.values.any { newKey in it.itemKeys }
            // 第496批：仅大小写改名时新键（大小写变体）若仅与旧键在大小写上重合，targetTaken 的精确键命中
            // 只可能来自另一真实条目（旧键精确键已在 hasEntry 确认存在且新键不同串），故拒绝口径不变；
            // onlyCaseChange496 仅作记录口径标记，精确键不存在即走到下方迁移跟随新大小写。
            if (targetTaken) return false
            // 第496批：仅大小写改名（onlyCaseChange496）走到此说明新键精确不存在（大小写变体非同一表键），
            // 按精确键迁移即跟随新大小写，retitle 亦同步新文件名；大小写敏感卷上以两键并存过场不丢登记。
            val oldFileName = java.io.File(oldAbsPath).name
            val newFileName = java.io.File(newAbsPath).name
            fun retitle(title: String): String = if (title == oldFileName) newFileName else title
            recentWatched.remove(oldKey)?.let { w -> recentWatched[newKey] = w.copy(key = newKey, title = retitle(w.title)) }
            EntryRemovalCleanup.migrateDailySpent(dailySpent, oldKey, newKey).let { returned -> dailySpent.clear(); for ((k, inner) in returned) dailySpent[k] = inner.toMutableMap() }
            libraryItems.remove(oldKey)?.let { item ->
                oldCover = item.customCover
                // 第487批：迁移时保留旧名仅供锁外文件改名取源；记录同步改写为新键派生名，
                // 否则记录仍指向已改名的旧文件名，customCoverFile 恒缺失回退自动封面，封面永久失效。
                val migratedCover487 = if (item.customCover != null) coverFileName(newKey) else null
                libraryItems[newKey] = item.copy(key = newKey, title = retitle(item.title), customCover = migratedCover487)
            }
            progress.remove(oldKey)?.let { prog -> progress[newKey] = prog.copy(key = newKey, title = retitle(prog.title)) }
            titles.remove(oldKey)?.let { title -> titles[newKey] = retitle(title) }
            bookmarks.remove(oldKey)?.let { bookmarks[newKey] = it }
            vaultBookmarkExcerptCipher.remove(oldKey)?.let { vaultBookmarkExcerptCipher[newKey] = it }
            vaultBookmarkNoteCipher2.remove(oldKey)?.let { vaultBookmarkNoteCipher2[newKey] = it }
            mangaBookmarks.remove(oldKey)?.let { mangaBookmarks[newKey] = it }
            pdfBookmarks.remove(oldKey)?.let { pdfBookmarks[newKey] = it }
            videoBookmarks.remove(oldKey)?.let { videoBookmarks[newKey] = it }
            mangaItemPrefs.remove(oldKey)?.let { mangaItemPrefs[newKey] = it }
            var changed = true
            for (record in groups.values) {
                val idx = record.itemKeys.indexOf(oldKey)
                if (idx >= 0) record.itemKeys[idx] = newKey
                record.itemAddedAt.remove(oldKey)?.let { record.itemAddedAt[newKey] = it }
            }
            // 第496批：onlyCaseChange496 为真时新旧键仅大小写不同，迁移后新键即最新大小写记录（见上方标记）
            if (onlyCaseChange496) Unit
            scheduleSaveLocked(); bump()
            changed
        }
        if (migrated) {
            // 第494批：改名迁移同步播放器表续播键（媒体库进度已跟随新 key，此表不跟随则续播丢失且旧键成孤儿）
            migratePlayerProgressKey(oldKey, newKey)
            // 自定义封面文件改名（coverFileName 由 key 派生）；旧封面名缺失时按旧 key 派生兜底尝试。
            runCatching {
                val dir = coversDir()
                if (dir != null) {
                    val from = File(dir, oldCover ?: coverFileName(oldKey))
                    if (!from.exists()) {
                        val alt = File(dir, coverFileName(oldKey))
                        if (alt.exists()) alt.renameTo(File(dir, coverFileName(newKey)))
                    } else {
                        from.renameTo(File(dir, coverFileName(newKey)))
                    }
                }
            }
        }
        return migrated
    }

    /** 当前内存中的标题（保险箱上锁时返回占位标题，不泄露真实文件名）。 */
    fun displayTitle(key: String, fallback: String): String = synchronized(lock) {
        val t = titles[key]
        // 第 161 批：上锁（有密文）时一律占位，不回退到 libraryItems 明文标题；
        // 无密文的保险箱条目内存标题本就是占位或存量明文经本守卫收口后的结果。
        when {
            t != null && titleVisibleLocked(key) -> t
            isVaultKey(key) && vaultTitleCipher.containsKey(key) -> VAULT_LOCKED_TITLE
            else -> libraryItems[key]?.title ?: fallback
        }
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
                    readOverride = libraryItems[key]?.readOverride,
                    tags = libraryItems[key]?.tags ?: emptyList(),
                    customCover = libraryItems[key]?.customCover,
                    spentMs = libraryItems[key]?.spentMs ?: 0L,
                    rating = libraryItems[key]?.rating ?: 0,
                    note = libraryItems[key]?.note ?: ""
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
        // 第 108 批：按 key 去重（保持首次出现顺序），损坏/重复导入使 itemKeys 含重复 key 时
        // 分组页 Lazy items(key="i:"+key) 不因重复 key 闪退、统计不双计。源头写入路径本就防重，此为读侧兜底。
        GroupItemKeys.deduped(record.itemKeys).map { key ->
            MediaItem(
                key = key,
                type = record.group.type,
                title = titles[key] ?: key.substringAfterLast('/'),
                addedAt = record.itemAddedAt[key] ?: 0L,
                favorite = libraryItems[key]?.favorite ?: false,
                readOverride = libraryItems[key]?.readOverride,
                tags = libraryItems[key]?.tags ?: emptyList(),
                customCover = libraryItems[key]?.customCover,
                spentMs = libraryItems[key]?.spentMs ?: 0L,
                rating = libraryItems[key]?.rating ?: 0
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
            // 第491批：作用域守卫——条目 key 前缀作用域与方法 scope 参数不一致时拒绝（不登记、不改任何分组）；
            // 此前越界调用会把保险箱条目登记进本地分组候选集，两侧计数与未分组集长期不一致。
            if (keyScope(key) != scope) return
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

    /** 只清除单条进度记录（「继续观看/阅读」卡片的“移除记录”）；不移出媒体库、不删文件、不影响分组与书签。 */
    fun clearProgress(key: String): Boolean = synchronized(lock) {
        if (!ProgressRemovalLogic.contains(progress, key)) return false
        // 第494批：清媒体库进度同删播放器表续播键，否则重进播放器仍被旧位置拉回（双轨不一致）。
        deletePlayerProgressKey(key)
        val next = ProgressRemovalLogic.removed(progress, key)
        progress.clear(); progress.putAll(next)
        // 第485批：清进度同删派生最近观看记录，否则专区残留已清条目且重播/恢复口径打架（removeRecentWatched 删进度同理）
        recentWatched.remove(key)
        // 第216批：清除进度同步回滚条目累计时长为0，保持条目累计与进度累计同源（日历按日累计不回滚，已发生时间不可抹）
        libraryItems[key]?.let { libraryItems[key] = it.copy(spentMs = MediaLibraryQuery.spentAfterProgressClear()) }
        scheduleSaveLocked()
        bump()
        true
    }

    /** 批量清除进度：移除已选条目的进度记录回到未开始，单批一次落盘；无进度条目不计数。
     *  不删条目本身，不动收藏/标签/评分/备注；保险箱条目只清进度数值。返回实际清除数。 */
    fun clearProgressForKeys(keys: Collection<String>): Int = synchronized(lock) {
        val cleared = BatchClearProgress.cleared(progress, keys)
        val changed = progress.size - cleared.size
        if (changed > 0) {
            progress.clear(); progress.putAll(cleared)
            // 第485批：批量清进度同步删派生最近观看记录（与单条 clearProgress 同口径）
            for (k485 in BatchClearProgress.uniqueKeys(keys)) recentWatched.remove(k485)
            // 第494批：批量清进度同删播放器表续播键（与单条同口径）
            for (k494 in BatchClearProgress.uniqueKeys(keys)) deletePlayerProgressKey(k494)
            // 第216批：批量清进度同步回滚被清条目累计时长（日历按日累计不回滚）
            for (k2 in BatchClearProgress.uniqueKeys(keys)) libraryItems[k2]?.let { libraryItems[k2] = it.copy(spentMs = MediaLibraryQuery.spentAfterProgressClear()) }
            scheduleSaveLocked(); bump()
        }
        changed
    }

    fun setProgress(key: String, type: String, title: String, value: Long, extra: String? = null, total: Long = 0) {
        synchronized(lock) {
            rememberTitleLocked(key, title)
            // total<=0 时保留此前已知总量，避免旧调用方（未传总量）把总量清零
            val clampedValue494 = value.coerceAtLeast(0L)
        val resolvedTotal = if (total > 0) total else (progress[key]?.total ?: 0L)
        // 第494批：续播位置守卫——已知总量时钳到 [0,total]，未知总量只钳下界。污染大值（如旧版本误存的超长位置）
        // 在入口归一，避免进度面板显示越界百分比、播完判定误标，以及恢复时 seek 超界落 ENDED 的残留口径不一致。
            val memTitle = if (isVaultKey(key) && !VaultMetadataCiphers.isUnlocked()) VAULT_LOCKED_TITLE else title
            val nowMs = System.currentTimeMillis()
            // 第489批：新进度行以条目累计为冗余口径（第305批条目为准），此前在清进度/移除最近观看后
            // 形成的新进度行 spentMs 恒 0，与条目 spentMs 双轨不一致（漫画页速、最近列表时长读进度行恒 0）。
            val carriedSpent489 = libraryItems[key]?.spentMs?.coerceAtLeast(0L) ?: 0L
            val storedValue494 = if (resolvedTotal > 0L) clampedValue494.coerceAtMost(resolvedTotal) else clampedValue494
            progress[key] = MediaProgress(key, type, memTitle, storedValue494, extra, nowMs, resolvedTotal, carriedSpent489)
            if (type == TYPE_VIDEO) {
                recentWatched[key] = RecentWatchedEntry(key, memTitle, storedValue494, resolvedTotal, nowMs)
                val kept = RecentWatched.sorted(recentWatched.values.toList())
                recentWatched.clear(); kept.forEach { recentWatched[it.key] = it }
            }
            libraryItems[key]?.let { libraryItems[key] = it.copy(lastOpenedAt = nowMs) }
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

    /**
     * 保险箱节点删除后统一清理：移除 v:<id> 媒体库条目（分组/收藏/标签/评分/备注）、阅读进度与标题，
     * 并删除自定义封面缓存文件。单项与批量删除共用此口径，避免删后保险箱媒体库残留失效条目。
     * 返回实际清理（条目或进度被移除）的 key 数；无命中返回 0 且不落盘。
     */
    fun purgeVaultKeys(keys: Collection<String>): Int = synchronized(lock) {
        if (keys.isEmpty()) return 0
        var changed = false
        var purged = 0
        for (raw in keys) {
            val key = if (raw.startsWith("v:")) raw else "v:$raw"
            var hit = false
            if (libraryItems.remove(key) != null) { hit = true; changed = true }
            for (record in groups.values) {
                if (record.itemKeys.remove(key)) { record.itemAddedAt.remove(key); hit = true; changed = true }
            }
            if (progress.remove(key) != null) { hit = true; changed = true }
            if (titles.remove(key) != null) changed = true
            vaultTitleCipher.remove(key); vaultNoteCipher.remove(key); vaultTagCipher.remove(key); legacyVaultPlainTags.remove(key)
            vaultBookmarkExcerptCipher.remove(key); vaultBookmarkNoteCipher2.remove(key)
            bookmarks.remove(key); mangaBookmarks.remove(key); pdfBookmarks.remove(key); videoBookmarks.remove(key); mangaItemPrefs.remove(key); recentWatched.remove(key)
            // 第494批：保险箱彻底删除连删播放器表续播键（与本函数其余表同步口径）
            deletePlayerProgressKey(key)
            if (dailySpent.remove(key) != null) { hit = true; changed = true }
            deleteCoverFilesLocked(key)
            if (hit) purged++
        }
        if (changed) { scheduleSaveLocked(); bump() }
        purged
    }

    /**
     * 孤儿登记自愈（第481批）：清掉指向已不存在保险箱节点的 v: 登记/进度/封面/分组引用。
     * 仅当保险箱已解锁（节点存在性可确证）且 [existsInIndex] 确认节点不在索引内时才清；
     *  回收站节点视为存在（existsInIndex 含回收站）不清理；未解锁/无桥时直接返回 0
     *  （锁定态节点列表不可见，绝不按不存在误删真实登记）。清理范围与 purgeVaultKeys 同口径
     *  （同走 purgeVaultKeys，本函数只做确证筛选与守卫）。返回实际清理条数；幂等可重复触发。
     *  落盘只写密文（purgeVaultKeys 走 scheduleSaveLocked 既有 v2 写口径，不落真实标题明文）。
     */
    fun purgeOrphanVaultKeys(existsInIndex: (String) -> Boolean): Int {
        if (!VaultMetadataCiphers.isUnlocked()) return 0
        val candidates = synchronized(lock) {
            val keys = LinkedHashSet<String>()
            for (k in libraryItems.keys) if (isVaultKey(k)) keys.add(k)
            for (k in progress.keys) if (isVaultKey(k)) keys.add(k)
            for (k in titles.keys) if (isVaultKey(k)) keys.add(k)
            for (k in vaultTitleCipher.keys) if (isVaultKey(k)) keys.add(k)
            // 第493批：派生最近行仅存活于 recentWatched 时也纳入候选——此前节点已删但条目/进度已清的孤儿最近行永不自愈残留。
            for (k in recentWatched.keys) if (isVaultKey(k)) keys.add(k)
            for (record in groups.values) for (k in record.itemKeys) if (isVaultKey(k)) keys.add(k)
            keys.toList()
        }
        val orphans = candidates.filter { key ->
            val nodeId = key.removePrefix("v:")
            nodeId.isNotEmpty() && !existsInIndex(nodeId)
        }
        if (orphans.isEmpty()) return 0
        return purgeVaultKeys(orphans)
    }

    /** 批量移出媒体库（同时从所有分组移除），返回实际移除数。 */
    fun removeFromLibrary(keys: Collection<String>): Int = synchronized(lock) {
        var removed = 0
        var changed = false
        for (key in keys) {
            vaultTitleCipher.remove(key); vaultNoteCipher.remove(key); vaultTagCipher.remove(key); legacyVaultPlainTags.remove(key); bookmarks.remove(key); mangaBookmarks.remove(key); pdfBookmarks.remove(key); videoBookmarks.remove(key); mangaItemPrefs.remove(key); recentWatched.remove(key)
            vaultBookmarkExcerptCipher.remove(key); vaultBookmarkNoteCipher2.remove(key)
            if (dailySpent.remove(key) != null) changed = true
            if (progress.remove(key) != null) changed = true
            // 第494批：批量移出媒体库连删播放器表续播键
            deletePlayerProgressKey(key)
            if (titles.remove(key) != null) changed = true
            deleteCoverFilesLocked(key)
            if (libraryItems.remove(key) != null) { removed++; changed = true }
            for (record in groups.values) {
                if (record.itemKeys.remove(key)) { record.itemAddedAt.remove(key); changed = true }
            }
        }
        if (changed) { scheduleSaveLocked(); bump() }
        removed
    }

    /** 重复清理专用：完整移除条目及其进度、标题、分组引用、书签、封面等关联数据（不删源文件/保险箱节点）。返回实际移除的条目数。 */
    fun removeEntriesCompletely(keys: Collection<String>): Int = synchronized(lock) {
        var removed = 0
        var changed = false
        for (key in keys) {
            // 第494批：完整移除连删播放器表续播键（与移出媒体库同口径）
            deletePlayerProgressKey(key)
            vaultTitleCipher.remove(key); vaultNoteCipher.remove(key); vaultTagCipher.remove(key); legacyVaultPlainTags.remove(key)
            bookmarks.remove(key); mangaBookmarks.remove(key); pdfBookmarks.remove(key); videoBookmarks.remove(key); mangaItemPrefs.remove(key); recentWatched.remove(key)
            vaultBookmarkExcerptCipher.remove(key); vaultBookmarkNoteCipher2.remove(key)
            if (dailySpent.remove(key) != null) changed = true
            deleteCoverFilesLocked(key)
            if (progress.remove(key) != null) changed = true
            if (titles.remove(key) != null) changed = true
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

    // ---- 视频最近观看（第71批） ----
    fun recentWatchedOf(scope: String): List<RecentWatchedEntry> = synchronized(lock) {
        // 第493批：先按作用域过滤再取上限——此前先全局排序截 30 再过滤，保险箱条目多时本地专区被挤剩远不足 30 条，
        // 与 recent(type,scope) 的「先过滤后 take(limit)」口径不一致；全局存储上限仍由 setProgress 的 sorted 截断保证。
        RecentWatched.forScope(
            recentWatched.values.toList().filter { keyScope(it.key) == scope }
                .map { RecentWatched.normalize(it) }
                .sortedByDescending { it.updatedAt }
                .take(RecentWatched.MAX_ENTRIES),
            scope
        )
    }

    fun removeRecentWatched(key: String): Boolean = synchronized(lock) {
        // 第493批：历史行不存在（仅进度存在）时同样删除进度——此前返回 false 且进度保留，
        // 重启后经 progress 重建又出现该最近行，「移除」形同未删（进度行存在而派生行已被挤出上限时可达）。
        if (recentWatched.remove(key) == null && progress[key] == null) return false
        // 第494批：移除最近观看删进度时连删播放器表续播键（清进度联动，与 clearProgress 同口径）。
        deletePlayerProgressKey(key)
        progress.remove(key)
        // 第489批：移除最近观看与清进度同口径回滚条目累计时长（日历按日累计不回滚，已发生时间不可抹），
        // 否则重启由 progress 重建时专区已无此条、统计页条目时长却残留且与日历脱钩。
        libraryItems[key]?.let { libraryItems[key] = it.copy(spentMs = MediaLibraryQuery.spentAfterProgressClear()) }
        scheduleSaveLocked(); bump(); true
    }

    fun clearRecentWatched(scope: String): Int = synchronized(lock) {
        val keys = recentWatched.values.filter { keyScope(it.key) == scope }.map { it.key }
        if (keys.isEmpty()) return 0
        keys.forEach { recentWatched.remove(it); progress.remove(it) }
        // 第494批：批量清最近观看同删播放器表续播键
        for (k494c in keys) deletePlayerProgressKey(k494c)
        // 第489批：批量清最近观看同单条口径回滚条目累计时长（日历按日累计不回滚）
        for (k489 in keys) libraryItems[k489]?.let { libraryItems[k489] = it.copy(spentMs = MediaLibraryQuery.spentAfterProgressClear()) }
        scheduleSaveLocked(); bump(); keys.size
    }

    /** 指定类型与作用域下的全部进度记录（供继续观看/百分比展示批量关联）。 */
    fun progresses(
        type: String,
        scope: String = SCOPE_LOCAL
    ): List<MediaProgress> = synchronized(lock) {
        progress.values.filter { it.type == type && keyScope(it.key) == scope }
    }

    fun titleOf(key: String): String = synchronized(lock) {
        val t = titles[key]
        when {
            t != null && titleVisibleLocked(key) -> t
            isVaultKey(key) && vaultTitleCipher.containsKey(key) -> VAULT_LOCKED_TITLE
            // 第 161 批：保险箱 key 的兜底也不回退节点 id 之外的明文（substring 对 v: key 即节点 id，无文件名信息）
            else -> libraryItems[key]?.title ?: key.substringAfterLast('/')
        }
    }

    /** 清除指定分类与作用域下的全部最近浏览记录（阅读/播放进度随之清空），返回清除条数。 */
    fun clearRecent(type: String, scope: String = SCOPE_LOCAL): Int = synchronized(lock) {
        val keys = progress.values
            .filter { it.type == type && keyScope(it.key) == scope }
            .map { it.key }
        if (keys.isEmpty()) return 0
        keys.forEach { progress.remove(it) }
        // 第485批：清最近浏览同删派生最近观看（视频类型时专区口径一致，删后重启也不会从 progress 复活）
        keys.forEach { recentWatched.remove(it) }
        // 第494批：清最近浏览同删播放器表续播键
        for (k494r in keys) deletePlayerProgressKey(k494r)
        // 第216批：清最近记录与清进度同口径，被清条目累计时长同清为0（日历按日不回滚）
        for (k3 in keys) libraryItems[k3]?.let { libraryItems[k3] = it.copy(spentMs = MediaLibraryQuery.spentAfterProgressClear()) }
        scheduleSaveLocked()
        bump()
        keys.size
    }

    fun setRating(key: String, rating: Int): Boolean = synchronized(lock) {
        // 第490批：与批量 setRatingForKeys 同口径先钳制再比较——旧脏值（如 9）钳后 5 与传入 5 同值时
        // 直接返回 true 不改存量（此前按原值比较会改写为 5 并多落一次盘，虽值同但计数与批量口径不一致）。
        val clamped = BatchRating.clamp(rating)
        val old = libraryItems[key] ?: return false
        if (BatchRating.clamp(old.rating) == clamped) return true
        libraryItems[key] = old.copy(rating = clamped)
        scheduleSaveLocked(); bump(); true
    }

    // ---- 条目备注 ----
    fun noteOf(key: String): String = synchronized(lock) { libraryItems[key]?.note ?: "" }
    fun setNote(key: String, raw: String?): Boolean = synchronized(lock) {
        val old = libraryItems[key] ?: return false
        val note = EntryNotes.normalize(raw)
        // 第490批：保险箱条目与批量 setNoteForKeys 同口径跳过（批量恒只作用本地）——此前单条可改而批量不可改双标，
        // 且锁定态内存备注恒为空串时单条 setNote 会把新备注明文写入内存（虽落盘走密文不可用沿用旧密文而丢失）；
        // 统一口径：保险箱条目走单条备注编辑入口（调用方恒在解锁态）时才允许，锁定态与批量一律跳过不计数。
        if (isVaultKey(key) && !VaultMetadataCiphers.isUnlocked()) return false
        if (old.note == note) return true
        libraryItems[key] = old.copy(note = note)
        if (isVaultKey(key)) {
            // 保险箱备注：能加密则刷新密文缓存；清空时删密文（落盘绝不写明文）
            if (note.isEmpty()) vaultNoteCipher.remove(key)
            else VaultMetadataCiphers.seal(note)?.let { vaultNoteCipher[key] = it }
        }
        scheduleSaveLocked(); bump(); true
    }

    /** 批量备注：本地条目与保险箱条目同口径（第490批，保险箱解锁态允许并刷新密文、锁定态跳过不计数），空=清除。单批一次落盘，返回实际变更数。 */
    fun setNoteForKeys(keys: Collection<String>, raw: String?): Int = synchronized(lock) {
        val target = BatchNote.normalize(raw)
        var changed = 0
        for (key in keys) {
            // 第490批：保险箱批量备注与单条同口径——解锁态允许批量改（走同一密文刷新）、锁定态跳过不计数；
            // 此前批量恒跳过保险箱与单条双标，解锁后多选批量备注对保险箱条目静默无效。
            if (isVaultKey(key) && !VaultMetadataCiphers.isUnlocked()) continue
            val old = libraryItems[key] ?: continue
            if (EntryNotes.normalize(old.note) == target) continue
            libraryItems[key] = old.copy(note = target); changed++
            // 第490批：保险箱条目批量备注同步刷新密文缓存（与单条 setNote 同口径：空删密文、非空 seal）
            if (isVaultKey(key)) {
                if (target.isEmpty()) vaultNoteCipher.remove(key)
                else VaultMetadataCiphers.seal(target)?.let { vaultNoteCipher[key] = it }
            }
        }
        if (changed > 0) { scheduleSaveLocked(); bump() }
        changed
    }

    // ---- 漫画单条目阅读偏好 ----
    fun mangaPrefsOf(key: String): MangaItemPrefs? = synchronized(lock) { mangaItemPrefs[key] }
    fun setMangaPrefs(key: String, prefs: MangaItemPrefs): Boolean = synchronized(lock) {
        // 第498批：与 setNote 同口径——保险箱条目锁定态拒绝写入漫画偏好。偏好表以 v: key 写明文 JSON，
        // 锁定态写入会把条目存在性与偏好明文落盘，且 buildJsonLocked 不对偏好做密文处理；解锁态放行后走既有回写。
        if (isVaultKey(key) && !VaultMetadataCiphers.isUnlocked()) return false
        val normalized = MangaItemPrefsLogic.normalize(prefs)
        if (mangaItemPrefs[key] == normalized) return true
        mangaItemPrefs[key] = normalized
        scheduleSaveLocked(); bump(); true
    }

    // ---- 小说书签 ----
    fun bookmarksOf(key: String): List<NovelBookmark> = synchronized(lock) { bookmarks[key] ?: emptyList() }
    fun addBookmark(key: String, bookmark: NovelBookmark): Boolean = synchronized(lock) {
        // 第492批：与 setNote 同口径——保险箱条目锁定态（主密钥不可用）拒绝新增书签；此前可写入含摘录或备注明文的书签入内存，
        // 落盘时 seal 失败且无密文缓存复用而永久丢失摘录与备注、界面却误示已保存，与 setNovelBookmarkNote 同类漏守卫。
        if (isVaultKey(key) && !VaultMetadataCiphers.isUnlocked()) return false
        val list = bookmarks[key] ?: emptyList()
        // 第492批：判重前先钳负章节（与 NovelBookmarks.add 规范化后判重同口径），避免负章节重复新增误报 true 并多落一次盘
        val normBookmark492 = bookmark.copy(chapterIndex = bookmark.chapterIndex.coerceAtLeast(0))
        if (NovelBookmarks.contains(list, normBookmark492)) return false
        // 内存保留摘录（解锁会话内与标题同等级）；落盘时保险箱条目只写 excerptEnc 密文，上锁时 onVaultLocked 清空内存摘录并先补密文缓存
        bookmarks[key] = NovelBookmarks.add(list, bookmark)
        if (isVaultKey(key) && VaultMetadataCiphers.isUnlocked()) {
            val added = bookmarks.getValue(key).firstOrNull { it.positionKey == bookmark.positionKey }
            if (added != null) {
                if (added.excerpt.isNotEmpty()) VaultMetadataCiphers.seal(added.excerpt)?.let { enc -> vaultBookmarkExcerptCipher.getOrPut(key) { HashMap() }[added.positionKey] = enc }
                val nn = EntryNotes.normalize(added.note)
                if (nn.isNotEmpty()) VaultMetadataCiphers.seal(nn)?.let { enc -> vaultBookmarkNoteCipher2.getOrPut(key) { HashMap() }[added.positionKey] = enc }
            }
        }
        scheduleSaveLocked(); bump(); true
    }
    fun removeBookmark(key: String, bookmark: NovelBookmark): Boolean = synchronized(lock) {
        val list = bookmarks[key] ?: return false
        val next = NovelBookmarks.remove(list, bookmark)
        if (next.size == list.size) return false
        vaultBookmarkExcerptCipher[key]?.remove(bookmark.positionKey); vaultBookmarkNoteCipher2[key]?.remove(bookmark.positionKey)
        if (next.isEmpty()) bookmarks.remove(key) else bookmarks[key] = next
        scheduleSaveLocked(); bump(); true
    }
    fun clearBookmarks(key: String) { synchronized(lock) { val had = bookmarks.remove(key) != null; vaultBookmarkExcerptCipher.remove(key); vaultBookmarkNoteCipher2.remove(key); if (had) { scheduleSaveLocked(); bump() } } }
    /** 四类书签每条目计数快照（key -> 书签数）：仅数字汇总，供统计总览显示（不含书签内容）。
     *  保险箱条目上锁时内存已清空（漫画/PDF/视频）或摘录/备注清空（小说），调用方仍按作用域隔离展示。 */
    fun bookmarkCountsByKey(): BookmarkCountsByKey = synchronized(lock) {
        BookmarkCountsByKey(
            novel = bookmarks.mapValues { it.value.size },
            manga = mangaBookmarks.mapValues { it.value.size },
            pdf = pdfBookmarks.mapValues { it.value.size },
            video = videoBookmarks.mapValues { it.value.size }
        )
    }
    /** 设置小说书签备注：本地条目明文落盘、保险箱条目只走 noteEnc 密文落盘（绝不新增明文落盘，与摘录同一密文口径）；
     *  未找到位置或规范化后无变化返回 false、不落盘。内存保留备注明文（解锁会话内，与摘录同等级），上锁时清空。 */
    fun setNovelBookmarkNote(key: String, bookmark: NovelBookmark, rawNote: String?): Boolean = synchronized(lock) {
        // 第492批：与 setNote 同口径——保险箱条目锁定态拒绝改备注（内存备注恒为空串时新备注写入即丢，与新增书签同守卫）。
        if (isVaultKey(key) && !VaultMetadataCiphers.isUnlocked()) return false
        if (!NovelBookmarkNote.canEdit(key)) return false
        val list = bookmarks[key] ?: return false
        val note = NovelBookmarkNote.normalize(rawNote)
        val current = list.firstOrNull { it.positionKey == bookmark.positionKey } ?: return false
        if (!NovelBookmarkNote.wouldChange(current.note, note)) return false
        val next = NovelBookmarks.withNote(list, bookmark, note)
        if (next == list) return false
        bookmarks[key] = next
        if (isVaultKey(key) && VaultMetadataCiphers.isUnlocked()) {
            if (note.isNotEmpty()) VaultMetadataCiphers.seal(note)?.let { enc -> vaultBookmarkNoteCipher2.getOrPut(key) { HashMap() }[bookmark.positionKey] = enc } else vaultBookmarkNoteCipher2[key]?.remove(bookmark.positionKey)
        }
        scheduleSaveLocked(); bump(); true
    }

    // ---- 漫画书签 ----
    fun mangaBookmarksOf(key: String): List<MangaBookmark> = synchronized(lock) { mangaBookmarks[key] ?: emptyList() }
    fun addMangaBookmark(key: String, bookmark: MangaBookmark): Boolean = synchronized(lock) {
        val list = mangaBookmarks[key] ?: emptyList()
        // 第135批：与高亮判定共用 MangaHighlightPages 口径（按各自总页钳制后判重），杜绝页99/共10 与页9 同页双书签
        val nextList = MangaHighlightPages.add(list, bookmark)
        if (nextList.size == list.size && nextList == list) return false
        mangaBookmarks[key] = nextList
        scheduleSaveLocked(); bump(); true
    }
    fun removeMangaBookmark(key: String, bookmark: MangaBookmark): Boolean = synchronized(lock) {
        val list = mangaBookmarks[key] ?: return false
        // 第210批：按已存书签删（列表点删除传整条），旧页在当前总页外也可删；顶栏当前页删除另走 removePage 口径在阅读器侧处理，与 containsPage 对称。
        val next = MangaHighlightPages.removeBookmark(list, bookmark)
        if (next.size == list.size) return false
        if (next.isEmpty()) mangaBookmarks.remove(key) else mangaBookmarks[key] = next
        scheduleSaveLocked(); bump(); true
    }
    fun clearMangaBookmarks(key: String) { synchronized(lock) { if (mangaBookmarks.remove(key) != null) { scheduleSaveLocked(); bump() } } }
    // 第210批：按当前页删除（顶栏取消收藏用）：与 containsPage 对称（钳后页相等且该条原页在当前总页内才删），越界旧书签不在此误删。
    fun removeMangaBookmarkPage(key: String, pageIndex: Int, totalPages: Int): Boolean = synchronized(lock) {
        val list = mangaBookmarks[key] ?: return false
        val next = MangaHighlightPages.removePage(list, pageIndex, totalPages)
        if (next.size == list.size) return false
        if (next.isEmpty()) mangaBookmarks.remove(key) else mangaBookmarks[key] = next
        scheduleSaveLocked(); bump(); true
    }
    /** 设置漫画书签备注：仅本地条目（保险箱 v: 条目禁用、跳过不落盘明文，与视频书签备注跳过口径一致）；
     *  未找到页码或规范化后无变化返回 false、不落盘。 */
    fun setMangaBookmarkNote(key: String, bookmark: MangaBookmark, rawNote: String?): Boolean = synchronized(lock) {
        if (!MangaBookmarkNote.canEdit(key)) return false
        val list = mangaBookmarks[key] ?: return false
        val note = MangaBookmarkNote.normalize(rawNote)
        val current = list.firstOrNull { it.pageIndex == MangaBookmarks.normalize(bookmark).pageIndex } ?: return false
        if (!MangaBookmarkNote.wouldChange(current.note, note)) return false
        val next = MangaBookmarks.withNote(list, bookmark, note)
        if (next == list) return false
        mangaBookmarks[key] = next
        scheduleSaveLocked(); bump(); true
    }

    // ---- PDF 书签 ----
    fun pdfBookmarksOf(key: String): List<PdfBookmark> = synchronized(lock) { pdfBookmarks[key] ?: emptyList() }
    fun addPdfBookmark(key: String, bookmark: PdfBookmark): Boolean = synchronized(lock) {
        val list = pdfBookmarks[key] ?: emptyList()
        // 第136批：判重与列表高亮共用 PdfBookmarks.containsPage（当前总页按新书签 totalPages、再钳自有区间）
        if (PdfBookmarks.containsPage(list, bookmark.pageIndex, bookmark.totalPages)) return false
        pdfBookmarks[key] = PdfBookmarks.add(list, bookmark)
        scheduleSaveLocked(); bump(); true
    }
    fun removePdfBookmark(key: String, bookmark: PdfBookmark): Boolean = synchronized(lock) {
        val list = pdfBookmarks[key] ?: return false
        // 第136批：删除走 PdfBookmarks.removePage 对称口径（已超出目标总页的旧书签不因钳制相等被误删）
        val next = PdfBookmarks.removePage(list, bookmark.pageIndex, bookmark.totalPages)
        if (next.size == list.size) return false
        if (next.isEmpty()) pdfBookmarks.remove(key) else pdfBookmarks[key] = next
        scheduleSaveLocked(); bump(); true
    }
    fun clearPdfBookmarks(key: String) { synchronized(lock) { if (pdfBookmarks.remove(key) != null) { scheduleSaveLocked(); bump() } } }
    /** 设置 PDF 书签备注：仅本地条目（保险箱 v: 条目禁用、跳过不落盘明文，与漫画/视频书签备注跳过口径一致）；
     *  未找到页码或规范化后无变化返回 false、不落盘。 */
    fun setPdfBookmarkNote(key: String, bookmark: PdfBookmark, rawNote: String?): Boolean = synchronized(lock) {
        if (!PdfBookmarkNote.canEdit(key)) return false
        val list = pdfBookmarks[key] ?: return false
        val note = PdfBookmarkNote.normalize(rawNote)
        val current = list.firstOrNull { it.pageIndex == PdfBookmarks.normalize(bookmark).pageIndex } ?: return false
        if (!PdfBookmarkNote.wouldChange(current.note, note)) return false
        val next = PdfBookmarks.withNote(list, bookmark, note)
        if (next == list) return false
        pdfBookmarks[key] = next
        scheduleSaveLocked(); bump(); true
    }

    // ---- 视频时间点书签 ----
    fun videoBookmarksOf(key: String): List<VideoBookmark> = synchronized(lock) { videoBookmarks[key] ?: emptyList() }
    fun addVideoBookmark(key: String, bookmark: VideoBookmark): Boolean = synchronized(lock) {
        val list = videoBookmarks[key] ?: emptyList()
        if (VideoBookmarks.contains(list, bookmark)) return false
        videoBookmarks[key] = VideoBookmarks.add(list, bookmark)
        scheduleSaveLocked(); bump(); true
    }
    fun removeVideoBookmark(key: String, bookmark: VideoBookmark): Boolean = synchronized(lock) {
        val list = videoBookmarks[key] ?: return false
        val next = VideoBookmarks.remove(list, bookmark)
        if (next.size == list.size) return false
        if (next.isEmpty()) videoBookmarks.remove(key) else videoBookmarks[key] = next
        scheduleSaveLocked(); bump(); true
    }
    fun clearVideoBookmarks(key: String) { synchronized(lock) { if (videoBookmarks.remove(key) != null) { scheduleSaveLocked(); bump() } } }
    /** 设置视频书签备注：仅本地条目（保险箱 v: 条目禁用、跳过不计数、不落盘明文，与批量备注跳过口径一致）；
     *  未找到时间点或规范化后无变化返回 false、不落盘。 */
    fun setVideoBookmarkNote(key: String, bookmark: VideoBookmark, rawNote: String?): Boolean = synchronized(lock) {
        if (!VideoBookmarkNote.canEdit(key)) return false
        val list = videoBookmarks[key] ?: return false
        val note = VideoBookmarkNote.normalize(rawNote)
        val current = list.firstOrNull { it.positionMs == VideoBookmarks.normalize(bookmark).positionMs } ?: return false
        if (!VideoBookmarkNote.wouldChange(current.note, note)) return false
        val next = VideoBookmarks.withNote(list, bookmark, note)
        if (next == list) return false
        videoBookmarks[key] = next
        scheduleSaveLocked(); bump(); true
    }

    /** 当前全部状态快照（供备份导出/导入合并）。保险箱条目在导出层再做脱敏。 */
    fun backupSnapshot(): LibraryBackupData = synchronized(lock) {
        // 第 172 批：按日时长随快照一同导出，导入合并后与条目累计时长对账（仅日期与毫秒数字）
        val dailyCopy = LinkedHashMap<String, Map<String, Long>>()
        for ((k, inner) in dailySpent) {
            val norm = ReadingCalendar.normalize(inner)
            if (norm.isNotEmpty()) dailyCopy[k] = norm
        }
        LibraryBackupData(
            items = libraryItems.values.toList(),
            groups = groups.values.map { LibraryBackupGroup(it.group, it.itemKeys.toList(), HashMap(it.itemAddedAt)) },
            progresses = progress.values.toList(),
            titles = HashMap(titles),
            dailySpent = dailyCopy
        )
    }

    /** 导入备份：先由调用方校验/解析为纯数据；此处合并（同 key 导入条目为准，进度取较新 updatedAt，spentMs 取较大）。失败不改现有数据。 */
    fun importBackupData(incoming: LibraryBackupData): LibraryBackupMergeResult = synchronized(lock) {
        val currentDaily = LinkedHashMap<String, Map<String, Long>>()
        for ((k, inner) in dailySpent) {
            val norm = ReadingCalendar.normalize(inner)
            if (norm.isNotEmpty()) currentDaily[k] = norm
        }
        val current = LibraryBackupData(libraryItems.values.toList(), groups.values.map { LibraryBackupGroup(it.group, it.itemKeys.toList(), HashMap(it.itemAddedAt)) }, progress.values.toList(), HashMap(titles), currentDaily)
        val merged = LibraryBackupMerge.merge(current, incoming)
        libraryItems.clear(); merged.items.forEach { libraryItems[it.key] = it }
        groups.clear()
        merged.groups.forEach { bg -> val r = GroupRecord(bg.group); r.itemKeys.addAll(bg.itemKeys); r.itemAddedAt.putAll(bg.itemAddedAt); groups[bg.group.id] = r }
        progress.clear(); merged.progresses.forEach { progress[it.key] = it.copy(spentMs = (libraryItems[it.key]?.spentMs ?: it.spentMs).coerceAtLeast(0L)) }
        // 第485批：导入后进度整体替换，派生最近观看须从合并进度重建（仅视频、标题取合并进度已解析标题，上限排序同 setProgress）
        recentWatched.clear()
        progress.values.filter { it.type == TYPE_VIDEO }.forEach { p -> recentWatched[p.key] = RecentWatchedEntry(p.key, p.title, p.value.coerceAtLeast(0L), p.total.coerceAtLeast(0L), p.updatedAt) }
        val keptRecentImport485 = RecentWatched.sorted(recentWatched.values.toList())
        recentWatched.clear(); keptRecentImport485.forEach { recentWatched[it.key] = it }
        // 第 172 批：合并后的按日时长写回（旧备份无此字段时合并结果保留现库日历，不清空既有阅读日历）
        dailySpent.clear()
        for ((k, inner) in merged.dailySpent) dailySpent[k] = inner.toMutableMap()
        // 第484批：titles 明文表回写合并结果。保险箱条目保留现库回填值（备份恒不含其标题）；本地条目以合并为准。
        titles.clear(); titles.putAll(merged.titles)
        for ((tk, tv) in merged.titles) {
            if (isVaultKey(tk) && VaultMetadataCiphers.isUnlocked()) {
                val encNow = VaultMetadataCiphers.seal(tv)
                if (encNow != null) vaultTitleCipher[tk] = encNow
            }
        }
        // 仅清「本次新导入」保险箱条目的密文残留（其标题本就为空/占位，解锁后回填）；已有条目密文保留以便恢复
        val previousKeys = current.items.map { it.key }.toSet()
        for (item in merged.items) if (isVaultKey(item.key) && item.key !in previousKeys) vaultTitleCipher.remove(item.key)
        // 第487批：备份导入自愈——导入条目（本地为主，保险箱导出恒脱敏）可携带指向本机不存在的封面文件名，
        // 此前记录永久悬空、customCoverFile 恒回 null 走自动封面但记录与落盘指针永不清除；
        // 合并完成后逐条核对封面文件实存，缺失即清记录回退自动封面（与 init 启动自愈同口径）。
        val coversDir487 = coversDir()
        if (coversDir487 != null) {
            val missingCoverKeys487 = libraryItems.values.mapNotNull { cur487 ->
                val coverName487 = cur487.customCover
                if (coverName487 != null && !File(coversDir487, coverName487.substringAfterLast('/')).isFile) cur487.key else null
            }
            for (missingKey487 in missingCoverKeys487) {
                libraryItems[missingKey487]?.let { cur487 -> libraryItems[missingKey487] = cur487.copy(customCover = null) }
            }
        }
        scheduleSaveLocked(); bump()
        merged.result
    }

    /**
     * 保险箱解锁回调：把磁盘上的保险箱条目标题密文解密到内存（titles/条目/进度标题），
     * 并立即落盘一次，把旧格式（v1 明文）迁移成 v2 密文格式。
     */
    fun onVaultUnlocked() {
        synchronized(lock) {
            if (!VaultMetadataCiphers.isUnlocked()) return
            var changed = false
            for ((key, enc) in vaultTitleCipher) {
                val plain = VaultMetadataCiphers.open(enc) ?: continue
                titles[key] = plain
                libraryItems[key]?.let { libraryItems[key] = it.copy(title = plain) }
                progress[key]?.let { progress[key] = it.copy(title = plain) }
                // 第 116 批：recentWatched 解锁回填真实标题（与条目/进度同口径，本表仅内存）
                recentWatched[key]?.let { recentWatched[key] = it.copy(title = plain) }
                changed = true
            }
            // v1 老文件：标题在明文字段里，内存已有明文则补加密缓存并立即迁移落盘
            for ((key, item) in libraryItems) {
                if (isVaultKey(key) && !vaultTitleCipher.containsKey(key) && item.title != VAULT_LOCKED_TITLE) {
                    VaultMetadataCiphers.seal(item.title)?.let { vaultTitleCipher[key] = it }
                    titles[key] = item.title
                }
            }
            // 上锁时清空的保险箱漫画书签内存从磁盘重解析恢复（只含页码数字）
            runCatching {
                if (::file.isInitialized && file.exists()) {
                    val root = org.json.JSONObject(file.readText(Charsets.UTF_8))
                    val mbObj = root.optJSONObject("mangaBookmarks") ?: org.json.JSONObject()
                    for (key in mbObj.keys()) {
                        if (!isVaultKey(key) || mangaBookmarks.containsKey(key)) continue
                        val arr = mbObj.optJSONArray(key) ?: continue
                        var raw: List<MangaBookmark> = emptyList()
                        for (j in 0 until arr.length()) {
                            val o = arr.optJSONObject(j) ?: continue
                            // 保险箱漫画书签备注恒空（note 从不落盘）
                            raw = raw + MangaBookmark(pageIndex = o.optInt("page"), totalPages = o.optInt("total"), createdAt = o.optLong("createdAt"), note = "")
                        }
                        // 第210批：解锁恢复统一走 restoreList（钳复归一+按钳后页去重保留首条），与落盘 add 口径一致，不再漏去重。
                        var list: List<MangaBookmark> = MangaHighlightPages.restoreList(raw, 0)
                        if (list.isNotEmpty()) mangaBookmarks[key] = list
                    }
                }
            }
            // 上锁时清空的保险箱视频时间点书签内存从磁盘重解析恢复（只含时间数值）
            runCatching {
                if (::file.isInitialized && file.exists()) {
                    val root = org.json.JSONObject(file.readText(Charsets.UTF_8))
                    val vbObj = root.optJSONObject("videoBookmarks") ?: org.json.JSONObject()
                    for (key in vbObj.keys()) {
                        if (!isVaultKey(key) || videoBookmarks.containsKey(key)) continue
                        val arr = vbObj.optJSONArray(key) ?: continue
                        var list: List<VideoBookmark> = emptyList()
                        for (j in 0 until arr.length()) {
                            val o = arr.optJSONObject(j) ?: continue
                            // 保险箱视频书签备注恒空（note 从不落盘）
                            list = VideoBookmarks.add(list, VideoBookmark(positionMs = o.optLong("pos"), createdAt = o.optLong("createdAt"), note = ""))
                        }
                        if (list.isNotEmpty()) videoBookmarks[key] = list
                    }
                }
            }
            // 第136批：上锁时清空的保险箱 PDF 书签内存从磁盘重解析恢复（与漫画/视频书签同口径，只含页码数字，备注恒空）
            runCatching {
                if (::file.isInitialized && file.exists()) {
                    val root = org.json.JSONObject(file.readText(Charsets.UTF_8))
                    val pbObj = root.optJSONObject("pdfBookmarks") ?: org.json.JSONObject()
                    for (key in pbObj.keys()) {
                        if (!isVaultKey(key) || pdfBookmarks.containsKey(key)) continue
                        val arr = pbObj.optJSONArray(key) ?: continue
                        var list: List<PdfBookmark> = emptyList()
                        for (j in 0 until arr.length()) {
                            val o = arr.optJSONObject(j) ?: continue
                            list = PdfBookmarks.add(list, PdfBookmark(pageIndex = o.optInt("page"), totalPages = o.optInt("total"), createdAt = o.optLong("createdAt"), note = ""))
                        }
                        if (list.isNotEmpty()) pdfBookmarks[key] = list
                    }
                }
            }
            // 第209批：解锁回填保险箱小说书签摘录/备注明文（密文见 vaultBookmarkExcerptCipher/vaultBookmarkNoteCipher2）
            for ((k, list) in bookmarks.toList()) if (isVaultKey(k)) {
                val exMap = vaultBookmarkExcerptCipher[k]
                val ntMap = vaultBookmarkNoteCipher2[k]
                if (exMap != null || ntMap != null) {
                    bookmarks[k] = list.map { b ->
                        val ex = exMap?.get(b.positionKey)?.let { VaultMetadataCiphers.open(it) } ?: b.excerpt
                        val nt = ntMap?.get(b.positionKey)?.let { VaultMetadataCiphers.open(it) } ?: b.note
                        if (ex == b.excerpt && nt == b.note) b else b.copy(excerpt = ex, note = nt)
                    }
                    changed = true
                }
            }
            // 解密保险箱条目备注到内存（密文见 vaultNoteCipher）
            for ((key, enc) in vaultNoteCipher) {
                val plain = VaultMetadataCiphers.open(enc) ?: continue
                libraryItems[key]?.let { libraryItems[key] = it.copy(note = plain) }
                changed = true
            }
            // 第131批：解密保险箱条目标签到内存（密文见 vaultTagCipher）；旧库明文标签补密封后在回写时清除明文（见 buildJsonLocked）
            for ((key, enc) in vaultTagCipher) {
                val plain = VaultMetadataCiphers.open(enc) ?: continue
                val tags = BatchTags.normalizeAll(plain.split(','))
                libraryItems[key]?.let { if (it.tags != tags) libraryItems[key] = it.copy(tags = tags) }
                if (key in legacyVaultPlainTags) legacyVaultPlainTags.remove(key)
                changed = true
            }
            for (key in legacyVaultPlainTags.toList()) {
                val item = libraryItems[key] ?: continue
                if (item.tags.isEmpty()) { legacyVaultPlainTags.remove(key); continue }
                VaultMetadataCiphers.seal(item.tags.joinToString(","))?.let { vaultTagCipher[key] = it; legacyVaultPlainTags.remove(key) }
            }
            if (changed || vaultTitleCipher.isNotEmpty()) { scheduleSaveLocked() }
            bump()
        }
    }

    /**
     * 保险箱上锁回调：先把现有保险箱标题补加密（主密钥还可用时），再清内存明文（→占位），只保留密文。
     * 之后任何落盘都不会写出保险箱明文标题。
     */
    fun onVaultLocked() {
        synchronized(lock) {
            // 上锁瞬间主密钥即将清零：先把内存里有明文的保险箱条目补上密文缓存
            for ((key, item) in libraryItems) {
                if (isVaultKey(key) && item.title != VAULT_LOCKED_TITLE && !vaultTitleCipher.containsKey(key)) {
                    VaultMetadataCiphers.seal(item.title)?.let { vaultTitleCipher[key] = it }
                }
            }
            for ((key, p) in progress) {
                if (isVaultKey(key) && p.title != VAULT_LOCKED_TITLE && !vaultTitleCipher.containsKey(key)) {
                    VaultMetadataCiphers.seal(p.title)?.let { vaultTitleCipher[key] = it }
                }
            }
            // 第 116 批：最近观看保险箱条目标题上锁占位（此前 recentWatched 内存保留明文标题，锁定后本地媒体库「视频最近观看」仍可读到保险箱真实标题；本表仅内存、从 progress 重建回填）
            for ((key, w) in recentWatched) {
                if (isVaultKey(key) && w.title != VAULT_LOCKED_TITLE && !vaultTitleCipher.containsKey(key)) {
                    VaultMetadataCiphers.seal(w.title)?.let { vaultTitleCipher[key] = it }
                }
            }
            // 清除孤儿密文：key 已不在条目/标题/进度中的密文（跨用例残留）一并清掉
            // 第 161 批：recentWatched 的 key 也算存活（此前仅删密文留明文，标题回退仍可读到）
            val liveKeys = HashSet<String>().apply { addAll(libraryItems.keys); addAll(titles.keys); addAll(progress.keys); addAll(recentWatched.keys) }
            vaultTitleCipher.keys.retainAll(liveKeys + vaultNoteCipher.keys + vaultTagCipher.keys)
            vaultNoteCipher.keys.retainAll(liveKeys)
            vaultTagCipher.keys.retainAll(liveKeys)
            legacyVaultPlainTags.retainAll(liveKeys)
            // 第 161 批：孤儿密文已被 retainAll 清理，剩余密文对应的条目一律占位（含仅在 recentWatched 的条目）
            for (key in vaultTitleCipher.keys.toList()) {
                titles.remove(key)
                libraryItems[key]?.let { libraryItems[key] = it.copy(title = VAULT_LOCKED_TITLE) }
                progress[key]?.let { progress[key] = it.copy(title = VAULT_LOCKED_TITLE) }
                // 第 116 批：recentWatched 同步占位（保险箱条目上锁后本地作用域界面看不到真实标题）
                recentWatched[key]?.let { recentWatched[key] = it.copy(title = VAULT_LOCKED_TITLE) }
            }
            // 第209批：先补保险箱小说书签摘录+备注密文缓存（主密钥还可用时），再清内存明文；否则上锁后任一次落盘都会把 excerptEnc/noteEnc 写丢（旧口径摘录必丢、备注必丢）
            for ((k, list) in bookmarks) if (isVaultKey(k)) {
                for (b in list) {
                    if (b.excerpt.isNotEmpty()) VaultMetadataCiphers.seal(b.excerpt)?.let { enc -> vaultBookmarkExcerptCipher.getOrPut(k) { HashMap() }[b.positionKey] = enc }
                    val nn = EntryNotes.normalize(b.note)
                    if (nn.isNotEmpty()) VaultMetadataCiphers.seal(nn)?.let { enc -> vaultBookmarkNoteCipher2.getOrPut(k) { HashMap() }[b.positionKey] = enc }
                }
            }
            // 保险箱小说书签摘录与备注同口径：上锁时内存明文清空（落盘只密文，解锁经既有 open 恢复）
            for ((k, list) in bookmarks) if (isVaultKey(k)) bookmarks[k] = list.map { it.copy(excerpt = "", note = "") }
            // 漫画书签只含数字，但上锁时清空保险箱相关内存数据；磁盘数字保留，解锁时重解析恢复
            mangaBookmarks.keys.retainAll { !isVaultKey(it) }
            pdfBookmarks.keys.retainAll { !isVaultKey(it) }
            videoBookmarks.keys.retainAll { !isVaultKey(it) }
            // 第131批：保险箱条目标签上锁前补密封，再清条目内存明文（密文保留供落盘与解锁恢复）
            for ((key, item) in libraryItems) {
                if (isVaultKey(key) && item.tags.isNotEmpty() && !vaultTagCipher.containsKey(key)) {
                    VaultMetadataCiphers.seal(item.tags.joinToString(","))?.let { vaultTagCipher[key] = it }
                }
            }
            for (key in vaultTagCipher.keys.toList()) {
                if (!libraryItems.containsKey(key)) continue
                libraryItems[key]?.let { if (it.tags.isNotEmpty()) libraryItems[key] = it.copy(tags = emptyList()) }
            }
            // 保险箱备注上锁前补加密缓存，再清条目内存明文（密文保留供落盘与解锁恢复）
            for ((key, item) in libraryItems) {
                if (isVaultKey(key) && item.note.isNotEmpty() && !vaultNoteCipher.containsKey(key)) {
                    VaultMetadataCiphers.seal(item.note)?.let { vaultNoteCipher[key] = it }
                }
            }
            for (key in vaultNoteCipher.keys.toList()) {
                libraryItems[key]?.let { if (it.note.isNotEmpty()) libraryItems[key] = it.copy(note = "") }
            }
            bump()
        }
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
            bookmarks.clear()
            vaultBookmarkExcerptCipher.clear(); vaultBookmarkNoteCipher2.clear()
            mangaBookmarks.clear()
            dailySpent.clear()
            weeklyGoalMinutesByScope.clear()
            recentWatched.clear()
            pdfBookmarks.clear()
            mangaItemPrefs.clear()
            vaultNoteCipher.clear()
            vaultTagCipher.clear()
            legacyVaultPlainTags.clear()
            // 解析失败/备份/空库路径都不能残留上一例的保险箱标题密文
            vaultTitleCipher.clear()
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
            val newVaultCipher = HashMap<String, String>()
            val newVaultNoteCipher = HashMap<String, String>()
            val newVaultTagCipher = HashMap<String, String>()
            val newLegacyPlainTags = HashSet<String>()
            val groupsArray = root.optJSONArray("groups") ?: JSONArray()
            for (i in 0 until groupsArray.length()) {
                // 第 108 批：单个坏分组元素（缺 id/type/name 或非对象）跳过而非整库解析失败回滚到备份/空库；
                // 分组内坏条目行同样跳过。整文件结构损坏仍由外层 catch + .bak 恢复链路处理。
                val obj = runCatching { groupsArray.getJSONObject(i) }.getOrNull() ?: continue
                val gid = obj.optString("id")
                val gType = obj.optString("type")
                val gName = obj.optString("name")
                if (gid.isEmpty() || gType.isEmpty() || gName.isEmpty()) continue
                val group = MediaGroup(
                    gid, gType,
                    gName, obj.optLong("createdAt"),
                    obj.optString("scope", SCOPE_LOCAL).ifEmpty { SCOPE_LOCAL }
                )
                val record = GroupRecord(group)
                val items = obj.optJSONArray("items") ?: JSONArray()
                for (j in 0 until items.length()) {
                    val item = runCatching { items.getJSONObject(j) }.getOrNull() ?: continue
                    val key = item.optString("key")
                    if (key.isEmpty() || key in record.itemKeys) continue
                    record.itemKeys.add(key)
                    record.itemAddedAt[key] = item.optLong("addedAt")
                }
                newGroups[group.id] = record
            }
            val newLibraryItems = LinkedHashMap<String, MediaItem>()
            val itemsArray = root.optJSONArray("items") ?: JSONArray()
            for (i in 0 until itemsArray.length()) {
                // 第184批：条目行非对象同样跳行（与分组行同口径），单行坏数据不整库回滚备份。
                val item = runCatching { itemsArray.getJSONObject(i) }.getOrNull() ?: continue
                val key = item.optString("key")
                val itemType = item.optString("type")
                if (!LibraryMigrationRules.isUsableItemRow(key, itemType)) continue
                val tagsArray = item.optJSONArray("tags")
                val tags = if (tagsArray == null) emptyList() else (0 until tagsArray.length()).map { tagsArray.optString(it) }.filter { it.isNotEmpty() }
                val encTitle = item.optString(TITLE_ENC_FIELD)
                if (encTitle.isNotEmpty()) newVaultCipher[key] = encTitle
                val encNote = item.optString(NOTE_ENC_FIELD)
                if (isVaultKey(key) && encNote.isNotEmpty()) newVaultNoteCipher[key] = encNote
                // 第131批：保险箱条目标签读密文（tagsEnc）；旧文件明文 tags 仅作迁移（解锁后回写密文清明文）。进程启动必上锁，密文解不开则内存标签留空
                val encTags = item.optString(TAGS_ENC_FIELD)
                if (isVaultKey(key) && encTags.isNotEmpty()) newVaultTagCipher[key] = encTags
                // 旧文件明文标签（无 tagsEnc）：标记待迁移，内存保留明文至解锁回写密文
                val legacyPlainTags = isVaultKey(key) && encTags.isEmpty() && tags.isNotEmpty()
                val plainTags = if (isVaultKey(key) && encTags.isNotEmpty()) VaultMetadataCiphers.open(encTags) else null
                val resolvedTags: List<String> = when {
                    plainTags != null -> BatchTags.normalizeAll(plainTags.split(','))
                    isVaultKey(key) && encTags.isNotEmpty() -> emptyList()
                    else -> tags
                }
                val plainNote = VaultMetadataCiphers.open(encNote)
                val resolvedNote = plainNote ?: if (isVaultKey(key) && encNote.isNotEmpty()) "" else EntryNotes.normalize(item.optString("note"))
                val plainTitle = VaultMetadataCiphers.open(encTitle)
                val resolvedTitle = plainTitle ?: if (isVaultKey(key) && encTitle.isNotEmpty()) VAULT_LOCKED_TITLE else item.optString("title").ifEmpty { key.substringAfterLast('/') }
                if (legacyPlainTags) newLegacyPlainTags.add(key)
                newLibraryItems[key] = MediaItem(
                    key = key,
                    type = itemType,
                    title = resolvedTitle,
                    addedAt = item.optLong("addedAt"),
                    favorite = item.optBoolean("favorite", false),
                    readOverride = if (item.isNull("read")) null else item.optBoolean("read"),
                    tags = resolvedTags,
                    customCover = item.optString("customCover").ifEmpty { null },
                    spentMs = item.optLong("spentMs", 0L),
                    rating = item.optInt("rating", 0).coerceIn(0, 5),
                    note = resolvedNote,
                    sizeBytes = MediaSize.normalize(item.optLong("sizeBytes", MediaSize.UNKNOWN)),
                    lastOpenedAt = item.optLong("lastOpenedAt", 0L)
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
                // v2：保险箱条目的 titles 值是密文（普通条目仍是明文）；非保险箱 key 一律按明文
                if (isVaultKey(key)) {
                    val v = titlesObj.optString(key)
                    if (v.isNotEmpty()) {
                        newVaultCipher[key] = v
                        // 进程启动时保险箱必为上锁态：先解密尝试（桥不可用则留密文、内存用占位）
                        val plain = VaultMetadataCiphers.open(v)
                        if (plain != null) newTitles[key] = plain
                    }
                } else {
                    // 第184批：标题值类型异常跳行保留其余标题，不整库回滚。
                    val plainTitleValue = titlesObj.optString(key)
                    if (plainTitleValue.isNotEmpty()) newTitles[key] = plainTitleValue
                }
            }
            val newProgress = LinkedHashMap<String, MediaProgress>()
            val progressObj = root.optJSONObject("progress") ?: JSONObject()
            for (key in progressObj.keys()) {
                // 第184批：进度行非对象或缺 type 跳行，不整库回滚。
                val obj = runCatching { progressObj.getJSONObject(key) }.getOrNull() ?: continue
                if (!LibraryMigrationRules.isUsableProgressRow(key, obj.optString("type"))) continue
                val pTitle = obj.optString("title")
                val pEnc = obj.optString(TITLE_ENC_FIELD)
                if (isVaultKey(key) && pEnc.isNotEmpty()) newVaultCipher[key] = pEnc
                val pResolved = VaultMetadataCiphers.open(pEnc) ?: if (isVaultKey(key) && pEnc.isNotEmpty()) VAULT_LOCKED_TITLE else pTitle
                newProgress[key] = MediaProgress(
                    key = key,
                    type = obj.optString("type"),
                    title = pResolved,
                    value = obj.optLong("value"),
                    extra = if (obj.isNull("extra")) null else obj.optString("extra"),
                    updatedAt = obj.optLong("updatedAt"),
                    total = obj.optLong("total", 0L),
                    spentMs = obj.optLong("spentMs", 0L)
                )
            }
            // 第305批：进度行 spentMs 与条目对齐（条目为准），避免旧库两份累计不一致
            for ((k2, pr) in newProgress) { newProgress[k2] = pr.copy(spentMs = (newLibraryItems[k2]?.spentMs ?: pr.spentMs).coerceAtLeast(0L)) }
            val newBookmarks = LinkedHashMap<String, List<NovelBookmark>>()
            val bmObj = root.optJSONObject("bookmarks") ?: JSONObject()
            for (key in bmObj.keys()) {
                val arr = bmObj.optJSONArray(key) ?: JSONArray()
                val list = ArrayList<NovelBookmark>()
                for (j in 0 until arr.length()) {
                    val o = arr.optJSONObject(j) ?: continue
                    val enc = o.optString("excerptEnc")
                    val plain = if (enc.isNotEmpty()) VaultMetadataCiphers.open(enc) else o.optString("excerpt")
                    // 备注：保险箱条目只解密 noteEnc、绝不读明文 note；本地条目读明文 note（旧文件无字段为空）
                    val noteEnc = o.optString("noteEnc")
                    val notePlain = if (isVaultKey(key)) (if (noteEnc.isNotEmpty()) VaultMetadataCiphers.open(noteEnc) else null) else o.optString("note", "")
                    val bm = NovelBookmark(chapterIndex = o.optInt("chapter"), scrollFraction = o.optDouble("fraction", 0.0).toFloat().coerceIn(0f,1f), paragraphIndex = o.optInt("paragraph", -1), createdAt = o.optLong("createdAt"), excerpt = plain ?: "", note = notePlain ?: "")
                    list.add(bm)
                    // 第209批：保险箱书签密文留缓存——上锁后任一次落盘（buildJson）直接复用，不把 excerptEnc/noteEnc 写丢
                    if (isVaultKey(key)) {
                        if (enc.isNotEmpty()) vaultBookmarkExcerptCipher.getOrPut(key) { HashMap() }[bm.positionKey] = enc
                        if (noteEnc.isNotEmpty()) vaultBookmarkNoteCipher2.getOrPut(key) { HashMap() }[bm.positionKey] = noteEnc
                    }
                }
                if (list.isNotEmpty()) newBookmarks[key] = list
            }
            val newMangaBookmarks = LinkedHashMap<String, List<MangaBookmark>>()
            val mbObj = root.optJSONObject("mangaBookmarks") ?: JSONObject()
            for (key in mbObj.keys()) {
                val arr = mbObj.optJSONArray(key) ?: JSONArray()
                var raw: List<MangaBookmark> = emptyList()
                for (j in 0 until arr.length()) {
                    val o = arr.optJSONObject(j) ?: continue
                    // 备注仅本地条目保留（保险箱条目恒空，防旧/异常文件明文恢复到内存）
                    raw = raw + MangaBookmark(pageIndex = o.optInt("page"), totalPages = o.optInt("total"), createdAt = o.optLong("createdAt"), note = if (isVaultKey(key)) "" else o.optString("note", ""))
                }
                // 第210批：与解锁恢复同口径归一去重（钳后页去重保留首条），不给异常文件留同钳双书签的口子。
                var list: List<MangaBookmark> = MangaHighlightPages.restoreList(raw, 0)
                if (list.isNotEmpty()) newMangaBookmarks[key] = list
            }
            groups.clear(); groups.putAll(newGroups)
            libraryItems.clear(); libraryItems.putAll(newLibraryItems)
            titles.clear(); titles.putAll(newTitles)
            vaultTitleCipher.clear(); vaultTitleCipher.putAll(newVaultCipher)
            vaultNoteCipher.clear(); vaultNoteCipher.putAll(newVaultNoteCipher)
            vaultTagCipher.clear(); vaultTagCipher.putAll(newVaultTagCipher)
            legacyVaultPlainTags.clear(); legacyVaultPlainTags.addAll(newLegacyPlainTags)
            progress.clear(); progress.putAll(newProgress)
            // 第485批：recentWatched 仅内存表、从不落盘，进程重启后必须从已落盘的视频 progress 重建，否则「最近观看」专区跨进程为空而「继续观看」由 progress 仍在，两专区口径不一致。标题取重建时进度已解析标题（保险箱上锁为占位，与 onVaultLocked 近观看占位同口径），上限与排序走 RecentWatched.sorted。
            recentWatched.clear()
            newProgress.values.filter { it.type == TYPE_VIDEO }.forEach { p -> recentWatched[p.key] = RecentWatchedEntry(p.key, p.title, p.value.coerceAtLeast(0L), p.total.coerceAtLeast(0L), p.updatedAt) }
            val keptRecent485 = RecentWatched.sorted(recentWatched.values.toList())
            recentWatched.clear(); keptRecent485.forEach { recentWatched[it.key] = it }
            bookmarks.clear(); bookmarks.putAll(newBookmarks)
            mangaBookmarks.clear(); mangaBookmarks.putAll(newMangaBookmarks)
            val newPdfBookmarks = LinkedHashMap<String, List<PdfBookmark>>()
            val pbObj = root.optJSONObject("pdfBookmarks") ?: JSONObject()
            for (key in pbObj.keys()) {
                val arr = pbObj.optJSONArray(key) ?: JSONArray()
                var list: List<PdfBookmark> = emptyList()
                for (j in 0 until arr.length()) {
                    val o = arr.optJSONObject(j) ?: continue
                    // 备注仅本地条目保留（保险箱条目恒空，防旧/异常文件明文恢复到内存）
                    list = PdfBookmarks.add(list, PdfBookmark(pageIndex = o.optInt("page"), totalPages = o.optInt("total"), createdAt = o.optLong("createdAt"), note = if (isVaultKey(key)) "" else o.optString("note", "")))
                }
                if (list.isNotEmpty()) newPdfBookmarks[key] = list
            }
            pdfBookmarks.clear(); pdfBookmarks.putAll(newPdfBookmarks)
            val newVideoBookmarks = LinkedHashMap<String, List<VideoBookmark>>()
            val vbObj = root.optJSONObject("videoBookmarks") ?: JSONObject()
            for (key in vbObj.keys()) {
                val arr = vbObj.optJSONArray(key) ?: JSONArray()
                var list: List<VideoBookmark> = emptyList()
                for (j in 0 until arr.length()) {
                    val o = arr.optJSONObject(j) ?: continue
                    // 备注仅本地条目保留（保险箱条目恒空，防旧/异常文件明文恢复到内存）
                    list = VideoBookmarks.add(list, VideoBookmark(positionMs = o.optLong("pos"), createdAt = o.optLong("createdAt"), note = if (isVaultKey(key)) "" else o.optString("note", "")))
                }
                if (list.isNotEmpty()) newVideoBookmarks[key] = list
            }
            val newDailySpent = LinkedHashMap<String, MutableMap<String, Long>>()
            val dsObj = root.optJSONObject("dailySpent") ?: JSONObject()
            for (key in dsObj.keys()) {
                val o = dsObj.optJSONObject(key) ?: continue
                val inner = HashMap<String, Long>()
                for (dk in o.keys()) { ReadingCalendar.parseDay(dk)?.let { inner[ReadingCalendar.dayKeyOf(it)] = o.optLong(dk) } }
                val norm = ReadingCalendar.normalize(inner)
                if (norm.isNotEmpty()) newDailySpent[key] = norm.toMutableMap()
            }
            videoBookmarks.clear(); videoBookmarks.putAll(newVideoBookmarks)
            dailySpent.clear(); dailySpent.putAll(newDailySpent)
            val newWeeklyGoals = HashMap<String, Int>()
            val wgObj = root.optJSONObject("weeklyGoalMinutes") ?: JSONObject()
            for (scopeKey in wgObj.keys()) {
                val normalizedGoal = ReadingWeekGoal.normalizeGoalMinutes(wgObj.optInt(scopeKey, 0))
                if (normalizedGoal > 0) newWeeklyGoals[scopeKey] = normalizedGoal
            }
            weeklyGoalMinutesByScope.clear(); weeklyGoalMinutesByScope.putAll(newWeeklyGoals)
            val newMangaPrefs = HashMap<String, MangaItemPrefs>()
            val mpObj = root.optJSONObject("mangaPrefs") ?: JSONObject()
            for (key in mpObj.keys()) {
                val o = mpObj.optJSONObject(key) ?: continue
                newMangaPrefs[key] = MangaItemPrefsLogic.normalize(MangaItemPrefs(mode = o.optInt("mode", 0), rtl = o.optBoolean("rtl", false), fitWidth = o.optBoolean("fitWidth", false), coverAlone = o.optBoolean("coverAlone", false)))
            }
            mangaItemPrefs.clear(); mangaItemPrefs.putAll(newMangaPrefs)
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
                .put("addedAt", item.addedAt)
            if (isVaultKey(item.key)) {
                // 保险箱条目：只写密文标题。主密钥可用时刷新密文；不可用时沿用已有密文，
                // 两者皆无则 title 留空（读取回退占位），绝不写明文。
                val fresh = VaultMetadataCiphers.seal(item.title)
                if (fresh != null) vaultTitleCipher[item.key] = fresh
                val enc = vaultTitleCipher[item.key]
                if (enc != null) obj.put(TITLE_ENC_FIELD, enc)
                obj.put("title", "")
            } else {
                obj.put("title", item.title)
            }
            // 仅在非默认值时写入：旧版本不识这些字段会自动忽略，新版本缺字段时按默认值读
            if (item.favorite) obj.put("favorite", true)
            item.readOverride?.let { obj.put("read", it) }
            // 第131批：保险箱条目标签只写密文（明文时主密钥不可用直接沿用旧密文，两者皆无不落盘），与标题/备注同口径；本地条目明文原样
            if (isVaultKey(item.key)) {
                if (item.tags.isNotEmpty()) VaultMetadataCiphers.seal(item.tags.joinToString(","))?.let { vaultTagCipher[item.key] = it }
                if (item.tags.isEmpty()) vaultTagCipher.remove(item.key)
                val encTagsOut = vaultTagCipher[item.key]
                if (encTagsOut != null) {
                    obj.put(TAGS_ENC_FIELD, encTagsOut)
                    legacyVaultPlainTags.remove(item.key)
                } else if (item.key in legacyVaultPlainTags && item.tags.isNotEmpty()) {
                    // 旧文件明文标签迁移中且尚未解锁：原样保留明文至首次解锁回写密文（文件本就是明文，不新增泄露面）
                    obj.put("tags", JSONArray(item.tags))
                }
            } else if (item.tags.isNotEmpty()) {
                obj.put("tags", JSONArray(item.tags))
            }
            item.customCover?.let { if (it.isNotEmpty()) obj.put("customCover", it) }
            if (item.spentMs > 0) obj.put("spentMs", item.spentMs)
            if (item.lastOpenedAt > 0) obj.put("lastOpenedAt", item.lastOpenedAt)
            if (item.rating in 1..5) obj.put("rating", item.rating)
            if (isVaultKey(item.key)) {
                // 保险箱备注只写密文：主密钥可用时刷新密文缓存，不可用沿用已有密文，绝不写明文
                if (item.note.isNotEmpty()) {
                    val freshNote = VaultMetadataCiphers.seal(item.note)
                    if (freshNote != null) vaultNoteCipher[item.key] = freshNote
                }
                vaultNoteCipher[item.key]?.let { obj.put(NOTE_ENC_FIELD, it) }
            } else if (item.note.isNotEmpty()) {
                obj.put("note", item.note)
            }
            // 大小仅数字：本地与保险箱均可写入（不含文件名内容）
            if (item.sizeBytes >= 0L) obj.put("sizeBytes", item.sizeBytes)
            itemsArray.put(obj)
        }
        root.put("items", itemsArray)
        val titlesObj = JSONObject()
        for ((key, title) in titles) {
            if (isVaultKey(key)) {
                // 保险箱 titles 同样只写密文；无密文时直接跳过（不写明文）
                val enc = VaultMetadataCiphers.seal(title) ?: vaultTitleCipher[key]
                if (enc != null) titlesObj.put(key, enc)
            } else {
                titlesObj.put(key, title)
            }
        }
        // 补上“只有密文没有内存明文”的保险箱 titles（上锁后内存无明文，密文仍需保留落盘）
        for ((key, enc) in vaultTitleCipher) {
            if (!titlesObj.has(key)) titlesObj.put(key, enc)
        }
        root.put("titles", titlesObj)
        val progressObj = JSONObject()
        for ((key, p) in progress) {
            val pObj = JSONObject().put("type", p.type)
                .put("value", p.value).put("extra", p.extra ?: JSONObject.NULL)
                .put("updatedAt", p.updatedAt)
                .put("total", p.total).put("spentMs", p.spentMs)
            if (isVaultKey(key)) {
                val fresh = VaultMetadataCiphers.seal(p.title)
                if (fresh != null) vaultTitleCipher[key] = fresh
                val enc = vaultTitleCipher[key]
                if (enc != null) pObj.put(TITLE_ENC_FIELD, enc)
                pObj.put("title", "")
            } else {
                pObj.put("title", p.title)
            }
            progressObj.put(key, pObj)
        }
        root.put("progress", progressObj)
        val bmObj = JSONObject()
        for ((key, list) in bookmarks) {
            val arr = JSONArray()
            for (b in list) {
                val o = JSONObject().put("chapter", b.chapterIndex).put("fraction", b.scrollFraction.toDouble()).put("paragraph", b.paragraphIndex).put("createdAt", b.createdAt)
                if (isVaultKey(key)) {
                    // 第209批：优先新鲜密封内存明文；上锁后内存明文为空时复用密文缓存（无密文不写明文摘录，只保留位置字段），绝不把既有密文写丢
                    if (b.excerpt.isNotEmpty()) VaultMetadataCiphers.seal(b.excerpt)?.let { enc -> vaultBookmarkExcerptCipher.getOrPut(key) { HashMap() }[b.positionKey] = enc; o.put("excerptEnc", enc) }
                    vaultBookmarkExcerptCipher[key]?.get(b.positionKey)?.let { o.put("excerptEnc", it) }
                    // 备注同样只写 noteEnc 密文（规范化非空才写/缓存复用），绝不写明文 note
                    val noteNorm = EntryNotes.normalize(b.note)
                    if (noteNorm.isNotEmpty()) VaultMetadataCiphers.seal(noteNorm)?.let { enc -> vaultBookmarkNoteCipher2.getOrPut(key) { HashMap() }[b.positionKey] = enc; o.put("noteEnc", enc) }
                    else vaultBookmarkNoteCipher2[key]?.get(b.positionKey)?.let { o.put("noteEnc", it) }
                } else {
                    o.put("excerpt", b.excerpt)
                    val noteNorm = EntryNotes.normalize(b.note)
                    if (noteNorm.isNotEmpty()) o.put("note", noteNorm)
                }
                arr.put(o)
            }
            if (arr.length() > 0) bmObj.put(key, arr)
        }
        val dsSave = JSONObject()
        for ((key, inner) in dailySpent) {
            val norm = ReadingCalendar.normalize(inner)
            if (norm.isEmpty()) continue
            val io = JSONObject()
            for ((dk, v) in norm) io.put(dk, v)
            dsSave.put(key, io)
        }
        if (dsSave.length() > 0) root.put("dailySpent", dsSave)
        val wgSave = JSONObject()
        for ((scopeKey, minutes) in weeklyGoalMinutesByScope) {
            val normalizedGoal = ReadingWeekGoal.normalizeGoalMinutes(minutes)
            if (normalizedGoal > 0) wgSave.put(scopeKey, normalizedGoal)
        }
        if (wgSave.length() > 0) root.put("weeklyGoalMinutes", wgSave)
        root.put("bookmarks", bmObj)
        val mbObj = JSONObject()
        for ((key, list) in mangaBookmarks) {
            val arr = JSONArray()
            for (b in list) {
                // 保险箱条目备注恒空且不落盘（只写数字）；本地条目备注非空才写 note 可选字段，旧文件无此字段兼容
                val obj = JSONObject().put("page", b.pageIndex).put("total", b.totalPages).put("createdAt", b.createdAt)
                val noteNorm = if (isVaultKey(key)) "" else EntryNotes.normalize(b.note)
                if (noteNorm.isNotEmpty()) obj.put("note", noteNorm)
                arr.put(obj)
            }
            if (arr.length() > 0) mbObj.put(key, arr)
        }
        root.put("mangaBookmarks", mbObj)
        val pbObj = JSONObject()
        for ((key, list) in pdfBookmarks) {
            val arr = JSONArray()
            for (b in list) {
                // 保险箱条目备注恒空且不落盘（只写数字）；本地条目备注非空才写 note 可选字段，旧文件无此字段兼容
                val obj = JSONObject().put("page", b.pageIndex).put("total", b.totalPages).put("createdAt", b.createdAt)
                val noteNorm = if (isVaultKey(key)) "" else EntryNotes.normalize(b.note)
                if (noteNorm.isNotEmpty()) obj.put("note", noteNorm)
                arr.put(obj)
            }
            if (arr.length() > 0) pbObj.put(key, arr)
        }
        root.put("pdfBookmarks", pbObj)
        val vbObj = JSONObject()
        for ((key, list) in videoBookmarks) {
            val arr = JSONArray()
            for (b in list) {
                // 保险箱条目备注恒空且不落盘（只写数字）；本地条目备注非空才写 note 可选字段，旧文件无此字段兼容
                val obj = JSONObject().put("pos", b.positionMs).put("createdAt", b.createdAt)
                val noteNorm = if (isVaultKey(key)) "" else EntryNotes.normalize(b.note)
                if (noteNorm.isNotEmpty()) obj.put("note", noteNorm)
                arr.put(obj)
            }
            if (arr.length() > 0) vbObj.put(key, arr)
        }
        root.put("videoBookmarks", vbObj)
        val mpObj = JSONObject()
        for ((key, prefs) in mangaItemPrefs) {
            mpObj.put(key, JSONObject().put("mode", prefs.mode).put("rtl", prefs.rtl).put("fitWidth", prefs.fitWidth).put("coverAlone", prefs.coverAlone))
        }
        root.put("mangaPrefs", mpObj)
        root.put("metaVersion", FORMAT_VERSION)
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
