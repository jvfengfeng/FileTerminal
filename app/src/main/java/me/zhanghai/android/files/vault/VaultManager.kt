/*
 * 保险箱管理器：单例，持有解锁会话（主密钥与索引仅在内存），负责加解锁、自动上锁、
 * 移入式加密（ingest）、导出与增删改。
 */

package me.zhanghai.android.files.vault

import android.content.Context
import android.os.Handler
import android.os.Looper
import me.zhanghai.android.files.core.cache.VaultCacheHooks
import me.zhanghai.android.files.core.content.ContentStore
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.security.MessageDigest
import android.util.Base64

data class IngestProgress(
    val index: Int,
    val total: Int,
    val currentName: String,
    val processedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val bytesPerSecond: Long = 0L,
    /** 正在统计待导入文件总大小（尚未开始加密）。 */
    val preparing: Boolean = false
)

data class IngestResult(val imported: Int, val failed: List<String>, val cancelled: Boolean = false)

/** 最近一次解锁失败的原因（用于界面给出准确提示）。 */
enum class VaultUnlockError { NONE, WRONG_PASSCODE, CORRUPTED, UNSUPPORTED, OUT_OF_MEMORY, TOO_MANY_ATTEMPTS }

enum class VaultRenameStatus { RENAMED, UNCHANGED, CONFLICT, INVALID, FAILED }

data class VaultRenameResult(val status: VaultRenameStatus, val finalName: String)

/** 批量移动结果：movedCount 成功项数，skipped 被跳过的条目名，failed=true 表示保存索引失败且整批已回滚。 */
data class VaultMoveResult(
    val movedCount: Int,
    val skipped: List<String>,
    val failed: Boolean = false
)

object VaultManager : ContentStore, VaultMetadataCipher {
    /** 保险箱元数据加密 AAD：绑定用途，密文被挪到其他字段时解密会失败。 */
    private val META_AAD = "library-meta-v1".toByteArray()
    private const val VAULT_DIR = "vault"
    private const val HEADER_FILE = "vault.json"
    private const val INDEX_FILE = "index.bin"
    private const val BLOBS_DIR = "b"
    private const val AUTO_LOCK_DELAY_MS = 60_000L
    /** 可选自动上锁延迟秒数由设置持久化（VaultAutoLock 纯逻辑）；这里读存量并钳制，0=不自动上锁。 */
    private fun autoLockDelayMs(): Long? {
        if (!::appContext.isInitialized) return AUTO_LOCK_DELAY_MS
        val raw = runCatching {
            val prefs = appContext.getSharedPreferences(android.preference.PreferenceManager.getDefaultSharedPreferencesName(appContext), android.content.Context.MODE_PRIVATE)
            // SimpleMenuPreference 存字符串；按类型读避免 ClassCastException
            when (val v = prefs.all[VaultAutoLock.PREF_KEY]) {
                is String -> v.toLongOrNull() ?: VaultAutoLock.DEFAULT_SEC
                is Number -> v.toLong()
                else -> VaultAutoLock.DEFAULT_SEC
            }
        }.getOrDefault(VaultAutoLock.DEFAULT_SEC)
        return VaultAutoLock.delayMsFor(raw)
    }
    /** 设置变更后若保险箱已解锁且无界面在屏，重新按新延迟安排（或取消不自动上锁）。 */
    fun rescheduleAutoLock() {
        synchronized(lock) {
            cancelScheduledLockLocked(true)
            val d = autoLockDelayMs()
            if (d != null && _unlocked.value && !ingestRunning && vaultUiCount == 0) {
                autoLockGeneration = VaultAutoLock.nextGenerationAfterStop(autoLockGeneration)
                scheduledAutoLockGeneration = autoLockGeneration
                val gen = autoLockGeneration
                mainHandler.postDelayed({ fireScheduledLock(gen) }, d)
            }
        }
    }
    private val INDEX_AAD = "vault-index".toByteArray()
    private const val DEK_AAD_PREFIX = "dek:"
    private const val MIN_PASSCODE_LENGTH = 6
    // 解锁失败节流状态（连续失败次数 + 下次允许尝试时间）：明文落盘在应用私有目录仅用于节流，
    // 不含暗码/密钥；进程重启后仍生效，防止重启清零后继续快速试错。
    private const val THROTTLE_FILE = "throttle.json"
    // 解锁安全记录（仅时间与结果，不含暗码任何信息）：与节流独立并存，独立文件向后兼容（无文件=空记录）
    private const val UNLOCK_LOG_FILE = "unlock_log.json"

    private lateinit var appContext: Context
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    // 上锁放在后台线程：若正在导入大文件（持有锁），避免主线程等待导致 ANR
    private val lockRunnable = Runnable {
        Thread({ lock() }, "VaultAutoLock").apply { isDaemon = true }.start()
    }

    private val _hasVault = MutableStateFlow(false)
    val hasVault: StateFlow<Boolean> = _hasVault.asStateFlow()
    private val _unlocked = MutableStateFlow(false)
    override val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()
    private val _progress = MutableStateFlow<IngestProgress?>(null)
    val progress: StateFlow<IngestProgress?> = _progress.asStateFlow()

    private var masterKey: ByteArray? = null
    private var header: VaultHeader? = null
    private var index: VaultIndex? = null

    // 导入进行中：阻止自动上锁清零主密钥，并在 lock() 被调用时延后到导入结束
    private var ingestRunning = false
    @Volatile
    private var ingestCancelRequested = false
    private var lockAfterIngest = false

    private val vaultDir: File get() = File(appContext.filesDir, VAULT_DIR)
    private val headerFile: File get() = File(vaultDir, HEADER_FILE)
    private val indexFile: File get() = File(vaultDir, INDEX_FILE)
    private val blobsDir: File get() = File(vaultDir, BLOBS_DIR)

    fun init(context: Context) {
        val firstInit = !::appContext.isInitialized
        appContext = context.applicationContext
        if (firstInit) {
            // 启动时清理异常退出可能遗留的临时持久化文件（原子写入的 .tmp；正式文件与 .bak 不受影响）
            runCatching {
                vaultDir.listFiles()?.forEach { f ->
                    if (f.isFile && f.name.endsWith(".tmp")) f.delete()
                }
                blobsDir.listFiles()?.forEach { f ->
                    if (f.isFile && f.name.endsWith(".tmp")) f.delete()
                }
            }
            // 上一进程遗留的保险箱明文漫画缓存：进程重启后内存代次会归零，必须在解锁前全部清理，
            // 不能只依赖代次比较，否则旧进程的高代次目录会被永久跳过
            synchronized(lock) { loadThrottleLocked(); loadUnlockLogLocked() }
            // 自动上锁延迟设置变更时重新安排倒计时（存的是字符串秒数）
            runCatching {
                appContext.getSharedPreferences(android.preference.PreferenceManager.getDefaultSharedPreferencesName(appContext), android.content.Context.MODE_PRIVATE)
                    .registerOnSharedPreferenceChangeListener { _, key -> if (key == VaultAutoLock.PREF_KEY) rescheduleAutoLock() }
            }
            runCatching {
                VaultCacheHooks.onProcessStart(appContext)
            }
        }
        _hasVault.value = headerFile.exists()
    }

    fun isValidPasscode(passcode: String): Boolean = passcode.length >= MIN_PASSCODE_LENGTH

    // ---- 保险箱元数据加密桥（供媒体库加密 library.json 中的保险箱条目标题/进度） ----

    override fun seal(plaintext: String): String? = synchronized(lock) {
        val mk = masterKey ?: return null
        try {
            android.util.Base64.encodeToString(
                VaultCrypto.seal(mk, plaintext.toByteArray(Charsets.UTF_8), META_AAD),
                android.util.Base64.NO_WRAP
            )
        } catch (e: Exception) {
            null
        }
    }

    override fun open(encoded: String): String? = synchronized(lock) {
        val mk = masterKey ?: return null
        try {
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP)
            String(VaultCrypto.open(mk, bytes, META_AAD), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    private val CACHE_AAD = "vault-cache-v1".toByteArray()

    /** 流式/分块缓存加密需要跨越多次调用持有密钥副本：锁内复制、用后清零副本，
     * 避免长时间持 [lock] 阻塞其它操作；副本生命周期仅限本次调用，锁仓清零原密钥不影响副本数组。 */
    private fun masterKeyCopyLocked(): ByteArray? = masterKey?.copyOf()

    private fun readFully(input: InputStream, buf: ByteArray, len: Int): Int {
        var off = 0
        while (off < len) {
            val n = input.read(buf, off, len - off)
            if (n < 0) break
            off += n
        }
        return off
    }

    override fun sealStream(input: InputStream, write: (ByteArray, Int, Int) -> Unit): Long {
        val mk = synchronized(lock) { masterKeyCopyLocked() } ?: return -1L
        return try {
            var total = 0L
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                val sealed = VaultCrypto.seal(mk, buffer.copyOf(n), CACHE_AAD)
                val header = ByteArray(4)
                header[0] = (sealed.size ushr 24).toByte(); header[1] = (sealed.size ushr 16).toByte()
                header[2] = (sealed.size ushr 8).toByte(); header[3] = sealed.size.toByte()
                write(header, 0, 4)
                write(sealed, 0, sealed.size)
                total += n
                sealed.fill(0)
            }
            total
        } catch (e: Exception) { -1L } finally { mk.fill(0) }
    }

    override fun openStream(input: InputStream, write: (ByteArray, Int, Int) -> Unit) {
        val mk = synchronized(lock) { masterKeyCopyLocked() } ?: throw IOException("Vault is locked")
        try {
            while (true) {
                val header = ByteArray(4)
                val hn = readFully(input, header, 4)
                if (hn == 0) break
                if (hn < 4) throw IOException("Truncated encrypted cache")
                val len = ((header[0].toInt() and 0xFF) shl 24) or ((header[1].toInt() and 0xFF) shl 16) or
                    ((header[2].toInt() and 0xFF) shl 8) or (header[3].toInt() and 0xFF)
                if (len < 0 || len > 80 * 1024) throw IOException("Invalid encrypted cache")
                val sealed = ByteArray(len)
                if (readFully(input, sealed, len) < len) throw IOException("Truncated encrypted cache")
                val plain = VaultCrypto.open(mk, sealed, CACHE_AAD)
                write(plain, 0, plain.size)
                plain.fill(0); sealed.fill(0)
            }
        } finally { mk.fill(0) }
    }

    override fun sealChunk(data: ByteArray, offset: Int, length: Int): ByteArray? {
        val mk = synchronized(lock) { masterKeyCopyLocked() } ?: return null
        return try { VaultCrypto.seal(mk, data.copyOfRange(offset, offset + length), CACHE_AAD) }
        catch (e: Exception) { null } finally { mk.fill(0) }
    }

    override fun openChunk(sealed: ByteArray): ByteArray {
        val mk = synchronized(lock) { masterKeyCopyLocked() } ?: throw IOException("Vault is locked")
        return try { VaultCrypto.open(mk, sealed, CACHE_AAD) } finally { mk.fill(0) }
    }

    // ---- 解锁失败节流（持久化，见 UnlockThrottle） ----

    private val throttleFile: File get() = File(vaultDir, THROTTLE_FILE)

    /** 当前连续解锁失败次数（节流用；成功解锁或新建保险箱后清零）。 */
    @Volatile
    var unlockFailureCount: Int = 0
        private set

    /** 持久化节流到期时间（epoch ms）：到期前 unlock() 直接拒绝，不做 Argon2 派生。 */
    @Volatile
    var unlockNextAllowedAtMs: Long = 0L
        private set

    /** 第 116 批墙钟高水位（epoch ms）：历史最高墙钟，落盘 throttle.json；系统时间回拨时以其代替当前值防提前到期。旧文件缺字段按 0 兼容。 */
    @Volatile
    var unlockHighWaterMs: Long = 0L
        private set

    /** 第222批：进程内单调钟锚点（elapsedRealtime 毫秒）：记失败时置为当时单调时刻，成功或新建清零；
     *  进程重启后归零且不落盘（单调值不可跨重启比较），此时仅靠落盘墙钟加高水位继续节流，重启不误放行也不误锁。 */
    @Volatile
    private var unlockMonotonicAnchorMs: Long = 0L

    @Volatile
    private var unlockMonotonicDelayMs: Long = 0L

    /** 节流检查的当前时刻（高水位与当前墙钟取大），供解锁与文案共用同一口径。 */
    private fun throttleNowMs(): Long = UnlockThrottle.effectiveNowMs(unlockHighWaterMs, System.currentTimeMillis())

    /** 有效节流剩余（墙钟高水位与进程内单调钟取大）：回拨墙钟不能提前到期，前跳墙钟也不能跳过单调下限。 */
    private fun effectiveThrottleRemainingLocked(): Long = synchronized(lock) {
        UnlockThrottle.effectiveRemainingMs(
            unlockNextAllowedAtMs,
            System.currentTimeMillis(),
            unlockHighWaterMs,
            unlockMonotonicAnchorMs,
            android.os.SystemClock.elapsedRealtime(),
            unlockMonotonicDelayMs
        )
    }

    /** 节流剩余毫秒（高水位口径）：界面文案秒数据此向上取整，与实际等待一致。 */
    fun unlockRemainingMs(): Long = effectiveThrottleRemainingLocked()

    /** 节流剩余秒数（向上取整）：UnlockThrottle 为 internal，界面经此公开口径取文案秒数，避免跨包可见性编译失败。 */
    fun unlockRemainingSeconds(): Long = UnlockThrottle.remainingSecondsCeil(unlockRemainingMs())

    /** 第386批：解锁错误句剩余自由试错次数口径的前置量（阈值与当前连续失败数只读暴露给界面拼文案，节流判定仍只走 VaultManager 内部锁）。 */
    fun unlockFreeFailureLimit(): Int = UnlockThrottle.FREE_FAILURES

    fun unlockConsecutiveFailures(): Int = unlockFailureCount.coerceAtLeast(0)

    private fun loadThrottleLocked() {
        val f = throttleFile
        if (!f.exists()) {
            // 第180批：无节流文件按全新计数（与既有行为一致），不清已加载的内存计数供损坏回退对比。
            unlockFailureCount = 0
            unlockNextAllowedAtMs = 0L
            unlockHighWaterMs = 0L
            return
        }
        try {
            val obj = org.json.JSONObject(f.readText(Charsets.UTF_8))
            unlockFailureCount = obj.optInt("failures", 0).coerceAtLeast(0)
            unlockNextAllowedAtMs = obj.optLong("nextAllowedAtMs", 0L).coerceAtLeast(0L)
            unlockHighWaterMs = UnlockThrottle.highWaterMs(UnlockThrottle.recoveredHighWaterMs(obj.optLong("highWaterAtMs", 0L).coerceAtLeast(0L), unlockNextAllowedAtMs), System.currentTimeMillis())
        } catch (e: Exception) {
            // 第167批：节流文件损坏时保留当前内存计数与到期时间（不静默清零绕过节流；与 PasscodeInputRules 同口径）。
            // 第180批：前置清零会使此回退恒为零而失效，故先读文件、读失败才走回退（保留进入本函数前的内存值）。
            val kept = PasscodeInputRules.throttleFallbackOnParseFailure(unlockFailureCount, unlockNextAllowedAtMs, unlockHighWaterMs)
            unlockFailureCount = kept.first; unlockNextAllowedAtMs = kept.second; unlockHighWaterMs = kept.third
        }
    }

    private fun persistThrottleLocked() {
        unlockHighWaterMs = UnlockThrottle.highWaterMs(unlockHighWaterMs, System.currentTimeMillis())
        val json = org.json.JSONObject()
            .put("failures", unlockFailureCount)
            .put("nextAllowedAtMs", unlockNextAllowedAtMs)
            .put("highWaterAtMs", unlockHighWaterMs)
            .toString()
        runCatching { writeAtomically(throttleFile, json.toByteArray(Charsets.UTF_8)) }
    }

    /** 一次解锁失败：累计连续失败次数并按策略设置退避到期时间，落盘持久化。 */
    private fun recordUnlockFailureLocked() {
        unlockFailureCount += 1
        val delay = UnlockThrottle.delayAfterFailure(unlockFailureCount)
        // 基线用高水位时刻：墙钟被回拨后新失败的到期时间仍不早于历史最高时刻+退避；
        // 第180批：回拨期间多次失败时到期时间须随失败次数单调前进，避免退避档位保持不变而到期原地不动。
        unlockHighWaterMs = UnlockThrottle.highWaterMs(unlockHighWaterMs, System.currentTimeMillis())
        unlockNextAllowedAtMs = UnlockThrottle.nextAllowedAfterFailure(unlockNextAllowedAtMs, unlockHighWaterMs, delay)
        // 第222批：同步记单调锚点（进程内）。退避跨档时锚点随本次失败刷新，单调剩余以本次 delay 为准。
        if (UnlockThrottle.shouldAnchorMonotonic(delay)) {
            unlockMonotonicAnchorMs = android.os.SystemClock.elapsedRealtime()
            unlockMonotonicDelayMs = delay
        } else {
            unlockMonotonicAnchorMs = 0L
            unlockMonotonicDelayMs = 0L
        }
        // 第180批：到期时间已按高水位前进，但高水位本身仍只取真实历史最高墙钟（不抬到期时间），
        // 否则 effectiveNow 会追上到期时间使剩余等待归零、节流被架空；下次失败依靠到期时间取大单调前进独立保底。
        persistThrottleLocked()
    }

    private fun clearThrottleLocked() {
        unlockFailureCount = 0
        unlockNextAllowedAtMs = 0L
        unlockHighWaterMs = 0L
        // 第222批：清除锚点，避免成功解锁或改暗码后旧锚点继续保底锁住下一次正常解锁。
        unlockMonotonicAnchorMs = 0L
        unlockMonotonicDelayMs = 0L
        runCatching { throttleFile.delete() }
    }

    // ---- 解锁安全记录（第 64 批：仅时间/结果/连续失败次数，永不记录暗码） ----
    private val unlockLogFile: File get() = File(vaultDir, UNLOCK_LOG_FILE)

    @Volatile
    private var unlockLogRecords: List<UnlockAuditLog.Record> = emptyList()

    @Volatile
    var lastUnlockHadFailureSinceLastSuccess: Boolean = false
        private set

    fun unlockAuditRecords(): List<UnlockAuditLog.Record> = synchronized(lock) { unlockLogRecords }

    fun clearUnlockAuditRecords(): Boolean = synchronized(lock) {
        unlockLogRecords = UnlockAuditLog.cleared()
        runCatching { unlockLogFile.delete() }
        true
    }

    private fun loadUnlockLogLocked() {
        unlockLogRecords = emptyList()
        val f = unlockLogFile
        if (!f.exists()) return
        try {
            val arr = org.json.JSONArray(f.readText(Charsets.UTF_8))
            val out = ArrayList<UnlockAuditLog.Record>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(UnlockAuditLog.sanitize(o.optLong("t", 0L), o.optString("r", ""), o.optInt("f", 0)))
            }
            unlockLogRecords = UnlockAuditLog.trim(out)
        } catch (e: Exception) {
            unlockLogRecords = emptyList()
        }
    }

    private fun persistUnlockLogLocked() {
        val arr = org.json.JSONArray()
        for (rec in unlockLogRecords) {
            arr.put(org.json.JSONObject().put("t", rec.atMs).put("r", rec.result).put("f", rec.consecutiveFailures))
        }
        runCatching { writeAtomically(unlockLogFile, arr.toString().toByteArray(Charsets.UTF_8)) }
    }

    private fun recordUnlockAttemptLocked(result: String, consecutiveFailures: Int) {
        val rec = UnlockAuditLog.Record(System.currentTimeMillis(), result, consecutiveFailures.coerceAtLeast(0))
        unlockLogRecords = UnlockAuditLog.append(unlockLogRecords, rec)
        persistUnlockLogLocked()
    }

    /** 本次成功前（不含本次成功记录）自上次成功以来是否有失败：成功分支在写入本次成功记录前判定。 */
    private fun failureSinceLastSuccessBeforeSuccessLocked(): Boolean =
        UnlockAuditLog.hasFailureSinceLastSuccess(unlockLogRecords)

    // ---- 会话 ----

    /** 保险箱界面（VaultActivity）的在屏计数：为 0 时开始 60 秒自动上锁倒计时。 */
    private var vaultUiCount = 0

    override fun onVaultUiStarted() {
        synchronized(lock) {
            // 第180批：计数自愈——若计数曾因异常路径遗留为负或未归零的残留，归零后重新进入按首次进入处理，
            // 保证自动上锁倒计时取消与导入后上锁取消不被残留计数吞掉。
            if (vaultUiCount < 0) vaultUiCount = 0
            vaultUiCount++
            if (vaultUiCount == 1) {
                cancelScheduledLockLocked(true)
                // 用户在导入收尾前重新进入了保险箱界面：取消“导入结束后上锁”的延迟动作
                lockAfterIngest = false
            }
        }
    }

    override fun onVaultUiStopped() {
        synchronized(lock) {
            if (vaultUiCount > 0) vaultUiCount--
            if (vaultUiCount == 0) {
                scheduleLockLocked()
            }
        }
    }

    private var autoLockGeneration: Long = 0L
    private var scheduledAutoLockGeneration: Long = -1L

    private fun scheduleLockLocked() {
        // 仅当保险箱界面都不在屏且没有导入进行中时才启动自动上锁倒计时（判定见 VaultAutoLock.shouldScheduleLock）
        val rawSec = autoLockDelayMs()?.let { it / 1000L } ?: 0L
        if (VaultAutoLock.shouldScheduleLock(rawSec, _unlocked.value, ingestRunning, vaultUiCount)) {
            mainHandler.removeCallbacks(lockRunnable)
            autoLockGeneration = VaultAutoLock.nextGenerationAfterStop(autoLockGeneration)
            scheduledAutoLockGeneration = autoLockGeneration
            val gen = autoLockGeneration
            autoLockDelayMs()?.let { mainHandler.postDelayed({ fireScheduledLock(gen) }, it) }
        }
    }

    private fun fireScheduledLock(gen: Long) {
        synchronized(lock) {
            if (!VaultAutoLock.shouldFireScheduledLock(gen, autoLockGeneration, _unlocked.value, ingestRunning, vaultUiCount)) return
            scheduledAutoLockGeneration = -1L
        }
        lock()
    }

    private fun cancelScheduledLockLocked(recordGeneration: Boolean) {
        mainHandler.removeCallbacks(lockRunnable)
        if (recordGeneration) {
            autoLockGeneration = VaultAutoLock.nextGenerationAfterStart(autoLockGeneration)
            scheduledAutoLockGeneration = -1L
        }
    }

    /** 最近一次创建保险箱是否因设备内存不足失败。 */
    @Volatile
    var lastCreateOutOfMemory: Boolean = false
        private set

    fun createVault(passcode: String): Boolean = synchronized(lock) {
        lastCreateOutOfMemory = false
        if (headerFile.exists()) return false
        if (!isValidPasscode(passcode)) return false
        // 先写空的加密索引，最后写 header 作为“创建成功”的提交点：
        // 任一步失败（含 Argon2 阶段内存不足）都清理已写文件，避免留下半初始化保险箱
        var wroteIndex = false
        var wroteHeader = false
        var newMasterKey: ByteArray? = null
        fun rollback() {
            runCatching { if (wroteHeader || headerFile.exists()) headerFile.delete() }
            runCatching { if (wroteIndex) indexFile.delete() }
            newMasterKey?.fill(0)
            header = null
            masterKey = null
            index = null
            _hasVault.value = false
            _unlocked.value = false
        }
        try {
            vaultDir.mkdirs()
            blobsDir.mkdirs()
            val (newHeader, mk) = VaultHeader.create(passcode)
            newMasterKey = mk
            val newIndex = VaultIndex()
            val sealed = VaultCrypto.seal(mk, newIndex.toJson().toByteArray(Charsets.UTF_8), INDEX_AAD)
            writeAtomically(indexFile, sealed)
            wroteIndex = true
            writeAtomically(headerFile, newHeader.toJson().toByteArray(Charsets.UTF_8))
            wroteHeader = true
            // 新保险箱索引为空：清理 blobs 目录里可能残留的旧密文
            runCatching { blobsDir.listFiles()?.forEach { it.delete() } }
            clearThrottleLocked()
            unlockLogRecords = UnlockAuditLog.cleared()
            runCatching { unlockLogFile.delete() }
            header = newHeader
            masterKey = mk
            index = newIndex
            _hasVault.value = true
            _unlocked.value = true
            mainHandler.removeCallbacks(lockRunnable)
            bump()
            VaultMetadataCiphers.notifyUnlocked()
            true
        } catch (e: VaultUnsupportedException) {
            rollback()
            lastCreateOutOfMemory = true
            false
        } catch (e: OutOfMemoryError) {
            rollback()
            lastCreateOutOfMemory = true
            false
        } catch (e: Exception) {
            rollback()
            false
        }
    }

    /**
     * 修改暗码：已解锁时保持会话（主密钥不变，只换头部包裹），但仍须验证旧暗码。
     * 顺序：节流检查 -> 新暗码长度/与旧相同（纯校验，不触盘、不计节流）-> unwrap 旧暗码校验（错计节流，与解锁同一计数；
     * 成功清节流）-> 新 salt+现有 Argon2 参数派生新 KEK 重包裹同一主密钥 -> writeAtomically 原子替换 vault.json。
     * 写盘失败时旧头部完好、内存 header/masterKey 不变；成功后内存 header 同步替换，当前会话继续可用。
     * 本函数会做两次 Argon2 派生，调用方必须在后台线程调用。
     */
    fun changePasscode(oldPasscode: String, newPasscode: String): VaultChangePasscodeResult = synchronized(lock) {
        val currentHeader = header ?: return VaultChangePasscodeResult.NOT_UNLOCKED_OR_NO_VAULT
        val mk = masterKey ?: return VaultChangePasscodeResult.NOT_UNLOCKED_OR_NO_VAULT
        if (!_unlocked.value) return VaultChangePasscodeResult.NOT_UNLOCKED_OR_NO_VAULT
        if (effectiveThrottleRemainingLocked() > 0) {
            return VaultChangePasscodeResult.TOO_MANY_ATTEMPTS
        }
        if (!PasscodeChange.isValidNew(newPasscode)) return VaultChangePasscodeResult.NEW_TOO_SHORT
        if (oldPasscode == newPasscode) return VaultChangePasscodeResult.SAME_AS_OLD
        val unwrapped = try {
            VaultHeader.unwrapMasterKey(currentHeader, oldPasscode)
        } catch (e: VaultUnsupportedException) {
            return VaultChangePasscodeResult.WRITE_FAILED
        } catch (e: Exception) {
            return VaultChangePasscodeResult.WRITE_FAILED
        }
        if (unwrapped == null) {
            recordUnlockFailureLocked()
            return VaultChangePasscodeResult.WRONG_OLD_PASSCODE
        }
        // unwrap 成功即证明旧暗码正确：与被包裹的主密钥比对应一致（不一致视为头部损坏，拒绝继续）
        fun bytesEqual(a: ByteArray, b: ByteArray): Boolean {
            if (a.size != b.size) return false
            var diff = 0
            for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
            return diff == 0
        }
        if (!bytesEqual(unwrapped, mk)) {
            unwrapped.fill(0)
            return VaultChangePasscodeResult.WRITE_FAILED
        }
        unwrapped.fill(0)
        val newHeader = try {
            VaultHeader.rewrapMasterKey(currentHeader, mk, newPasscode)
        } catch (e: Exception) {
            return VaultChangePasscodeResult.WRITE_FAILED
        }
        try {
            writeAtomically(headerFile, newHeader.toJson().toByteArray(Charsets.UTF_8))
        } catch (e: Exception) {
            return VaultChangePasscodeResult.WRITE_FAILED
        }
        header = newHeader
        clearThrottleLocked()
        VaultChangePasscodeResult.SUCCESS
    }

    /** 最近一次解锁失败的原因（暗码错误 / 数据损坏 / 参数不支持 / 内存不足）。 */
    @Volatile
    var lastUnlockError: VaultUnlockError = VaultUnlockError.NONE
        private set

    /** 尝试用暗码解锁；暗码错误返回 false（不改变状态）。节流期内直接拒绝并设置 TOO_MANY_ATTEMPTS。 */
    fun unlock(passcode: String): Boolean = synchronized(lock) {
        lastUnlockError = VaultUnlockError.NONE
        if (effectiveThrottleRemainingLocked() > 0) {
            lastUnlockError = VaultUnlockError.TOO_MANY_ATTEMPTS
            recordUnlockAttemptLocked(UnlockAuditLog.RESULT_TOO_MANY_ATTEMPTS, unlockFailureCount)
            return false
        }
        val currentHeader = header ?: if (!headerFile.exists()) {
            return false
        } else {
            try {
                loadHeaderLocked()
            } catch (e: VaultUnsupportedException) {
                lastUnlockError = VaultUnlockError.UNSUPPORTED
                return false
            } catch (e: Exception) {
                lastUnlockError = VaultUnlockError.CORRUPTED
                return false
            }
        }
        val mk = try {
            VaultHeader.unwrapMasterKey(currentHeader, passcode)
        } catch (e: VaultUnsupportedException) {
            lastUnlockError = VaultUnlockError.OUT_OF_MEMORY
            return false
        } catch (e: Exception) {
            lastUnlockError = VaultUnlockError.CORRUPTED
            return false
        } ?: run {
            // 暗码错误（或头部被篡改致 unwrap 失败）：计入连续失败并按策略退避后落盘
            recordUnlockFailureLocked()
            recordUnlockAttemptLocked(UnlockAuditLog.RESULT_WRONG_PASSCODE, unlockFailureCount)
            lastUnlockError = VaultUnlockError.WRONG_PASSCODE
            return false
        }
        if (_unlocked.value) {
            mk.fill(0)
            return true
        }
        val loadedIndex = try {
            loadIndexLocked(mk)
        } catch (e: Exception) {
            mk.fill(0)
            lastUnlockError = VaultUnlockError.CORRUPTED
            return false
        } catch (e: OutOfMemoryError) {
            mk.fill(0)
            lastUnlockError = VaultUnlockError.OUT_OF_MEMORY
            return false
        }
        // 索引已成功解密：清理不属于任何索引节点的孤儿密文（异常退出/中断导入遗留）
        cleanupOrphanBlobsLocked(loadedIndex)
        lastUnlockHadFailureSinceLastSuccess = failureSinceLastSuccessBeforeSuccessLocked()
        runCatching { recordUnlockAttemptLocked(UnlockAuditLog.RESULT_SUCCESS, 0) }
        clearThrottleLocked()
        header = currentHeader
        masterKey = mk
        index = loadedIndex
        _unlocked.value = true
        mainHandler.removeCallbacks(lockRunnable)
        bump()
        VaultMetadataCiphers.notifyUnlocked()
        runCatching { purgeExpiredTrash() }
        VaultCacheHooks.onExpiredTrashPurged(appContext!!)
        true
    }

    fun lock() {
        synchronized(lock) {
            if (ingestRunning) {
                // 导入进行中：请求取消，并在导入收尾时统一上锁
                ingestCancelRequested = true
                lockAfterIngest = true
                mainHandler.removeCallbacks(lockRunnable)
                return
            }
            lockLocked()
        }
    }

    private fun lockLocked() {
        mainHandler.removeCallbacks(lockRunnable)
        // 注意顺序（第 91 批核查结论，勿轻易调换）：媒体库 onVaultLocked 在 notifyLocked 回调里
        // 需要用主密钥把内存明文标题补加密后再清内存，因此 metadata 通知必须在主密钥清零之前；
        // 而本函数当前先清主密钥——媒体库补加密走的是 VaultMetadataCiphers.seal（同步读 masterKey），
        // 若主密钥已清零则补加密会得 null，靠 vaultTitleCipher 中已落盘/已缓存的密文恢复。
        // 该既有顺序在正常上锁路径上长期成立（解锁时已 seal 缓存标题密文），本批不改其顺序，
        // 仅确保备份导入同样走本函数而非自创清密钥路径（见 applyBackupImport）。
        masterKey?.fill(0)
        masterKey = null
        index = null
        // 由组合根注册的缓存处理器同步清内存并递增代次，再在后台线程清理旧代次磁盘缓存：
        // 避免“上锁后立即重新解锁并打开漫画”时，滞后的清理线程把新代次缓存误当旧缓存删除
        runCatching {
            VaultCacheHooks.onBeforeLock(appContext)?.let(::cleanupCacheAsync)
        }
        if (_unlocked.value) {
            _unlocked.value = false
            bump()
            VaultMetadataCiphers.notifyLocked()
        }
    }

    private fun cleanupCacheAsync(block: () -> Unit) {
        Thread({ runCatching { block() } }, "VaultCacheCleanup").apply { isDaemon = true }.start()
    }

    // ---- 查询 ----

    override fun listChildren(parentId: String?): List<VaultNode> = synchronized(lock) {
        index?.children(parentId) ?: emptyList()
    }

    /** 从根到 parentId 的节点链（不含根自身）；parentId 为 null 时返回空。 */
    fun path(parentId: String?): List<VaultNode> = synchronized(lock) {
        val idx = index ?: return emptyList()
        var current = parentId?.let { idx.get(it) }
        val result = mutableListOf<VaultNode>()
        while (current != null) {
            result.add(0, current)
            current = current.parentId?.let { idx.get(it) }
        }
        result
    }

    /**
     * 节点是否仍在加密索引内（含回收站节点）：供组合根孤儿登记自愈确证存在性
     * （第481批）。回收站节点返回 true 故登记不算孤儿；锁定态 index 为空返回 false，
     * 调用方必须先确认已解锁再据此清理（锁定态绝不按不存在清理，零误伤）。
     */
    fun existsInIndex(id: String): Boolean = synchronized(lock) {
        val idx = index ?: return false
        idx.get(id) != null
    }

    override fun findNode(id: String): VaultNode? = synchronized(lock) {
        val idx = index ?: return null
        val n = idx.get(id) ?: return null
        if (idx.inTrash(n)) null else n
    }

    // 第130批：导出预检用子树总字节（文件为自身 size，文件夹为其子树文件总和；只读元数据）。
    fun exportSubtreeBytes(nodeId: String): Long = synchronized(lock) {
        val idx = index ?: return 0L
        val node = idx.get(nodeId) ?: return 0L
        if (!node.isDirectory) return node.size.coerceAtLeast(0L)
        VaultTrash.subtreeStats(idx.allNodes(), nodeId).bytes
    }

    @Volatile private var lastExportFailure: String? = null

    fun consumeLastExportFailure(): String? {
        val value = lastExportFailure
        lastExportFailure = null
        return value
    }

    /** 当前索引内全部节点快照（供媒体库扫描媒体文件用）。 */
    override fun listAllNodes(): List<VaultNode> = synchronized(lock) { index?.activeNodes() ?: emptyList() }

    fun fileCount(): Int = synchronized(lock) { index?.fileCount() ?: 0 }
    fun folderCount(): Int = synchronized(lock) { index?.folderCount() ?: 0 }
    fun totalSize(): Long = synchronized(lock) { index?.totalSize() ?: 0L }

    /**
     * 保险箱容量统计（口径见 VaultStatsCalc）：明文大小为节点 size 之和；
     * 密文体积为 b/ 目录下实际 .bin 文件长度之和（枚举通常很快）。
     * 锁定/无索引时返回 null，界面据此不展示任何数字。
     */
    /**
     * 完整性校验（只读，绝不修改索引/blob/头部）：遍历索引文件节点，逐个打开加密 blob 做流式解密
     * （只数解密字节、内容丢弃不写盘），核对字节数与节点记录 size；目录节点只做父子引用完整性
     * （孤儿判定见 VaultIntegrity.orphanIssues）。
     * 取消/上锁：每个文件开始前检查 isCancelled() 与锁态（锁态在全局锁内复核且主密钥在此处只用拷贝，
     * 上锁后拷贝立即清零并返回 NotUnlocked，不用已清零主密钥继续解密）。全程在调用方后台线程执行，
     * 不持有全局锁做长解密——每文件用 masterKeyCopyLocked() 拷贝，校验后清零拷贝。
     */
    fun verifyIntegrity(
        onProgress: (VaultVerifyProgress) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): VaultIntegrity.Result {
        val snapshot: List<VaultNode>
        synchronized(lock) {
            if (!_unlocked.value || masterKey == null || index == null) return VaultIntegrity.Result.NotUnlocked
            snapshot = index!!.activeNodes()
        }
        val files = snapshot.filter { !it.isDirectory }
        val orphanIssues = VaultIntegrity.orphanIssues(snapshot.map { IntegrityNodeView(it.id, it.parentId, it.name, it.isDirectory) })
        val fileIssues = mutableListOf<VaultIntegrity.Issue>()
        val buffer = ByteArray(64 * 1024)
        var checked = 0
        for (node in files) {
            onProgress(VaultVerifyProgress(checked, files.size, node.name))
            if (isCancelled()) {
                return VaultIntegrity.Result.Cancelled(checked, files.size, fileIssues + orphanIssues)
            }
            val outcome: VaultIntegrity.FileOutcome
            // 每文件在全局锁内取主密钥拷贝与节点最新快照；已上锁则安全中止（拷贝清零后绝不再用）
            val mkCopy: ByteArray?
            synchronized(lock) { mkCopy = if (_unlocked.value) masterKey?.copyOf() else null }
            if (mkCopy == null) return VaultIntegrity.Result.NotUnlocked
            outcome = try {
                verifyOneFile(node, mkCopy, buffer)
            } finally { mkCopy.fill(0) }
            buffer.fill(0)
            VaultIntegrity.issueOf(node.name, outcome)?.let(fileIssues::add)
            checked++
        }
        onProgress(VaultVerifyProgress(checked, files.size, ""))
        return VaultIntegrity.summarize(checked, fileIssues, orphanIssues)
    }

    private fun verifyOneFile(node: VaultNode, mkCopy: ByteArray, buffer: ByteArray): VaultIntegrity.FileOutcome {
        val blob = File(blobsDir, "${node.id}.bin")
        if (!blob.exists()) return VaultIntegrity.FileOutcome.BlobMissing
        val wrapped = node.wrappedKey ?: return VaultIntegrity.FileOutcome.DecryptFailed
        val dek = try {
            VaultCrypto.open(mkCopy, wrapped, "$DEK_AAD_PREFIX${node.id}".toByteArray())
        } catch (e: Exception) {
            return VaultIntegrity.FileOutcome.DecryptFailed
        }
        // reader.close() 会清零 dek，此处登记 finally 兜底（重复 fill 无害）
        var actual = 0L
        return try {
            val chunkSize = header?.chunkSize ?: VaultCrypto.DEFAULT_CHUNK_SIZE
            VaultFileReader(blob, dek, node.size, chunkSize).use { reader ->
                // VaultFileReader.read 是 ContentReader 的按位置读签名 (position, buffer, offset, length)
                var pos = 0L
                while (true) {
                    val n = reader.read(pos, buffer, 0, buffer.size)
                    if (n <= 0) break
                    pos += n.toLong()
                    actual += n.toLong()
                }
            }
            // 密文长度应与明文分块数严格对应（末块可短）；多/少字节视为大小不一致（解密已通过认证）
            val fullChunks = node.size / chunkSize
            val rem = node.size % chunkSize
            val expectedCipher = fullChunks * (chunkSize + VaultCrypto.TAG_BYTES) + if (rem > 0) rem + VaultCrypto.TAG_BYTES else 0L
            if (blob.length() != expectedCipher) {
                VaultIntegrity.FileOutcome.SizeMismatch(actualBytes = actual, expectedBytes = node.size)
            } else {
                VaultIntegrity.sizeOutcome(actual, node.size)
            }
        } catch (e: Exception) {
            VaultIntegrity.FileOutcome.DecryptFailed
        } finally {
            dek.fill(0)
        }
    }

    /** 空间分析纯逻辑入口（第 68 批）：只读索引元数据，不解密 blob；锁定/无索引返回 null。回收站条目单列标记。 */
    fun spaceAnalysis(): VaultSpaceAnalysis.Report? = synchronized(lock) {
        val idx = index ?: return null
        val entries = idx.allNodes().map { node -> VaultSpaceAnalysis.entryOf(node, idx.inTrash(node)) }
        VaultSpaceAnalysis.analyze(entries)
    }

    fun stats(): VaultStats? = synchronized(lock) {
        val idx = index ?: return null
        val nodes = idx.activeNodes()
        val referenced = nodes.filter { !it.isDirectory }.map { it.id }.toSet()
        val lengths = HashMap<String, Long>()
        runCatching {
            blobsDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".bin")) {
                    val id = f.name.removeSuffix(".bin")
                    if (id in referenced) lengths[id] = f.length()
                }
            }
        }
        VaultStatsCalc.compute(nodes, VaultStatsCalc.ciphertextFromLengths(lengths))
    }

    // ---- 修改 ----

    fun createDirectory(parentId: String?, rawName: String): Boolean = synchronized(lock) {
        val idx = index ?: return false
        // 第476批：校验父目录存在且为活动文件夹（与创建时 currentDirId 必为活动目录的界面口径对齐）。
        // 旧实现不查父：父节点不存在或父在回收站时仍建出目录，磁盘索引留一条父子链断裂的
        // 孤儿节点——findNode 判在回收站/活动列表不显示、且无入口可达，属静默数据残留。
        if (parentId != null) {
            val parent = idx.get(parentId) ?: return false
            if (!parent.isDirectory || idx.inTrash(parent)) return false
        }
        val name = rawName.trim()
        // 第147批：与保险箱批量重命名（VaultBatchRename.isValidName）同口径补控制字符/纯空白拦截：
        // 原仅判空串/保留名/斜杠，含 tab/换行的名字直入库；且对话框 isNotBlank 已拦纯空白，此处后端兜底。
        // 第200批：补 255 UTF-8 字节上限（与本地 FileNameRules 及保险箱批量重命名同口径），原无长度校验超长名直入库
        // 第314批：尾随点号拒绝与本地单名校验同口径（委托 FileNameRules.isReservedName）
        if (name.isEmpty() || me.zhanghai.android.files.util.FileNameRules.isReservedName(name) || name.contains('/') || name.contains('\\') || name.any { it.code < 0x20 } || name.toByteArray(Charsets.UTF_8).size > 255) return false
        val node = VaultNode(
            UUID.randomUUID().toString(), parentId, idx.uniqueName(parentId, name),
            true, 0L, System.currentTimeMillis(), null
        )
        idx.add(node)
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            // 保存失败：回滚内存节点，保持内存与磁盘一致
            idx.removeSingle(node.id)
            return false
        }
        bump()
        true
    }

    fun rename(nodeId: String, rawName: String): VaultRenameResult = synchronized(lock) {
        val idx = index ?: return VaultRenameResult(VaultRenameStatus.INVALID, "")
        val node = idx.get(nodeId) ?: return VaultRenameResult(VaultRenameStatus.INVALID, "")
        // 第475批：回收站内节点不可重命名（与 togglePin/batchEditTagsAndNote 同口径拒回收站节点）。
        // 旧实现无此守卫：在回收站顶层项改名后恢复时新名会被 uniqueRestoreName 避让/覆盖口径处理，
        // 且子树子文件改名会把 trashedAt==0 的子节点改名落盘，与回收站语义不一致；一律 INVALID 不改动。
        if (idx.inTrash(node)) return VaultRenameResult(VaultRenameStatus.INVALID, node.name)
        val name = rawName.trim()
        // 第 159 批：与 createDirectory 及 VaultBatchRename.isValidName 同口径补控制字符与反斜杠拦截，
        // 此前多行粘贴（换行/tab）直入库或仅靠对话框提示，粘贴两行文本得到含换行脏名。
        // 第200批：同 createDirectory 补 255 UTF-8 字节上限，避免重命名到超长名后导出到本地才失败
        // 第314批：尾随点号拒绝与本地单名校验同口径（委托 FileNameRules.isReservedName）
        if (name.isEmpty() || me.zhanghai.android.files.util.FileNameRules.isReservedName(name) || name.contains('/') || name.contains('\\') || name.any { it.code < 0x20 } || name.toByteArray(Charsets.UTF_8).size > 255) {
            return VaultRenameResult(VaultRenameStatus.INVALID, node.name)
        }
        // 名称未变化：不改名也不追加编号
        if (name == node.name) return VaultRenameResult(VaultRenameStatus.UNCHANGED, node.name)
        // 重名检测时排除节点自身，只有与「其他」同级节点重名才追加编号
        val unique = idx.uniqueName(node.parentId, name, excludeNodeId = nodeId)
        if (unique == node.name) {
            // 目标名称与同级其他节点冲突，且自动编号结果恰好等于当前名称：
            // 不能假报“已重命名”，明确返回冲突且不改动
            return VaultRenameResult(VaultRenameStatus.CONFLICT, node.name)
        }
        val oldName = node.name
        idx.rename(nodeId, unique)
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            idx.rename(nodeId, oldName)
            return VaultRenameResult(VaultRenameStatus.FAILED, oldName)
        }
        // 第479批：落盘成功后通知组合根同步媒体库标题（vault 层不直连 library；失败回滚路径不通知）
        runCatching { VaultCacheHooks.onVaultNodeRenamed(appContext, nodeId, oldName, unique) }
        bump()
        VaultRenameResult(VaultRenameStatus.RENAMED, unique)
    }

    /**
     * 批量重命名预览（第 70 批）：只读索引元数据组装条目与同目录现有名，回收站条目标记 TRASH、
     * 不参与执行。existingNamesByParent 为各相关父目录的全部活跃同级名称（含被选条目自身旧名）。
     */
    fun batchRenamePreview(nodeIds: List<String>, rule: VaultBatchRename.Rule): VaultBatchRename.Preview? =
        synchronized(lock) { batchRenamePreviewLocked(nodeIds, rule) }

    private fun batchRenamePreviewLocked(nodeIds: List<String>, rule: VaultBatchRename.Rule): VaultBatchRename.Preview? {
        val idx = index ?: return null
        val items = ArrayList<VaultBatchRename.Item>()
        val parents = LinkedHashSet<String?>()
        for (id in nodeIds) {
            val node = idx.get(id) ?: continue
            items.add(VaultBatchRename.Item(node.id, node.parentId, node.name, node.isDirectory, idx.inTrash(node)))
            parents.add(node.parentId)
        }
        if (items.isEmpty()) return VaultBatchRename.Preview(VaultBatchRename.normalizeRule(rule), emptyList())
        val existing = HashMap<String?, Set<String>>()
        for (parentId in parents) {
            existing[parentId] = idx.allNodes().filter { it.parentId == parentId && !idx.inTrash(it) }.map { it.name }.toSet()
        }
        return VaultBatchRename.preview(items, existing, rule)
    }

    /**
     * 批量重命名执行（第 70 批）：在锁内重新预览校验（界面预览仅展示，最终以此为准）；
     * 任一条目被拦截（含回收站、重名冲突、名称无效）整批拒绝不改动；全部通过后一次 saveIndexLocked，
     * 保存失败回滚内存索引快照并返回 false。名称未变化的条目跳过计数。返回已改名条目数，失败 -1。
     */
    fun batchRename(nodeIds: List<String>, rule: VaultBatchRename.Rule): Int = synchronized(lock) {
        val idx = index ?: return -1
        val preview = batchRenamePreviewLocked(nodeIds, rule)
        if (preview == null || preview.hasBlock || preview.items.isEmpty()) return -1
        val snapshot = try {
            VaultIndex.fromJson(idx.toJson())
        } catch (e: Throwable) {
            return -1
        }
        var changed = 0
        val renamedPairs = ArrayList<Triple<String, String, String>>()
        for (entry in preview.items) {
            if (entry.newName != entry.item.oldName) {
                idx.rename(entry.item.id, entry.newName)
                renamedPairs.add(Triple(entry.item.id, entry.item.oldName, entry.newName))
                changed++
            }
        }
        if (changed == 0) return 0
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            index = snapshot
            return -1
        }
        // 第479批：整批落盘成功后逐条通知组合根同步媒体库标题（回滚路径不通知）
        runCatching { for ((id, oldName, newName) in renamedPairs) VaultCacheHooks.onVaultNodeRenamed(appContext, id, oldName, newName) }
        bump()
        changed
    }

    /** 置顶/取消置顶（第 66 批）：切换 pinnedAt 并保存索引，失败回滚内存值与磁盘一致；回收站条目不可置顶。 */
    fun togglePin(nodeId: String): Boolean = synchronized(lock) {
        val idx = index ?: return false
        val node = idx.get(nodeId) ?: return false
        if (idx.inTrash(node)) return false
        val old = node.pinnedAt
        val next = VaultPin.toggleStamp(old, System.currentTimeMillis())
        idx.setPinnedAt(nodeId, next)
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            idx.setPinnedAt(nodeId, old)
            return false
        }
        bump()
        true
    }

    /**
     * 把节点移动到保险箱内的目标文件夹（targetParentId 为 null 表示根目录）。
     * 不能移动到自身或其子目录；目标位置重名时自动追加编号。
     */
    fun move(nodeId: String, targetParentId: String?): Boolean = synchronized(lock) {
        val idx = index ?: return false
        val node = idx.get(nodeId) ?: return false
        // 第475批：回收站双向守卫。源在回收站（顶层或子树内）不可移出——旧实现会把顶层项
        // 的 parentId 改到活动目录但 trashedAt 仍在，节点既不在活动列表也不在回收站列表、
        // 无法 restoreFromTrash 恢复成孤儿；目标是回收站内文件夹亦不可移入——旧实现把活动
        // 节点挂到回收站子树下，文件夹被 purgeTrashItem 递归删除时会连带永久删除该文件。
        if (idx.inTrash(node)) return false
        if (node.parentId == targetParentId) return false
        if (targetParentId != null) {
            val target = idx.get(targetParentId) ?: return false
            if (!target.isDirectory) return false
            if (idx.inTrash(target)) return false
            // 禁止移入自身或自身的子目录
            var current: VaultNode? = target
            while (current != null) {
                if (current.id == nodeId) return false
                current = current.parentId?.let { idx.get(it) }
            }
        }
        val unique = idx.uniqueName(targetParentId, node.name)
        val oldParentId = node.parentId
        val oldName = node.name
        idx.move(nodeId, targetParentId, unique)
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            idx.move(nodeId, oldParentId, oldName)
            return false
        }
        bump()
        true
    }

    /**
     * 批量把节点移动到保险箱内的目标文件夹（targetParentId 为 null 表示根目录）。
     * 整批只落盘一次：保存索引失败时用快照整体回滚，返回 failed=true。
     * 跳过：节点不存在、本来就在目标文件夹、目标位于被选节点自身或其子目录；
     * 若某个被选节点是另一个被选节点的祖先，则只移动祖先（子节点随祖先一起移动）。
     * 目标位置重名时逐个自动追加编号。
     */
    fun moveMany(nodeIds: List<String>, targetParentId: String?): VaultMoveResult = synchronized(lock) {
        val idx = index ?: return VaultMoveResult(0, emptyList(), failed = true)
        val uniqueIds = nodeIds.distinct()
        if (uniqueIds.isEmpty()) return VaultMoveResult(0, emptyList())
        if (targetParentId != null) {
            val target = idx.get(targetParentId)
            if (target == null || !target.isDirectory) {
                return VaultMoveResult(0, emptyList(), failed = true)
            }
        }
        fun isInSubtree(targetId: String?, rootId: String): Boolean {
            var current = targetId?.let { idx.get(it) }
            while (current != null) {
                if (current.id == rootId) return true
                current = current.parentId?.let { idx.get(it) }
            }
            return false
        }
        // 第475批：与单项 move 同口径——被选节点或目标在回收站时整批拒绝不修改数据
        // （目标为回收站内文件夹时若放行，活动节点会被挂进回收站子树，随后 purge 时连带删除）。
        if (targetParentId != null) {
            val targetNode = idx.get(targetParentId) ?: return VaultMoveResult(0, emptyList(), failed = true)
            if (idx.inTrash(targetNode)) return VaultMoveResult(0, emptyList(), failed = true)
        }
        if (uniqueIds.any { id -> idx.get(id)?.let { idx.inTrash(it) } == true }) {
            val names = uniqueIds.mapNotNull { idx.get(it)?.name }
            return VaultMoveResult(0, names, failed = true)
        }
        val selectedSet = uniqueIds.toSet()
        // 目标位于任一被选节点的子树内：整批拒绝（不修改任何数据）
        if (targetParentId != null && selectedSet.any { isInSubtree(targetParentId, it) }) {
            val names = uniqueIds.mapNotNull { idx.get(it)?.name }
            return VaultMoveResult(0, names)
        }
        // 某个被选节点是另一个被选节点的祖先时，只移动祖先，子节点随之移动
        val effective = uniqueIds.filter { id ->
            idx.get(id) != null &&
                !selectedSet.any { other -> other != id && isInSubtree(id, other) }
        }
        val snapshot = try {
            VaultIndex.fromJson(idx.toJson())
        } catch (e: Throwable) {
            return VaultMoveResult(0, emptyList(), failed = true)
        }
        val skipped = mutableListOf<String>()
        var moved = 0
        for (id in effective) {
            val node = idx.get(id)
            if (node == null) continue
            if (node.parentId == targetParentId) {
                skipped += node.name
                continue
            }
            val unique = idx.uniqueName(targetParentId, node.name)
            idx.move(id, targetParentId, unique)
            moved++
        }
        if (moved == 0) return VaultMoveResult(0, skipped)
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            index = snapshot
            return VaultMoveResult(0, emptyList(), failed = true)
        }
        bump()
        VaultMoveResult(moved, skipped)
    }

    /** 批量编辑标签/备注（第 73 批）：一次落盘、失败整批回滚。addTags/removeTags 为并集/差集规范化结果；
     *  note != null 时覆盖备注（规范化后空串 = 清除），note == null 表示不改备注。返回实际变更条目数；
     *  锁定/无索引/保存失败返回 0 且内存索引与磁盘一致。 */
    fun batchEditTagsAndNote(nodeIds: List<String>, addTags: Collection<String>, removeTags: Collection<String>, note: String?): Int = synchronized(lock) {
        val idx = index ?: return 0
        val uniqueIds = nodeIds.distinct()
        if (uniqueIds.isEmpty()) return 0
        val targets = uniqueIds.mapNotNull { idx.get(it) }.filter { !idx.inTrash(it) }
        if (targets.isEmpty()) return 0
        val snapshot = try { VaultIndex.fromJson(idx.toJson()) } catch (e: Throwable) { return 0 }
        var changed = 0
        for (node in targets) {
            val newTags = VaultTags.applyEdit(node.tags, addTags, removeTags)
            val newNote = if (note == null) node.note else VaultTags.normalizeNote(note)
            if (newTags != node.tags || newNote != node.note) {
                node.tags = newTags
                node.note = newNote
                changed++
            }
        }
        if (changed == 0) return 0
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            index = snapshot
            return 0
        }
        bump()
        changed
    }

    fun delete(nodeId: String): Boolean = synchronized(lock) {
        val idx = index ?: return false
        val node = idx.get(nodeId) ?: return false
        if (idx.inTrash(node)) return false
        val snapshot = try {
            VaultIndex.fromJson(idx.toJson())
        } catch (e: Throwable) {
            return false
        }
        node.originalParentId = node.parentId
        node.parentId = VaultTrash.TRASH_ROOT_ID
        node.trashedAt = System.currentTimeMillis()
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            index = snapshot
            return false
        }
        bump()
        true
    }

    fun trashItems(): List<VaultNode> = synchronized(lock) {
        val idx = index ?: return emptyList()
        idx.allNodes().filter { it.parentId == VaultTrash.TRASH_ROOT_ID }.sortedByDescending { it.trashedAt }
    }

    fun trashCount(): Int = synchronized(lock) { index?.allNodes()?.count { it.parentId == VaultTrash.TRASH_ROOT_ID } ?: 0 }

    // 第129批：回收站顶层项子树占用（文件数+字节）——供占用统计与实际一致（旧仅顶层直属文件，文件夹子树漏计）。只读元数据，不读 blob 明文。
    fun trashSubtreeById(): Map<String, Pair<Int, Long>> = synchronized(lock) {
        val idx = index ?: return emptyMap()
        val all = idx.allNodes()
        val out = HashMap<String, Pair<Int, Long>>()
        for (n in all) {
            if (n.parentId == VaultTrash.TRASH_ROOT_ID && n.isDirectory) {
                val st = VaultTrash.subtreeStats(all, n.id)
                out[n.id] = st.files to st.bytes
            }
        }
        out
    }

    fun isInTrash(nodeId: String): Boolean = synchronized(lock) {
        val idx = index ?: return false
        val n = idx.get(nodeId) ?: return false
        idx.inTrash(n)
    }

    fun restoreFromTrash(nodeId: String): Boolean = synchronized(lock) {
        val idx = index ?: return false
        val node = idx.get(nodeId) ?: return false
        if (node.parentId != VaultTrash.TRASH_ROOT_ID) return false
        val origParent = node.originalParentId
        val parentNode = origParent?.let { idx.get(it) }
        val parentInTrash = parentNode?.let { idx.inTrash(it) } ?: false
        val targetParent = VaultTrash.restoreParentId(origParent, parentNode != null && parentNode.isDirectory, parentInTrash)
        val siblings = idx.allNodes().filter { it.parentId == targetParent && !idx.inTrash(it) }.map { it.name }
        val unique = VaultTrash.uniqueRestoreName(node.name, siblings)
        val oldParent = node.parentId
        val oldName = node.name
        val oldTrashedAt = node.trashedAt
        val oldOrig = node.originalParentId
        node.parentId = targetParent
        node.name = unique
        node.trashedAt = 0L
        node.originalParentId = null
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            node.parentId = oldParent; node.name = oldName; node.trashedAt = oldTrashedAt; node.originalParentId = oldOrig
            return false
        }
        bump()
        true
    }

    fun purgeTrashItem(nodeId: String): Boolean = synchronized(lock) {
        val idx = index ?: return false
        val node = idx.get(nodeId) ?: return false
        if (node.parentId != VaultTrash.TRASH_ROOT_ID) return false
        purgeSubtreeLocked(idx, nodeId)
    }

    fun emptyTrash(): Boolean = synchronized(lock) {
        val idx = index ?: return false
        val tops = idx.allNodes().filter { it.parentId == VaultTrash.TRASH_ROOT_ID }.map { it.id }
        if (tops.isEmpty()) return true
        var ok = true
        for (id in tops) ok = purgeSubtreeLocked(idx, id) && ok
        ok
    }

    // 第129批：清空回收站逐项结果——仅成功项子树 id 进媒体库清理名单（旧 emptyTrash 布尔口径下任一失败则全不清理、或全报失败，与部分成功不一致）。
    fun emptyTrashOutcome(): Pair<VaultTrashReminder.PurgeOutcome, List<String>> = synchronized(lock) {
        val idx = index ?: return VaultTrashReminder.purgeOutcome(0, 0) to emptyList()
        val tops = idx.allNodes().filter { it.parentId == VaultTrash.TRASH_ROOT_ID }.map { it.id }
        val okSubs = ArrayList<String>()
        var succeeded = 0
        for (id in tops) {
            // 子树 id 按 VaultIndex 原始父子关系收集（children() 排除回收站内节点不可用），与 subtreeIds 同口径
            val sub = ArrayList<String>()
            val stack = arrayListOf(id)
            val seen = HashSet<String>()
            while (stack.isNotEmpty()) {
                val cur = stack.removeAt(stack.size - 1)
                if (!seen.add(cur)) continue
                sub.add(cur)
                for (child in idx.allNodes()) if (child.parentId == cur) stack.add(child.id)
            }
            if (purgeSubtreeLocked(idx, id)) {
                succeeded++
                okSubs.addAll(sub)
            }
        }
        VaultTrashReminder.purgeOutcome(tops.size, succeeded) to okSubs
    }

    private fun purgeSubtreeLocked(idx: VaultIndex, nodeId: String): Boolean {
        val snapshot = try {
            VaultIndex.fromJson(idx.toJson())
        } catch (e: Throwable) {
            return false
        }
        val removed = idx.remove(nodeId)
        if (removed.isEmpty()) return false
        try {
            saveIndexLocked()
        } catch (e: Throwable) {
            index = snapshot
            return false
        }
        removed.forEach { n ->
            if (!n.isDirectory) runCatching { File(blobsDir, "${n.id}.bin").delete() }
        }
        cleanupCacheAsync {
            removed.forEach { n -> VaultCacheHooks.onVaultNodeDeleted(appContext, n.id) }
        }
        // 第480批：落盘成功后统一通知组合根清媒体库登记/进度/封面（单条/子树/清空/过期四路径同口径；
        // 上面 saveIndexLocked 失败已回滚 return false 不到此处，故失败/回滚绝不通知；
        // runCatching 包裹，组合根异常不反噬已成功的删除）。被删子树 id 取 idx.remove 返回的整棵 removed。
        if (_unlocked.value) runCatching { VaultCacheHooks.onVaultNodesPurged(appContext, removed.map { it.id }) }
        bump()
        return true
    }

    // 第168批：解锁自动过期清理最近一次成功项子树 id（供组合根 VaultCacheHooks 回调清媒体库）
    @Volatile var lastExpiredTrashPurgedIds: List<String> = emptyList()
        private set

    fun purgeExpiredTrash(nowMs: Long = System.currentTimeMillis()): Int = synchronized(lock) {
        val idx = index ?: return 0
        val expired = idx.allNodes().filter { it.parentId == VaultTrash.TRASH_ROOT_ID && VaultTrash.isExpired(it.trashedAt, nowMs) }.map { it.id }
        var done = 0
        val purgedIds = ArrayList<String>()
        for (id in expired) {
            val sub = ArrayList<String>()
            val stack = arrayListOf(id)
            val seen = HashSet<String>()
            while (stack.isNotEmpty()) {
                val cur = stack.removeAt(stack.size - 1)
                if (!seen.add(cur)) continue
                sub.add(cur)
                for (child in idx.allNodes()) if (child.parentId == cur) stack.add(child.id)
            }
            if (purgeSubtreeLocked(idx, id)) { done++; purgedIds.addAll(sub) }
        }
        lastExpiredTrashPurgedIds = purgedIds.toList()
        done
    }

    // 第168批：过期回收站自动清理的媒体库清理名单——与 emptyTrashOutcome 同口径（仅成功项子树），
    // 供解锁后自动清理与回收站菜单手动触发共用；调用方据名单调用 MediaLibrary.purgeVaultKeys，
    // 避免节点已删但媒体库条目/进度/封面长期残留（旧 purgeExpiredTrash 只清节点与 blob）。
    fun purgeExpiredTrashOutcome(nowMs: Long = System.currentTimeMillis()): Pair<Int, List<String>> = synchronized(lock) {
        val idx = index ?: return 0 to emptyList()
        val expired = idx.allNodes().filter { it.parentId == VaultTrash.TRASH_ROOT_ID && VaultTrash.isExpired(it.trashedAt, nowMs) }.map { it.id }
        val okSubs = ArrayList<String>()
        var done = 0
        for (id in expired) {
            val sub = ArrayList<String>()
            val stack = arrayListOf(id)
            val seen = HashSet<String>()
            while (stack.isNotEmpty()) {
                val cur = stack.removeAt(stack.size - 1)
                if (!seen.add(cur)) continue
                sub.add(cur)
                for (child in idx.allNodes()) if (child.parentId == cur) stack.add(child.id)
            }
            if (purgeSubtreeLocked(idx, id)) {
                done++
                okSubs.addAll(sub)
            }
        }
        done to okSubs.toList()
    }

    // ---- 移入式加密 ----

    /** 请求取消正在进行的导入：当前条目处理完后停止，已移入的条目保持有效。 */
    fun cancelIngest() {
        ingestCancelRequested = true
    }

    /**
     * 把给定的本地文件/文件夹加密迁入保险箱根目录；每个条目在加密与索引落盘成功后删除原件。
     * 任一顶层条目失败不影响其它条目。
     *
     * 加密/删除阶段不持全局锁（期间通过 [ingestRunning] 保护主密钥不被上锁清零），
     * 仅在读取索引、登记节点与保存索引时短暂持有全局锁，避免大目录导入阻塞其它保险箱操作。
     */
    /** 导入策略（第 75 批预检）：SKIP_SAME 时同名条目在预检阶段已由界面过滤、不进入本函数；
     *  AUTO_RENAME 时同名条目按预检编号名进入。提交阶段原有 uniqueName 兜底编号在两种策略下均保留（防竞态）。 */
    fun ingest(files: List<File>): IngestResult = ingest(files, null)

    fun ingest(files: List<File>, renamedNames: Map<String, String>?): IngestResult {
        val mk: ByteArray
        val chunkSize: Int
        val total = files.size
        synchronized(lock) {
            val idx = index
            val key = masterKey
            if (idx == null || key == null || !_unlocked.value) {
                return IngestResult(0, files.map { "${it.name}（保险箱已上锁）" })
            }
            if (ingestRunning) return IngestResult(0, files.map { "${it.name}（已有导入进行中）" })
            ingestRunning = true
            ingestCancelRequested = false
            lockAfterIngest = false
            mainHandler.removeCallbacks(lockRunnable)
            mk = key
            chunkSize = header?.chunkSize ?: VaultCrypto.DEFAULT_CHUNK_SIZE
        }
        blobsDir.mkdirs()
        var imported = 0
        var cancelled = false
        val failed = mutableListOf<String>()
        try {
            // 统计待导入总字节：进度卡片先显示“正在统计文件…”，迭代遍历不跟随符号链接，可随时取消
            _progress.value = IngestProgress(
                index = 0,
                total = total,
                currentName = "正在统计文件…",
                processedBytes = 0L,
                totalBytes = 0L,
                bytesPerSecond = 0L,
                preparing = true
            )
            val totalBytes = scanTotalBytes(files)
            if (totalBytes == null) {
                return IngestResult(0, emptyList(), cancelled = true)
            }
            // 第130批：空间预检——按密文估算（明文+每块 28B）与 blobsDir 所在卷可用空间比较，明确不足时写入前整批拒绝并说明原因（源文件不动）
            run {
                val needed = VaultImportCheck.encryptedSizeBytes(totalBytes, chunkSize)
                val avail = try { blobsDir.freeSpace } catch (e: Exception) { -1L }
                if (VaultImportCheck.isSpaceInsufficient(needed, avail)) {
                    return IngestResult(0, files.map { "${it.name}（磁盘空间不足：需要约 $needed 字节，可用 $avail 字节）" })
                }
            }
            val tracker = IngestTracker(total, totalBytes) { p -> _progress.value = p }
            for ((i, file) in files.withIndex()) {
                if (ingestCancelRequested) {
                    cancelled = true
                    break
                }
                tracker.startItem(i, file.name)
                try {
                    // 1) 加密阶段（锁外）：按文件系统内容构建节点并写出密文
                    val batch = ImportBatch()
                    try {
                        importRecursive(file, null, file.name, mk, chunkSize, batch, tracker)
                    } catch (e: IngestCancelledException) {
                        batch.blobs.forEach { it.delete() }
                        cancelled = true
                        break
                    } catch (t: Throwable) {
                        // 包括 OutOfMemoryError 等 Error：清理已写出的临时密文，记录失败并继续其它条目
                        batch.blobs.forEach { it.delete() }
                        failed += "${file.name}（${if (t is OutOfMemoryError) "内存不足" else "加密失败：${VaultExportCheck.sanitizeFailureDetail(t.message)}"}）"
                        continue
                    }
                    // 2) 提交阶段（短暂持锁）：解决重名、登记节点并保存索引；失败回滚内存节点
                    var commitError: String? = null
                    var sessionLost = false
                    synchronized(lock) {
                        val idx = index
                        if (idx == null || masterKey == null || !_unlocked.value) {
                            sessionLost = true
                        } else {
                            val root = batch.nodes.last()
                            val desiredName = renamedNames?.get(file.absolutePath) ?: root.name
                            root.name = idx.uniqueName(null, desiredName)
                            batch.nodes.forEach { idx.add(it) }
                            try {
                                saveIndexLocked()
                            } catch (t: Throwable) {
                                batch.nodes.asReversed().forEach { idx.removeSingle(it.id) }
                                commitError = "${file.name}（${if (t is OutOfMemoryError) "内存不足" else "保存索引失败：${VaultExportCheck.sanitizeFailureDetail(t.message)}"}）"
                            }
                        }
                    }
                    if (sessionLost) {
                        // 会话已上锁：丢弃本次写出的密文并结束
                        batch.blobs.forEach { it.delete() }
                        cancelled = true
                        break
                    }
                    if (commitError != null) {
                        batch.blobs.forEach { it.delete() }
                        failed += commitError!!
                        continue
                    }
                    synchronized(lock) { bump() }
                    // 3) 原件删除（锁外，可能较慢）
                    if (!file.deleteRecursively()) {
                        // 已加密进保险箱，但公共目录的原件没能删掉：不算完整移入，明确提示用户手动处理
                        failed += "${file.name}（已加密到保险箱，但原件删除失败，请手动删除）"
                    } else {
                        imported++
                    }
                } finally {
                    tracker.endItem()
                }
            }
        } finally {
            _progress.value = null
            synchronized(lock) {
                ingestRunning = false
                val shouldLock = lockAfterIngest
                lockAfterIngest = false
                if (shouldLock) {
                    lockLocked()
                } else {
                    scheduleLockLocked()
                }
            }
        }
        return IngestResult(imported, failed, cancelled)
    }

    /**
     * 迭代统计文件/目录树的总字节数（用于导入总进度与预计剩余时间），不跟随符号链接。
     * 统计期间用户请求取消时返回 null。
     */
    private fun scanTotalBytes(files: List<File>): Long? {
        var total = 0L
        val stack = ArrayDeque<File>()
        for (file in files) stack.addLast(file)
        while (stack.isNotEmpty()) {
            if (ingestCancelRequested) return null
            val file = stack.removeLast()
            if (isSymbolicLink(file)) continue
            if (file.isDirectory) {
                val children = file.listFiles()
                if (children != null) {
                    for (child in children) stack.addLast(child)
                }
            } else {
                total += file.length()
            }
        }
        return total
    }

    /** 是否为符号链接（不跟随链接目标）。 */
    private fun isSymbolicLink(file: File): Boolean {
        return try {
            val mode = android.system.Os.lstat(file.absolutePath).st_mode
            android.system.OsConstants.S_ISLNK(mode)
        } catch (t: Throwable) {
            false
        }
    }

    /**
     * 导入进度跟踪：处理字节单调递增；每 200ms 左右节流更新一次进度与速度，
     * 只在导入线程内访问，不需要额外同步。
     */
    private class IngestTracker(
        private val total: Int,
        private val totalBytes: Long,
        private val emit: (IngestProgress) -> Unit
    ) {
        private var index = 0
        private var currentName = ""
        private var processedBytes = 0L
        private var lastEmitAt = 0L
        private var lastEmitBytes = 0L
        private var speed = 0L

        fun startItem(i: Int, name: String) {
            index = i
            currentName = name
            lastEmitAt = System.currentTimeMillis()
            lastEmitBytes = processedBytes
            emitNow()
        }

        fun onChunk(n: Int) {
            processedBytes += n
            val now = System.currentTimeMillis()
            val elapsed = now - lastEmitAt
            if (elapsed < 200L) return
            speed = ((processedBytes - lastEmitBytes) * 1000L / elapsed).coerceAtLeast(0L)
            lastEmitAt = now
            lastEmitBytes = processedBytes
            emitNow()
        }

        fun endItem() {
            val now = System.currentTimeMillis()
            val elapsed = now - lastEmitAt
            if (elapsed >= 150L) {
                speed = ((processedBytes - lastEmitBytes) * 1000L / elapsed).coerceAtLeast(0L)
            }
            lastEmitAt = now
            lastEmitBytes = processedBytes
            emitNow()
        }

        private fun emitNow() {
            emit(IngestProgress(index, total, currentName, processedBytes, totalBytes, speed))
        }
    }

    private class ImportBatch {
        /** 按“子节点在前、根节点在后”的顺序收集；最后一个元素是顶层条目节点。 */
        val nodes = mutableListOf<VaultNode>()
        val blobs = mutableListOf<File>()
    }

    private class IngestCancelledException : Exception()

    /** 递归加密单个条目；不访问/不修改全局索引，因此可在锁外执行。 */
    private fun importRecursive(
        file: File,
        parentId: String?,
        name: String,
        masterKey: ByteArray,
        chunkSize: Int,
        batch: ImportBatch,
        tracker: IngestTracker
    ): VaultNode {
        if (ingestCancelRequested) throw IngestCancelledException()
        // 不跟随符号链接：避免目录循环/栈溢出，也避免把链接指向的外部内容意外加密迁入
        if (isSymbolicLink(file)) throw IOException("不支持导入符号链接：${file.name}")
        if (file.isDirectory) {
            val dirNode = VaultNode(
                UUID.randomUUID().toString(), parentId, name, true, 0L, file.lastModified(), null
            )
            val children = file.listFiles()?.sortedBy { it.name.lowercase(Locale.ROOT) } ?: emptyList()
            children.forEach { child ->
                importRecursive(child, dirNode.id, child.name, masterKey, chunkSize, batch, tracker)
            }
            batch.nodes += dirNode
            return dirNode
        }
        val id = UUID.randomUUID().toString()
        val blob = File(blobsDir, "$id.bin")
        val dek = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)
        try {
            var size = 0L
            FileInputStream(file).use { input ->
                FileOutputStream(blob).use { output ->
                    val buffer = ByteArray(chunkSize)
                    var chunkIndex = 0L
                    while (true) {
                        if (ingestCancelRequested) throw IngestCancelledException()
                        val n = readChunk(input, buffer)
                        if (n <= 0) break
                        val ciphertext = VaultCrypto.sealChunk(
                            dek, VaultCrypto.chunkNonce(chunkIndex), buffer, 0, n
                        )
                        output.write(ciphertext)
                        tracker.onChunk(n)
                        size += n
                        chunkIndex++
                    }
                }
            }
            val wrapped = VaultCrypto.seal(masterKey, dek, "$DEK_AAD_PREFIX$id".toByteArray())
            val node = VaultNode(id, parentId, name, false, size, file.lastModified(), wrapped)
            batch.blobs += blob
            batch.nodes += node
            return node
        } catch (t: Throwable) {
            // 包括 Error（如 OutOfMemoryError）：清理临时密文后再抛出
            runCatching { blob.delete() }
            throw t
        } finally {
            dek.fill(0)
        }
    }

    /** 清理不在索引中的孤儿密文（以及 blobs 目录内非 .bin 的遗留文件）。 */
    private fun cleanupOrphanBlobsLocked(idx: VaultIndex) {
        runCatching {
            val referenced = idx.allNodes().map { it.id }
            val names = blobsDir.listFiles()?.filter { it.isFile }?.map { it.name }.orEmpty()
            // 第290批：待删集经 VaultIntegrity.orphanBlobNames 纯判定（索引全节点 id 保留，
            // 含回收站待恢复节点；绝不删目录与索引引用 blob，防时序漂移误删有效数据）
            for (name in VaultIntegrity.orphanBlobNames(names, referenced)) {
                runCatching { File(blobsDir, name).delete() }
            }
        }
    }

    private fun readChunk(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val n = input.read(buffer, total, buffer.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    // ---- 读取 / 导出 ----

    override fun openReader(nodeId: String): VaultFileReader? = synchronized(lock) {
        val idx = index ?: return null
        val mk = masterKey ?: return null
        val node = idx.get(nodeId) ?: return null
        if (idx.inTrash(node)) return null
        if (node.isDirectory) return null
        val wrapped = node.wrappedKey ?: return null
        val dek = try {
            VaultCrypto.open(mk, wrapped, "$DEK_AAD_PREFIX${node.id}".toByteArray())
        } catch (e: Exception) {
            return null
        }
        val blob = File(blobsDir, "${node.id}.bin")
        if (!blob.exists()) {
            dek.fill(0)
            return null
        }
        VaultFileReader(blob, dek, node.size, header?.chunkSize ?: VaultCrypto.DEFAULT_CHUNK_SIZE)
    }

    /** 节点子树全部 id（含自身），供批量删除先算出要清理的媒体库 key；节点不存在返回空集。
     *  按原始父子关系（allNodes）遍历而非 children()：children() 排除回收站节点，
     *  对已进回收站的文件夹会只返回顶层自身，界面彻底删除后按此名单清媒体库会漏掉
     *  子文件条目（与 emptyTrashOutcome 的原始父子遍历同口径）。 */
    fun subtreeIds(nodeId: String): Set<String> = synchronized(lock) {
        val idx = index ?: return emptySet()
        if (idx.get(nodeId) == null) return emptySet()
        val all = idx.allNodes()
        val out = LinkedHashSet<String>()
        val stack = arrayListOf(nodeId)
        while (stack.isNotEmpty()) {
            val cur = stack.removeAt(stack.size - 1)
            if (!out.add(cur)) continue
            for (child in all) if (child.parentId == cur) stack.add(child.id)
        }
        out
    }

    /**
     * 批量删除（复用单项 [delete] 的同一套索引保存/回滚与 blob 清理逻辑，后台线程逐项调用）。
     * 每项开始前复核解锁态：上锁即安全中止（已删不回滚），剩余项记 SKIPPED_LOCKED，
     * 并标记 lockedStopped=true；单项失败记 FAILED 并继续下一项。
     * 返回先算好的被删子树 id 集合（成功删除的顶层项对应子树），供界面统一清理媒体库 v: 条目。
     */
    fun deleteMany(
        nodeIds: List<String>,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> }
    ): Pair<VaultBatchOps.Summary, Set<String>> {
        val results = mutableListOf<VaultBatchOps.ItemResult>()
        val removedIds = LinkedHashSet<String>()
        var lockedStopped = false
        val total = nodeIds.size
        nodeIds.forEachIndexed { i, id ->
            val node = synchronized(lock) { if (_unlocked.value) index?.get(id) else null }
            if (!lockedStopped && !synchronized(lock) { _unlocked.value }) {
                lockedStopped = true
            }
            if (lockedStopped) {
                results += VaultBatchOps.ItemResult(node?.name ?: id.substringAfterLast('/'), VaultBatchOps.Outcome.SKIPPED_LOCKED, "保险箱已上锁")
                onProgress(i + 1, total, node?.name ?: "")
                return@forEachIndexed
            }
            if (node == null) {
                results += VaultBatchOps.ItemResult(id, VaultBatchOps.Outcome.SKIPPED_NOT_FOUND, "节点已不存在")
                onProgress(i + 1, total, id)
                return@forEachIndexed
            }
            val sub = subtreeIds(id)
            val ok = try { delete(id) } catch (e: Throwable) { false }
            if (ok) {
                removedIds += sub
                results += VaultBatchOps.ItemResult(node.name, VaultBatchOps.Outcome.SUCCESS)
            } else {
                results += VaultBatchOps.ItemResult(node.name, VaultBatchOps.Outcome.FAILED, "删除失败，请检查存储空间")
            }
            onProgress(i + 1, total, node.name)
        }
        return VaultBatchOps.summarize(results, total, lockedStopped) to removedIds
    }

    /**
     * 批量导出到 destDir（复用单项 [export] 的 uniqueFile 自动编号与目录递归逻辑，后台线程逐项调用）。
     * 每项开始前复核解锁态：上锁即安全中止剩余项；单项失败记 FAILED 并继续。
     */
    fun exportMany(
        nodeIds: List<String>,
        destDir: File,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): VaultBatchOps.Summary {
        val results = mutableListOf<VaultBatchOps.ItemResult>()
        var lockedStopped = false
        var cancelledStopped = false
        val total = nodeIds.size
        // 第486批：批量入口与单项 export 同口径存储区守卫——目标落在 vault/ 时整批逐项记 FAILED（原因一致）、零写盘，
        // 不得借批量入口绕过第477批单项守卫把明文写进密文存储区。已上锁时不查守卫，走既有逐项 SKIPPED_LOCKED 口径。
        if (synchronized(lock) { _unlocked.value } && isInVaultStorageArea(destDir)) {
            nodeIds.forEachIndexed { i, id ->
                val nm486 = synchronized(lock) { index?.get(id)?.name } ?: id
                results += VaultBatchOps.ItemResult(nm486, VaultBatchOps.Outcome.FAILED, "不能导出到保险箱存储目录")
                onProgress(i + 1, total, nm486)
            }
            lastExportFailure = "不能导出到保险箱存储目录"
            return VaultBatchOps.summarize(results, total, lockedStopped, cancelledStopped)
        }
        nodeIds.forEachIndexed { i, id ->
            val node = synchronized(lock) { if (_unlocked.value) index?.get(id) else null }
            if (!lockedStopped && !synchronized(lock) { _unlocked.value }) lockedStopped = true
            // 第182批：批量导出支持取消，剩余项标记跳过已取消不再执行；已落盘的单项保留（单项内由长度校验防半成品冒充）。
            val cancelRequested = VaultBatchOps.isCancelledRequested(isCancelled())
            if (!cancelledStopped && cancelRequested) cancelledStopped = true
            if (cancelledStopped && !lockedStopped) {
                results += VaultBatchOps.ItemResult(node?.name ?: id, VaultBatchOps.Outcome.SKIPPED_CANCELLED, "已取消")
                onProgress(i + 1, total, node?.name ?: "")
                return@forEachIndexed
            }
            if (lockedStopped) {
                results += VaultBatchOps.ItemResult(node?.name ?: id, VaultBatchOps.Outcome.SKIPPED_LOCKED, "保险箱已上锁")
                onProgress(i + 1, total, node?.name ?: "")
                return@forEachIndexed
            }
            if (node == null) {
                results += VaultBatchOps.ItemResult(id, VaultBatchOps.Outcome.SKIPPED_NOT_FOUND, "节点已不存在")
                onProgress(i + 1, total, id)
                return@forEachIndexed
            }
            val out = try { export(id, destDir) } catch (e: Throwable) { lastExportFailure = e.message; null }
            if (out != null) {
                results += VaultBatchOps.ItemResult(node.name, VaultBatchOps.Outcome.SUCCESS)
            } else {
                results += VaultBatchOps.ItemResult(node.name, VaultBatchOps.Outcome.FAILED, VaultExportCheck.failureReason(lastExportFailure))
            }
            onProgress(i + 1, total, node.name)
        }
        return VaultBatchOps.summarize(results, total, lockedStopped, cancelledStopped)
    }

    /** 判断导出目标 canonical 路径是否落在保险箱存储区 vault/ 内（含其下 b/ 子目录）。
     *  第477批：明文导出若写入 vault/ 会把明文放进保险箱密文存储区，且节点名与
     *  vault.json/index.bin 同名时可能直接覆盖保险箱头部/索引，属可达数据损坏面，导出须拒绝。 */
    private fun isInVaultStorageArea(destDir: File): Boolean {
        val area = runCatching { vaultDir.canonicalFile }.getOrElse { vaultDir.absoluteFile }
        val dest = runCatching { destDir.canonicalFile }.getOrElse { destDir.absoluteFile }
        return dest.path == area.path || dest.path.startsWith(area.path + File.separator)
    }

    /** 把节点（文件或文件夹）解密导出到 destDir，返回实际写出的文件/目录。 */
    fun export(nodeId: String, destDir: File): File? = synchronized(lock) {
        val idx = index ?: return null
        val node = idx.get(nodeId) ?: return null
        if (idx.inTrash(node)) return null
        if (isInVaultStorageArea(destDir)) {
            lastExportFailure = "不能导出到保险箱存储目录"
            return null
        }
        destDir.mkdirs()
        // 第182批：单项与目录导出前空间预检（子树/by node 大小），不足直接失败不建半成品；可用空间未知（<=0 且非空盘口径无法区分）时放行由写盘失败兜底。
        val neededBytes = if (node.isDirectory) VaultTrash.subtreeStats(idx.allNodes(), node.id).bytes else node.size.coerceAtLeast(0L)
        // 第308批：空盘口径——freeSpace 为 0 且确需写入（needed 大于 0）时明确不足直接失败不建半成品；
        // 异常或负数（未知）时放行由写盘与长度校验兜底删除半成品，与导入 available 小于 0 未知口径一致。
        val freeBytes = try { destDir.freeSpace } catch (e: Exception) { -1L }
        if (neededBytes > 0L && freeBytes == 0L) {
            lastExportFailure = "磁盘空间不足"
            return null
        }
        if (freeBytes > 0L && neededBytes > freeBytes) {
            lastExportFailure = "磁盘空间不足"
            return null
        }
        // 第486批：文件夹子树写前完整性预检——任一子文件 blob 缺失/为空（记录大小大于 0）时整棵拒绝且零建目录，
        // 不半棵写出后靠 deleteRecursively 兜底（与顶层 neededBytes 空间预检同口径；空文件夹恒通过）。
        if (node.isDirectory) {
            val integrityFailed486 = idx.allNodes().filter { it.parentId != null || it.id == node.id }.let { all486 ->
                // 沿子树收集：以 node 为根、按 parentId 链可达的全部文件节点（与 children 递归同树口径）
                val ids486 = LinkedHashSet<String>()
                val stack486 = arrayListOf(node.id)
                while (stack486.isNotEmpty()) {
                    val cur486 = stack486.removeAt(stack486.size - 1)
                    if (!ids486.add(cur486)) continue
                    for (c486 in all486) if (c486.parentId == cur486 && !c486.isDirectory) stack486.add(c486.id)
                    for (c486 in all486) if (c486.parentId == cur486 && c486.isDirectory) stack486.add(c486.id)
                }
                all486.filter { it.id in ids486 && !it.isDirectory && !idx.inTrash(it) && it.id != node.id }.any { child486 ->
                    val blob486 = File(blobsDir, "${child486.id}.bin")
                    !blob486.exists() || (blob486.length() == 0L && child486.size.coerceAtLeast(0L) > 0L)
                }
            }
            if (integrityFailed486) {
                lastExportFailure = "节点不可读"
                return null
            }
        }
        val target = uniqueFile(destDir, node.name)
        if (node.isDirectory) {
            target.mkdirs()
            var failed = false
            idx.children(node.id).forEach { child -> if (exportNodeLocked(idx, child, target) == null) failed = true }
            if (failed) {
                // 中途失败（解密/写盘/空间不足等）不留半成品目录：本次导出刚创建的整棵树删掉，
                // 避免用户把看似完整的目录当成功导出（缺文件）误判；已存在同名旧目录不碰
                // （target 由 uniqueFile 保证是本次新建名）。
                runCatching { target.deleteRecursively() }
                null
            } else {
                target
            }
        } else {
            exportFileLocked(node, target)
        }
    }

    private fun exportNodeLocked(idx: VaultIndex, node: VaultNode, destDir: File): File? {
        val target = uniqueFile(destDir, node.name)
        return if (node.isDirectory) {
            target.mkdirs()
            var failed = false
            idx.children(node.id).forEach { child -> if (exportNodeLocked(idx, child, target) == null) failed = true }
            if (failed) {
                runCatching { target.deleteRecursively() }
                null
            } else {
                target
            }
        } else {
            exportFileLocked(node, target)
        }
    }

    private fun exportFileLocked(node: VaultNode, target: File): File? {
        // 第486批：文件夹子树子文件同样做写前长度预检——某子文件 blob 截断/缺失时在建任何目录前失败，
        // 不半棵树写出后靠 deleteRecursively 兜底（与顶层 export neededBytes 预检同口径，含空文件 size==0）。
        // 仅比对 blob 存在性与文件长度（无解密、无内容读取），顶层单文件在此前已由 neededBytes 预检覆盖路径不变。
        val blobPrecheck486 = File(blobsDir, "${node.id}.bin")
        if (!blobPrecheck486.exists() || blobPrecheck486.length() == 0L && node.size.coerceAtLeast(0L) > 0L) {
            lastExportFailure = "节点不可读"
            return null
        }
        val reader = openReader(node.id) ?: run { lastExportFailure = "节点不可读"; return null }
        return try {
            reader.use { r ->
                FileOutputStream(target).use { out ->
                    r.inputStream().use { input -> input.copyTo(out, 64 * 1024) }
                    out.flush(); out.fd.sync()
                }
            }
            // 第130批：写完校验长度与节点记录不一致按失败处理并删半成品（防截断文件冒充成功）
            if (target.length() != node.size.coerceAtLeast(0L)) {
                lastExportFailure = "写出长度与预期不符"
                target.delete()
                return null
            }
            lastExportFailure = null
            target
        } catch (e: Exception) {
            lastExportFailure = e.message
            target.delete()
            null
        }
    }

    private fun uniqueFile(dir: File, desiredRaw: String): File {
        // 第182批：导出名净化（分隔符与控制字符替换、空名回退），与 VaultBatchOps.sanitizeExportName 同口径。
        val desired = VaultBatchOps.sanitizeExportName(desiredRaw)
        var candidate = File(dir, desired)
        if (!candidate.exists()) return candidate
        val dot = desired.lastIndexOf('.')
        val base = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var i = 1
        while (true) {
            candidate = File(dir, "$base ($i)$ext")
            if (!candidate.exists()) return candidate
            i++
        }
    }

    // ---- 加密备份导出/导入（第 59 批）：整库密文原样打包，不解密；快照口径见各函数注释 ----

    data class BackupProgress(val doneBytes: Long, val totalBytes: Long, val currentName: String)

    sealed class BackupExportResult {
        data class Success(val file: File, val fileCount: Int, val totalBytes: Long) : BackupExportResult()
        data class Failed(val message: String) : BackupExportResult()
        object Cancelled : BackupExportResult()
    }

    sealed class BackupImportResult {
        /** 校验通过、待用户确认的类型：仅元信息，不含文件内容；确认后走 [applyBackupImport]。 */
        data class Validated(val manifest: VaultBackupRules.Manifest, val sourceName: String) : BackupImportResult()
        data class Failed(val message: String) : BackupImportResult()
    }

    sealed class BackupApplyResult {
        data class Success(val rollbackDir: File?) : BackupApplyResult()
        data class Failed(val message: String, val rollbackDir: File?) : BackupApplyResult()
    }

    /**
     * 一致性快照口径：导出期间要求「先上锁再打包」——本函数在全局锁内要求已解锁且保存索引落盘
     * （内存索引与磁盘 index.bin 一致），随后复制 header/index/全部 blob 到私有临时目录作为不可变快照，
     * 再在快照上算哈希并写 zip（后台线程、不持全局锁）；若期间上锁或索引变化，只影响当前保险箱
     * 的内存态，不影响已复制的密文快照，导出的 zip 仍自洽。失败/取消清理快照与半成品 zip。
     * 调用方在后台线程执行；[isCancelled] 每文件检查，取消返回 Cancelled 并删除半成品。
     */
    fun exportEncryptedBackup(
        destDir: File,
        fileName: String,
        onProgress: (BackupProgress) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): BackupExportResult {
        // 1) 持锁快照：落盘索引 + 复制密文到临时目录（仅短暂拷贝，可接受短时持锁；大库拷贝期间界面短暂等待）
        val snapshotDir = File(appContext.cacheDir, "vault_backup_snap_${System.nanoTime()}")
        synchronized(lock) {
            if (!_unlocked.value || masterKey == null || index == null) {
                return BackupExportResult.Failed("保险箱未解锁")
            }
            if (ingestRunning) return BackupExportResult.Failed("保险箱正在导入文件，请稍后再导出备份")
            try {
                saveIndexLocked()
            } catch (e: Exception) {
                return BackupExportResult.Failed("保存当前索引失败，未导出备份")
            }
            if (!snapshotDir.mkdirs()) return BackupExportResult.Failed("无法创建备份临时目录")
            // 只打包索引引用的密文：孤儿 blob（异常退出遗留）不进备份，避免备份与索引不一致而白带垃圾
            val keepBlobNames = index!!.allNodes().filter { !it.isDirectory }.map { it.id + ".bin" }.toSet()
            if (keepBlobNames.size > VaultBackupRules.MAX_BLOBS) {
                runCatching { snapshotDir.deleteRecursively() }
                return BackupExportResult.Failed("保险箱文件条目过多，无法导出备份")
            }
            val ok = try {
                File(snapshotDir, HEADER_FILE).outputStream().use { out -> headerFile.inputStream().use { it.copyTo(out) } }
                File(snapshotDir, INDEX_FILE).outputStream().use { out -> indexFile.inputStream().use { it.copyTo(out) } }
                File(snapshotDir, BLOBS_DIR).mkdirs()
                blobsDir.listFiles { f -> f.isFile && f.name.endsWith(".bin") && f.name in keepBlobNames }?.forEach { src ->
                    File(snapshotDir, BLOBS_DIR).resolve(src.name).outputStream().use { out -> src.inputStream().use { it.copyTo(out) } }
                }
                true
            } catch (e: Exception) {
                false
            }
            if (!ok) {
                runCatching { snapshotDir.deleteRecursively() }
                return BackupExportResult.Failed("复制保险箱密文失败，未导出备份")
            }
        }
        // 2) 锁外：对快照算 SHA-256 与写 zip；上锁不影响快照
        val tmpZip = File(destDir, "$fileName.tmp")
        var result: BackupExportResult? = null
        var tmpOut: java.io.FileOutputStream? = null
        try {
            val files = ArrayList<VaultBackupRules.EntryInfo>()
            var total = 0L
            val headerSrc = File(snapshotDir, HEADER_FILE)
            val indexSrc = File(snapshotDir, INDEX_FILE)
            val blobFiles = File(snapshotDir, BLOBS_DIR).listFiles { f -> f.isFile && f.name.endsWith(".bin") }?.sortedBy { it.name } ?: emptyList()
            val srcFiles = listOf(headerSrc, indexSrc) + blobFiles
            // 第382批：导出进度 done 此前只报当前文件内已读字节（sha256OfFile 每文件从零计数），
            // 界面 fraction = done/total 每换一个文件就跌回近零、进度条来回跳；此口径先算总量、回调报累计已完成字节
            val grandTotal = totalBytesOf(srcFiles)
            var hashedBytes = 0L
            for (src in srcFiles) {
                if (isCancelled()) {
                    runCatching { tmpZip.delete() }
                    return BackupExportResult.Cancelled
                }
                val rel = if (src == headerSrc) HEADER_FILE else if (src == indexSrc) INDEX_FILE else "b/${src.name}"
                val baseBytes = hashedBytes
                val (hash, size) = sha256OfFile(src) { done -> onProgress(BackupProgress(baseBytes + done, grandTotal, rel)) }
                files.add(VaultBackupRules.EntryInfo(rel, size, hash))
                total += size
                hashedBytes += size
            }
            val manifest = VaultBackupRules.Manifest(
                formatVersion = VaultBackupRules.FORMAT_VERSION,
                exportedAtMs = System.currentTimeMillis(),
                headerVersion = headerVersionOf(headerSrc),
                totalSizeBytes = VaultBackupRules.totalSize(files),
                files = files
            )
            val destFile = File(destDir, fileName)
            // CI #686 真 bug：原口径先以 tmpZip.outputStream() 写 zip 再以 FileOutputStream(tmpZip)
            // 重开同文件做 fd.sync()——FileOutputStream(File) 构造即截断文件为 0 字节，sync 的是
            // 空文件，随后 rename 成正式备份并 Success，真机导出一直是空备份（第468批真实文件
            // 往返单测首次抓到）。这里全程持有同一个底层流：zip 写完 finish/flush 后对该流
            // fd.sync() 再关闭，保证刷盘后半成品仍完整、rename 前内容可信。
            tmpOut = java.io.FileOutputStream(tmpZip)
            ZipOutputStream(tmpOut!!).use { zip ->
                fun putFile(src: File?, entryName: String) {
                    if (src == null) return
                    zip.putNextEntry(ZipEntry(entryName))
                    src.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
                putFile(headerSrc, HEADER_FILE)
                putFile(indexSrc, INDEX_FILE)
                blobFiles.forEach { putFile(it, "b/${it.name}") }
                zip.putNextEntry(ZipEntry(VaultBackupRules.MANIFEST_NAME))
                zip.write(VaultBackupRules.manifestToJson(manifest).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.finish()
                zip.flush()
            }
            tmpOut!!.flush()
            // CI #687：fd.sync() 改 best-effort——Robolectric 影子文件系统对 sync 抛 SyncFailedException，
            // 部分真机文件系统同样不支持；仓内先例 TrashStore.writeMeta 同口径忽略。flush+close 已保证
            // 内容完整落盘，sync 仅为刷盘增强，不应把导出判为失败。
            runCatching { tmpOut!!.fd.sync() }
            tmpOut!!.close()
            tmpOut = null
            if (isCancelled()) {
                runCatching { tmpZip.delete() }
                return BackupExportResult.Cancelled
            }
            // 同目录原子替换（POSIX rename 覆盖）；失败清理半成品不留残件
            if (!tmpZip.renameTo(destFile)) {
                runCatching { tmpZip.delete() }
                return BackupExportResult.Failed("备份文件写入失败")
            }
            result = BackupExportResult.Success(destFile, files.size, manifest.totalSizeBytes)
        } catch (e: Exception) {
            runCatching { tmpZip.delete() }
            runCatching { tmpOut?.close() }
            result = BackupExportResult.Failed("导出备份失败：${e.message ?: "未知错误"}")
        } finally {
            runCatching { snapshotDir.deleteRecursively() }
        }
        return result ?: BackupExportResult.Failed("导出备份失败：未知错误")
    }

    private fun totalBytesOf(files: List<File>): Long = files.sumOf { runCatching { it.length() }.getOrDefault(0L) }

    private fun headerVersionOf(headerFileSrc: File): Int = try {
        VaultHeader.fromJson(headerFileSrc.readText(Charsets.UTF_8)).version
    } catch (e: Exception) {
        0
    }

    private fun sha256OfFile(file: File, onProgress: (Long) -> Unit = {}): Pair<String, Long> {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var done = 0L
        file.inputStream().use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n <= 0) break
                digest.update(buffer, 0, n)
                done += n
                onProgress(done)
            }
        }
        val digestBytes = digest.digest()
        val hex = StringBuilder(digestBytes.size * 2)
        for (b in digestBytes) hex.append(String.format(Locale.ROOT, "%02x", b.toInt() and 0xFF))
        return hex.toString() to done
    }

    /** 校验备份 zip（只读，不改动现有保险箱）：结构/manifest 格式版本/头部版本/逐文件校验和。
     *  索引可解析性在不解密前提下只能查到：index.bin 非空且已通过 manifest 校验和——解密与节点结构
     *  解析必须用备份暗码，留到导入后首次解锁时由既有 unlock 路径验证并给出损坏提示。 */
    fun validateBackupZip(source: File, isCancelled: () -> Boolean = { false }): BackupImportResult = validateBackupStream(source, source.name, isCancelled)

    private fun validateBackupStream(source: File, sourceName: String, isCancelled: () -> Boolean): BackupImportResult {
        // 1) 流式枚举 zip 条目：路径穿越先拦截，记录条目名与大小（不解压写盘）
        val names = LinkedHashMap<String, Long>()
        var manifestText: String? = null
        try {
            ZipInputStream(source.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (isCancelled()) return BackupImportResult.Failed("已取消导入")
                    val rawName = entry.name ?: ""
                    val norm = VaultBackupRules.normalizeEntryPath(rawName)
                        ?: return BackupImportResult.Failed(VaultBackupRules.problemText(VaultBackupRules.Problem.TRAVERSAL, rawName))
                    if (norm == VaultBackupRules.MANIFEST_NAME) {
                        val bytes = zip.readBytesCapped(VaultBackupRules.MAX_MANIFEST_BYTES)
                            ?: return BackupImportResult.Failed(VaultBackupRules.problemText(VaultBackupRules.Problem.MANIFEST_INVALID, "清单过大"))
                        manifestText = String(bytes, Charsets.UTF_8)
                    } else {
                        if (names.size > VaultBackupRules.MAX_BLOBS + 2) {
                            return BackupImportResult.Failed("备份文件条目过多")
                        }
                        if (!VaultBackupRules.isAllowedBackupPath(norm)) {
                            return BackupImportResult.Failed(VaultBackupRules.problemText(VaultBackupRules.Problem.TRAVERSAL, norm))
                        }
                        // 枚举阶段只数大小（流式读丢弃），校验和在解包阶段对临时副本计算，避免重复解压两遍逻辑分叉
                        var sz = 0L
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = zip.read(buf)
                            if (n <= 0) break
                            sz += n
                            if (isCancelled()) return BackupImportResult.Failed("已取消导入")
                        }
                        names[norm] = sz
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            return BackupImportResult.Failed("无法读取备份文件：${e.message ?: "不是有效的 zip"}")
        }
        val manifest = VaultBackupRules.parseManifest(manifestText)
            ?: return BackupImportResult.Failed(VaultBackupRules.Problem.MANIFEST_INVALID.label)
        if (!VaultBackupRules.isSupportedFormat(manifest)) {
            return BackupImportResult.Failed(VaultBackupRules.problemText(VaultBackupRules.Problem.UNSUPPORTED_FORMAT, manifest.formatVersion.toString()))
        }
        if (!VaultBackupRules.isSupportedHeaderVersion(manifest.headerVersion)) {
            return BackupImportResult.Failed(VaultBackupRules.problemText(VaultBackupRules.Problem.UNSUPPORTED_HEADER, manifest.headerVersion.toString()))
        }
        if (!names.containsKey(VaultBackupRules.HEADER_NAME) || !names.containsKey(VaultBackupRules.INDEX_NAME)) {
            val missing = if (!names.containsKey(VaultBackupRules.HEADER_NAME)) VaultBackupRules.HEADER_NAME else VaultBackupRules.INDEX_NAME
            return BackupImportResult.Failed(VaultBackupRules.problemText(VaultBackupRules.Problem.MISSING_REQUIRED, missing))
        }
        // 2) 解包到临时目录并逐文件算校验和比对（只读副本，不碰当前 vault/）
        val unpackDir = File(appContext.cacheDir, "vault_backup_validate_${System.nanoTime()}")
        try {
            unpackDir.mkdirs()
            val actual = ArrayList<VaultBackupRules.ActualFile>()
            var writtenBytes = 0L
            val streamedTotal = names.values.sum()
            ZipInputStream(source.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (isCancelled()) return BackupImportResult.Failed("已取消导入")
                    val norm = VaultBackupRules.normalizeEntryPath(entry.name) ?: return BackupImportResult.Failed(VaultBackupRules.problemText(VaultBackupRules.Problem.TRAVERSAL, entry.name))
                    if (norm != VaultBackupRules.MANIFEST_NAME) {
                        // 总量上限＝清单声明总量：声明虚高也不能借校验在 cache 写爆盘（清单本身也可能被改大，故再以阶段一实测总量收紧）
                        val cap = VaultBackupRules.unpackCap(manifest.totalSizeBytes, streamedTotal, writtenBytes)
                        if (cap < 0L) return BackupImportResult.Failed(VaultBackupRules.problemText(VaultBackupRules.Problem.SIZE_MISMATCH, norm))
                        val dest = File(unpackDir, norm)
                        dest.parentFile?.mkdirs()
                        val writtenHere = dest.outputStream().use { out -> zip.copyCountingCapped(out, cap) }
                        writtenBytes += writtenHere
                        val (hash, size) = sha256OfFile(dest)
                        actual.add(VaultBackupRules.ActualFile(norm, size, hash))
                    } else {
                        zip.readBytesCapped(VaultBackupRules.MAX_MANIFEST_BYTES)
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            val cmp = VaultBackupRules.compareManifest(manifest.files, actual, manifest.totalSizeBytes)
            if (cmp.problem != null) {
                return BackupImportResult.Failed(VaultBackupRules.problemText(cmp.problem, cmp.detail))
            }
            // 头部实证：严格边界校验（VaultHeader.fromJson）+ 与清单声明的版本一致，不触暗码派生；
            // 索引可解密性仍只能等导入后用备份暗码解锁时验证（校验和已证明密文与导出时一致）
            val parsedHeader = try {
                VaultHeader.fromJson(File(unpackDir, VaultBackupRules.HEADER_NAME).readText(Charsets.UTF_8))
            } catch (e: Exception) {
                return BackupImportResult.Failed("备份头部损坏或版本不受支持")
            }
            if (parsedHeader.version != manifest.headerVersion) {
                return BackupImportResult.Failed(VaultBackupRules.problemText(VaultBackupRules.Problem.UNSUPPORTED_HEADER, parsedHeader.version.toString()))
            }
            return BackupImportResult.Validated(manifest, sourceName)
        } catch (e: Exception) {
            return BackupImportResult.Failed("校验备份完整性失败：${e.message ?: "未知错误"}")
        } finally {
            runCatching { unpackDir.deleteRecursively() }
        }
    }

    /**
     * 执行导入替换（调用方须已向用户确认覆盖）：
     * 先上锁 → 当前 vault/ 目录整体改名为回滚副本 → 备份解包到临时目录再校验 → 原子替换为新的 vault/。
     * 任一步失败：删除半成品新目录并把回滚副本改回原名（自动回滚），失败信息区回滚副本位置。
     * 成功后保持锁定态并提示用备份暗码解锁；回滚副本保留在 filesDir 下 vault.rollback.<时间戳>，
     * 删除需用户在界面确认（[deleteRollbackCopy]）。throttle.json 不随备份恢复（备份只含 header/index/blobs）。
     */
    fun applyBackupImport(source: File, isCancelled: () -> Boolean = { false }): BackupApplyResult {
        if (isCancelled()) return BackupApplyResult.Failed("已取消导入", null)
        // 先在锁外完整复验（manifest/路径/大小/校验和/头部，与 validateBackupZip 同口径）：
        // 任一步失败都绝不触碰现有 vault/（含源文件在确认前被替换的情形）
        val manifest = when (val v = validateBackupZip(source, isCancelled)) {
            is BackupImportResult.Failed -> return BackupApplyResult.Failed(v.message, null)
            is BackupImportResult.Validated -> v.manifest
        }
        var savedHeader: VaultHeader? = null
        var savedMasterKey: ByteArray? = null
        var savedIndex: VaultIndex? = null
        var wasUnlocked = false
        synchronized(lock) {
            if (ingestRunning) return BackupApplyResult.Failed("保险箱正在导入文件，无法导入备份", null)
            savedHeader = header; savedMasterKey = masterKey?.copyOf(); savedIndex = index; wasUnlocked = _unlocked.value
            // 导入前先收回会话：必须走与正常上锁同一套清理（lockLocked：主密钥清零+元数据通知
            // （媒体库据此清保险箱内存明文标题/摘录/备注）+缓存处理器同步清内存并递增代次+后台清旧
            // 缓存），绝不能只清主密钥就替换——否则导入期间/锁定时旧保险箱的内存明文标题与解密
            // 缓存仍残留，且代次未推进、旧缓存目录可能被当作新会话缓存继续用。
            // vaultUiCount 仍归界面持有（VaultActivity 在屏），不触发自动上锁倒计时；导入后保持锁定。
            // 顺序要点：lockLocked 内部先清主密钥再 notifyLocked（媒体库在通知里需用主密钥把明文
            // 补加密缓存后再清内存，与正常上锁同一顺序，口径一致）；清完再显式清 header 与索引引用。
            lockLocked()
            header = null
            _hasVault.value = headerFile.exists()
        }
        fun restoreSavedSession() { synchronized(lock) { if (!wasUnlocked) return; header = savedHeader; masterKey = savedMasterKey?.copyOf(); index = savedIndex; _unlocked.value = true; _hasVault.value = headerFile.exists(); bump() }; savedMasterKey?.fill(0); VaultMetadataCiphers.notifyUnlocked() }
        val rollbackDir = File(appContext.filesDir, "vault.rollback.${System.currentTimeMillis()}")
        val newDir = File(appContext.filesDir, "vault.new.${System.nanoTime()}")
        var movedOld = false
        try {
            if (vaultDir.exists()) {
                if (!vaultDir.renameTo(rollbackDir)) {
                    restoreSavedSession()
                    return BackupApplyResult.Failed("无法备份现有保险箱，未导入", null)
                }
                movedOld = true
            }
            // 解包到临时新目录（路径穿越已在校验阶段拦截，此处再复核一遍）
            if (!newDir.mkdirs()) {
                if (movedOld) runCatching { rollbackDir.renameTo(vaultDir) }
                if (movedOld) restoreSavedSession()
                return BackupApplyResult.Failed("无法创建导入临时目录，已恢复原保险箱", null)
            }
            File(newDir, BLOBS_DIR).mkdirs()
            var writtenTotal = 0L
            ZipInputStream(source.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (isCancelled()) throw java.io.InterruptedIOException("cancelled")
                    val norm = VaultBackupRules.normalizeEntryPath(entry.name)
                        ?: throw IOException("备份包含非法路径条目：${entry.name}")
                    if (!VaultBackupRules.isAllowedBackupPath(norm)) throw IOException("备份包含非法路径条目：$norm")
                    if (norm != VaultBackupRules.MANIFEST_NAME) {
                        val dest = File(newDir, norm)
                        dest.parentFile?.mkdirs()
                        val cap = VaultBackupRules.unpackCap(manifest.totalSizeBytes, VaultBackupRules.totalSize(manifest.files), writtenTotal)
                        if (cap < 0L) throw IOException("备份文件超过清单声明的总大小")
                        writtenTotal += dest.outputStream().use { out -> zip.copyCountingCapped(out, cap) }
                    } else {
                        zip.readBytesCapped(VaultBackupRules.MAX_MANIFEST_BYTES)
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            // 节流状态保留：旧 vault 的 throttle.json 拷入新目录（备份不含节流，导入不应重置失败计数）
            if (movedOld) {
                val oldThrottle = File(rollbackDir, THROTTLE_FILE)
                if (oldThrottle.isFile) {
                    oldThrottle.inputStream().use { inp -> File(newDir, THROTTLE_FILE).outputStream().use { out -> inp.copyTo(out) } }
                }
            }
            // 头部实证（严格边界）：失败回滚
            try {
                VaultHeader.fromJson(File(newDir, HEADER_FILE).readText(Charsets.UTF_8))
            } catch (e: Exception) {
                runCatching { newDir.deleteRecursively() }
                if (movedOld) runCatching { rollbackDir.renameTo(vaultDir) }
                if (movedOld) restoreSavedSession()
                return BackupApplyResult.Failed("备份头部损坏或版本不受支持，已恢复原保险箱", null)
            }
            if (!File(newDir, INDEX_FILE).isFile || File(newDir, INDEX_FILE).length() <= 0L) {
                runCatching { newDir.deleteRecursively() }
                if (movedOld) runCatching { rollbackDir.renameTo(vaultDir) }
                if (movedOld) restoreSavedSession()
                return BackupApplyResult.Failed("备份缺少加密索引，已恢复原保险箱", null)
            }
            if (!newDir.renameTo(vaultDir)) {
                runCatching { newDir.deleteRecursively() }
                if (movedOld) runCatching { rollbackDir.renameTo(vaultDir) }
                if (movedOld) restoreSavedSession()
                return BackupApplyResult.Failed("替换保险箱失败，已恢复原保险箱", null)
            }
            synchronized(lock) {
                _hasVault.value = headerFile.exists()
                header = null; masterKey = null; index = null; _unlocked.value = false
                loadThrottleLocked()
                // 第222批：导入重载节流文件后清单调锚点（旧锚点属导入前进程内失败记录，
                // 与新保险箱的落盘计数不再对应；落盘墙钟加高水位继续生效，不因清单调误放行）。
                unlockMonotonicAnchorMs = 0L
                unlockMonotonicDelayMs = 0L
                bump()
            }
            // 第207批：恢复成功后清理新目录里不在备份清单内的孤儿与遗留临时文件（解包只写清单内条目，
            // 此为防御性收尾：旧 throttle 拷贝之外的任何残留 .tmp 或非清单 blob 不随新保险箱存续）
            runCatching {
                val keepNames = manifest.files.mapTo(HashSet()) { it.path }
                vaultDir.listFiles()?.forEach { f ->
                    if (f.isFile && f.name.endsWith(".tmp")) f.delete()
                }
                blobsDir.listFiles()?.forEach { f ->
                    if (f.isFile && ("b/" + f.name) !in keepNames) f.delete()
                }
            }
            savedMasterKey?.fill(0)
            return BackupApplyResult.Success(rollbackDir.takeIf { movedOld })
        } catch (e: java.io.InterruptedIOException) {
            runCatching { newDir.deleteRecursively() }
            if (movedOld) runCatching { rollbackDir.renameTo(vaultDir) }
            if (movedOld) restoreSavedSession()
            return BackupApplyResult.Failed("已取消导入，已恢复原保险箱", null)
        } catch (e: Exception) {
            runCatching { newDir.deleteRecursively() }
            if (movedOld) runCatching { rollbackDir.renameTo(vaultDir) }
            if (movedOld) restoreSavedSession()
            return BackupApplyResult.Failed("导入备份失败：${e.message ?: "未知错误"}${if (movedOld) "，已恢复原保险箱" else ""}", null)
        }
    }

    /** 删除导入回滚副本（须用户在界面明确确认后调用）。 */
    fun deleteRollbackCopy(dir: File): Boolean {
        val root = appContext.filesDir.canonicalFile
        val target = dir.canonicalFile
        // 仅允许删除 filesDir 下 vault.rollback.* 目录，防误删
        val inRoot = target.path.startsWith(root.path + File.separator)
        if (!inRoot || !target.name.startsWith("vault.rollback.")) return false
        return runCatching { target.deleteRecursively() }.getOrDefault(false)
    }

    private fun java.util.zip.ZipInputStream.readBytesCapped(maxBytes: Long): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** 流式拷贝并计数，上限超限抛 IOException（防畸形 zip 在校验/导入时写爆磁盘）；返回实际写入字节数。 */
    private fun java.util.zip.ZipInputStream.copyCountingCapped(out: java.io.OutputStream, maxBytes: Long): Long {
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) throw IOException("备份文件超过清单声明的总大小")
            out.write(buf, 0, n)
        }
        return total
    }

    // ---- 内部持久化 ----

    private fun bump() {
        _version.value = _version.value + 1
    }

    /** 读取并解析头部；文件损坏抛普通异常，版本/参数不受支持抛 [VaultUnsupportedException]。 */
    private fun loadHeaderLocked(): VaultHeader = VaultHeader.fromJson(headerFile.readText(Charsets.UTF_8))

    private fun saveIndexLocked() {
        val mk = masterKey ?: throw IllegalStateException("Vault is locked")
        val idx = index ?: throw IllegalStateException("Vault is locked")
        val plain = idx.toJson().toByteArray(Charsets.UTF_8)
        val sealed = VaultCrypto.seal(mk, plain, INDEX_AAD)
        writeAtomically(indexFile, sealed)
    }

    private fun loadIndexLocked(mk: ByteArray): VaultIndex {
        val sealed = indexFile.readBytes()
        val plain = VaultCrypto.open(mk, sealed, INDEX_AAD)
        return VaultIndex.fromJson(String(plain, Charsets.UTF_8))
    }

    private fun writeAtomically(file: File, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        // 同目录 rename 在 POSIX 文件系统上是对旧文件的原子替换，不能先删除旧文件
        if (tmp.renameTo(file)) return
        // 覆盖式 rename 失败时：备份旧文件再替换，失败则恢复备份，尽量不丢旧数据
        val backup = File(file.parentFile, "${file.name}.bak")
        backup.delete()
        if (file.exists() && !file.renameTo(backup)) {
            tmp.delete()
            throw IllegalStateException("Cannot replace ${file.name}")
        }
        if (!tmp.renameTo(file)) {
            if (backup.exists()) backup.renameTo(file)
            tmp.delete()
            throw IllegalStateException("Cannot rename ${file.name}")
        }
        backup.delete()
    }
}
