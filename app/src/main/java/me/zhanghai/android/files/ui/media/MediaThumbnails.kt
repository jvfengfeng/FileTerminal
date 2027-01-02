/*
 * 媒体库封面缩略图：漫画取第一页、视频取首帧，小说由界面绘制文字封面。
 * 异步加载 + 内存 LRU 缓存；保险箱条目按需解密（视频通过 MediaDataSource 随机读取），不落盘明文。
 */

package me.zhanghai.android.files.ui.media

import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.library.LoadFeedback
import me.zhanghai.android.files.reader.ImageDecodeRules
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.core.content.ContentReader
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.reader.MangaBooks
import java.io.File
import java.util.Collections

object MediaThumbnails {
    private const val MAX_DIMEN = 420
    /** 漫画归档会整包读入内存后取首页，超过该体积不做缩略图。 */
    private const val MAX_MANGA_BYTES = 256L * 1024 * 1024
    private const val MAX_CACHE_BYTES = 24 * 1024 * 1024
    /** 封面加载失败后允许重试的间隔（而不是进程内永久失败）。 */
    private const val FAILED_RETRY_MS = 60_000L

    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val failedAt: MutableMap<String, Long> = Collections.synchronizedMap(HashMap())
    // 第281批：连续失败计数与失败时间同键记账，退避间隔随连败增长，成功或手动失效时清零
    private val failedCount: MutableMap<String, Int> = Collections.synchronizedMap(HashMap())
    // 第466批：自定义封面签名账本——条目键到签名与内容哈希键，供 cached 热路径复用免全量读盘或解密。
    private val customSigByKey: MutableMap<String, String> = Collections.synchronizedMap(HashMap())
    private val customHashKeyByKey: MutableMap<String, String> = Collections.synchronizedMap(HashMap())
    // 第466批：同键并发去重条纹锁 32 段——load 生成段按缓存键落条纹串行化，同键后到者等锁释放后重查缓存直接命中。
    private val loadStripes466: Array<Any> = Array(32) { Any() }

    /** 封面版本号：刷新/恢复自动封面后递增，使已显示的 [MediaThumbnail] 重新加载。 */
    var coverVersion by mutableStateOf(0)
        private set

    // 第362批：封面失败账本版本（与 coverVersion 同为可观察状态）。recordFailure/clear/失效时递增，
    // 使已显示占位的 MediaThumbnail 重组读到失败标记转「加载失败」文案而不是一直停在加载中口径。
    var failureVersion by mutableStateOf(0)
        private set

    /** 第362批：该条目当前指纹自动封面键是否在失败退避窗内（纯读账本，不触发新加载、不落盘）。 */
    fun isFailed(key: String, type: String): Boolean {
        val fpKey = fingerprintedKey(key, type)
        val failedTime = failedAt[fpKey] ?: return false
        val prevCount = failedCount[fpKey] ?: 0
        val retryMs = CoverCacheKeys.failureRetryMs(prevCount)
        return System.currentTimeMillis() - failedTime < retryMs
    }

    private fun cacheKey(key: String, type: String) = CoverCacheKeys.autoKey(key, type)

    /** Batch112: current source fingerprint (local size+mtime / vault node size+lastModified); missing source -> base key. */
    internal fun currentFingerprint(key: String): String {
        return try {
            if (key.startsWith("v:")) {
                val node = ContentStores.vault?.findNode(key.substringAfter("v:")) ?: return ""
                CoverCacheKeys.fingerprint(node.size, node.lastModified)
            } else {
                val f = File(key.removePrefix("f:"))
                if (!f.exists()) "" else CoverCacheKeys.fingerprint(f.length(), f.lastModified())
            }
        } catch (e: Exception) { "" }
    }

    private fun fingerprintedKey(key: String, type: String): String =
        CoverCacheKeys.autoKey(key, type, currentFingerprint(key))

    /** 第132批：保险箱条目上锁期间任何封面（含自定义）缓存不对外返回，防锁定态旧 Bitmap 经 cached() 泄露。 */
    fun cached(key: String, type: String): Bitmap? {
        if (key.startsWith("v:") && ContentStores.vault?.unlocked?.value != true) return null
        // 第466批：签名命中且哈希键图仍在缓存时直接返回，免每次组合都全量读盘或全量解密算哈希
        reusableCustomHashKey466(key, type)?.let { cache.get(it)?.let { bmp -> return bmp } }
        // 第202批：自定义封面只认内容哈希键（load 以哈希键入缓存），旧裸键不再作图源，防换图后旧裸键串图
        // 第466批：签名命中直接回内存图，免每次 load 重复读盘或重复解密全文件算哈希（与 cached 同口径）
        reusableCustomHashKey466(key, type)?.let { cache.get(it)?.let { bmp -> return bmp } }
        val customBytes = loadCustomCoverBytes(key)
        if (customBytes != null) {
            val hk = CoverCacheKeys.customKey(key, type, CoverCacheKeys.shortHash(customBytes))
            cache.get(hk)?.let { return it }
        }
        val fp = currentFingerprint(key)
        val fpHit = cache.get(CoverCacheKeys.autoKey(key, type, fp))
        if (fpHit != null) return fpHit
        // 第281批：指纹非空未命中时禁止回退裸键，防文件替换后旧图串回
        return if (CoverCacheKeys.shouldUseBareAutoKey(fp, false)) cache.get(cacheKey(key, type)) else null
    }

    // 第466批：当前自定义封面签名（仅文件长度与修改时间，不含标题与文件名明文）——文件缺失或 unlocked 保险箱锁定回空串。
    private fun currentCustomSignature466(key: String): String {
        val file = MediaLibrary.customCoverFile(key) ?: return ""
        if (key.startsWith("v:") && ContentStores.vault?.unlocked?.value != true) return ""
        return CoverCacheKeys.customCoverSignature466(file.length(), file.lastModified())
    }

    // 第466批：签名命中时的自定义哈希键——账本一致才返回，顺带试探内存缓存仍有该图防账本与图脱钩。
    private fun reusableCustomHashKey466(key: String, type: String): String? {
        val sig = currentCustomSignature466(key)
        if (sig.isEmpty()) return null
        val cachedSig = customSigByKey[key] ?: return null
        val hk = customHashKeyByKey[key] ?: return null
        if (!CoverCacheKeys.canReuseCachedCustomHash466(cachedSig, sig, hk)) return null
        if (cache.get(hk) == null) return null
        if (!CoverCacheKeys.isCustomCoverKey(hk, key, type)) return null
        return hk
    }

    // 第466批：成功得哈希键后记账签名——超上限时按插入序淘汰最旧一条，使账本有界且与失败账本同上限口径。
    private fun recordCustomSig466(key: String, sig: String, hk: String) {
        synchronized(customSigByKey) {
            if (key !in customSigByKey && CoverCacheKeys.shouldEvictOldestCustomSig466(customSigByKey.size)) {
                val oldestKey = customSigByKey.keys.firstOrNull()
                if (oldestKey != null) {
                    customSigByKey.remove(oldestKey)
                    synchronized(customHashKeyByKey) { customHashKeyByKey.remove(oldestKey) }
                }
            }
            customSigByKey[key] = sig
        }
        synchronized(customHashKeyByKey) { customHashKeyByKey[key] = hk }
    }

    // 第466批：失效时连带清签名账本——失效口与签名账本同键同进同退，避免删条目后旧签名在新图上误复用。
    private fun clearCustomSig466(key: String) {
        synchronized(customSigByKey) { customSigByKey.remove(key) }
        synchronized(customHashKeyByKey) { customHashKeyByKey.remove(key) }
    }

    fun invalidate(key: String, type: String) {
        // 第466批：失效连带清签名账本，防删条目后同键新图误复用旧签名
        clearCustomSig466(key)
        val base = cacheKey(key, type)
        cache.remove(base)
        cache.remove(CoverCacheKeys.customKey(key, type))
        val fpKey = fingerprintedKey(key, type)
        cache.snapshot().keys.filter { it == fpKey || (it.startsWith(base + "|") && it != CoverCacheKeys.customKey(key, type)) }.forEach { cache.remove(it) }
        synchronized(failedAt) { failedAt.keys.filter { it.startsWith(base) }.toList().forEach { failedAt.remove(it) } }
        synchronized(failedCount) { failedCount.keys.filter { it.startsWith(base) }.toList().forEach { failedCount.remove(it) } }
        coverVersion++
    }

    /** 手动「刷新封面」：只清除该条目的自动封面缓存与失败标记并触发重新生成；
     *  自定义封面（本地明文 / 保险箱密文）缓存与文件均不受影响。 */
    fun refresh(key: String, type: String) {
        for (ck in CoverCacheKeys.keysToInvalidateOnRefresh(key, type)) {
            cache.remove(ck)
            failedAt.remove(ck)
            synchronized(failedCount) { failedCount.remove(ck) }
            // 第215批：刷新只清自动封面，自定义哈希变体键须一并保留（旧口径只排除裸键，哈希变体会被误清后静默回退自动图）
            cache.snapshot().keys.filter { it.startsWith(ck + "|") && !CoverCacheKeys.isCustomKey(it, key, type) }.forEach { cache.remove(it) }
            synchronized(failedAt) { failedAt.keys.filter { it.startsWith(ck) }.toList().forEach { failedAt.remove(it) } }
            synchronized(failedCount) { failedCount.keys.filter { it.startsWith(ck) }.toList().forEach { failedCount.remove(it) } }
        }
        coverVersion++
    }

    /** 清空全部缩略图内存缓存（缓存管理「清理」时调用；只清内存，不删自定义封面文件）。 */
    fun clearAll() {
        cache.evictAll()
        synchronized(failedAt) { failedAt.clear() }
        synchronized(failedCount) { failedCount.clear() }
        synchronized(customSigByKey) { customSigByKey.clear() }
        synchronized(customHashKeyByKey) { customHashKeyByKey.clear() }
        coverVersion++
    }

    /** 第202批：节点删改或内容替换后失效该保险箱条目的全部封面键（含自定义变体与失败标记），不落盘。 */
    fun invalidateVaultKey(key: String) {
        clearCustomSig466(key)
        fun belongs(cacheKey: String): Boolean {
            val sep = cacheKey.indexOf('|')
            if (sep < 0) return false
            val afterType = cacheKey.substring(sep + 1)
            return afterType == key || afterType.startsWith(key + "|")
        }
        cache.snapshot().keys.filter { belongs(it) }.forEach { cache.remove(it) }
        synchronized(failedAt) {
            failedAt.keys.filter { belongs(it) }.toList().forEach { failedAt.remove(it) }
        }
        synchronized(failedCount) {
            failedCount.keys.filter { belongs(it) }.toList().forEach { failedCount.remove(it) }
        }
    }

    /** 保险箱锁定时清掉内存里的保险箱缩略图。 */
    fun clearVault() {
        synchronized(customSigByKey) { customSigByKey.keys.filter { it.startsWith("v:") }.toList().forEach { clearCustomSig466(it) } }
        // 第202批：按首竖线后条目键判保险箱（CoverCacheKeys.isVaultCacheKey），本地路径含该子串不再误清
        val keys = cache.snapshot().keys.filter { CoverCacheKeys.isVaultCacheKey(it) }
        keys.forEach { cache.remove(it) }
        synchronized(failedAt) {
            failedAt.keys.filter { CoverCacheKeys.isVaultCacheKey(it) }.forEach { failedAt.remove(it) }
        }
        synchronized(failedCount) {
            failedCount.keys.filter { CoverCacheKeys.isVaultCacheKey(it) }.forEach { failedCount.remove(it) }
        }
    }

    /**
     * 加载封面：漫画 = 第一页、视频 = 首帧；小说返回 null（由界面绘制文字封面）。
     * 失败返回 null，并在 [FAILED_RETRY_MS]（60 秒）后允许重试。
     */
    fun load(context: Context, key: String, type: String, title: String): Bitmap? {
        // 自定义封面优先（本地明文 jpg / 保险箱密文 .enc 解密后解码）
        // 第132批：先读字节算内容哈希再查缓存，同键换图必换键；旧哈希自定义键一并淘汰防串图。
        val customBytes = loadCustomCoverBytes(key)
        if (customBytes != null) {
            val hk = CoverCacheKeys.customKey(key, type, CoverCacheKeys.shortHash(customBytes))
            cache.get(hk)?.let { return it }
            val bmp = decodeImageThumb(customBytes, MAX_DIMEN)
            if (bmp != null) {
                // 第202批：解码期间若保险箱已上锁则不回填缓存（返回值仍交调用方当次展示，cached 在锁定态恒不对外返回）
                if (key.startsWith("v:") && ContentStores.vault?.unlocked?.value != true) return bmp
                cache.snapshot().keys.filter { CoverCacheKeys.isCustomCoverKey(it, key, type) && it != hk }.forEach { cache.remove(it) }
                cache.put(hk, bmp)
                // 第466批：记账当前文件签名供后续 cached 与 load 复用，签名由文件长与修改时间构成不含明文
                val sig466 = currentCustomSignature466(key)
                if (sig466.isNotEmpty()) recordCustomSig466(key, sig466, hk)
                return bmp
            }
            // 自定义图损坏/零字节：落到自动封面流程（不再直接沿用旧内存图）
        } else {
            cache.snapshot().keys.filter { CoverCacheKeys.isCustomCoverKey(it, key, type) }.forEach { cache.remove(it) }
        }
        if (type != MediaLibrary.TYPE_MANGA && type != MediaLibrary.TYPE_VIDEO) return null
        // Batch112: auto-cover key carries source fingerprint; changed source (even same size) misses old bitmap and regenerates.
        val ck = fingerprintedKey(key, type)
        cache.get(ck)?.let { return it }
        val failedTime = failedAt[ck]
        if (failedTime != null) {
            val prevCount = failedCount[ck] ?: 0
            val retryMs = CoverCacheKeys.failureRetryMs(prevCount)
            if (System.currentTimeMillis() - failedTime < retryMs) return null
            failedAt.remove(ck)
        }
        if (key.startsWith("v:") && ContentStores.vault?.unlocked?.value != true) return null
        // 第466批：同键并发去重——生成段进本键条纹锁，后到者等锁释放后先复查缓存与失败窗再决定是否生成
        val stripe466 = loadStripes466[CoverCacheKeys.stripeIndexFor466(ck, loadStripes466.size)]
        synchronized(stripe466) {
            cache.get(ck)?.let { return it }
            val failedTimeInner = failedAt[ck]
            if (failedTimeInner != null) {
                val prevCountInner = failedCount[ck] ?: 0
                if (System.currentTimeMillis() - failedTimeInner < CoverCacheKeys.failureRetryMs(prevCountInner)) return null
            }
        val bitmap = try {
            when (type) {
                MediaLibrary.TYPE_MANGA -> loadMangaCover(context.applicationContext, key)
                MediaLibrary.TYPE_VIDEO -> loadVideoCover(key)
                else -> null
            }
        } catch (e: Throwable) {
            if (e is OutOfMemoryError) cache.evictAll()
            null
        }
        if (bitmap != null) {
            // 第202批：生成期间已上锁则不回填自动封面缓存，防 clearVault 后迟到写入复活锁定态图
            if (!(key.startsWith("v:") && ContentStores.vault?.unlocked?.value != true)) {
                // 第312批：源文件已替换（指纹变了）时旧指纹键一并淘汰，避免旧图在 24MB 内存缓存里永久占位等回串，
                // 失败账本同口径：仅当前指纹键的账目保留，旧指纹失败标记一并清掉。
                val stalePrefix = CoverCacheKeys.autoKeyPrefix(key, type)
                cache.snapshot().keys.filter { it.startsWith(stalePrefix) && it != ck && !CoverCacheKeys.isCustomCoverKey(it, key, type) }.forEach { cache.remove(it) }
                cache.put(ck, bitmap)
            }
            failedAt.remove(ck)
            synchronized(failedCount) { failedCount.remove(ck) }
            // 第362批：成功清账一并递增版本，使同键占位状态同步刷新
            failureVersion++
            synchronized(failedAt) { failedAt.keys.filter { it.startsWith(CoverCacheKeys.autoKeyPrefix(key, type)) && it != ck }.toList().forEach { failedAt.remove(it) } }
            synchronized(failedCount) { failedCount.keys.filter { it.startsWith(CoverCacheKeys.autoKeyPrefix(key, type)) && it != ck }.toList().forEach { failedCount.remove(it) } }
        } else {
            recordFailure(ck)
        }
        return bitmap
        }
    }

    // 第312批：失败账本记账收口——写入前若已达上限先淘汰最旧一条（按失败时刻），使 failedAt 与 failedCount 有界；
    // 同键重复失败只更新时刻与连败计数，不触发淘汰。双账同键同进同退，避免一侧先被掏空后退避档位错位。
    private fun recordFailure(cacheKey: String) {
        val now = System.currentTimeMillis()
        synchronized(failedAt) {
            if (cacheKey !in failedAt && CoverCacheKeys.shouldEvictOldestFailure(failedAt.size)) {
                val oldestKey = failedAt.minByOrNull { it.value }?.key
                if (oldestKey != null) {
                    failedAt.remove(oldestKey)
                    synchronized(failedCount) { failedCount.remove(oldestKey) }
                }
            }
            failedAt[cacheKey] = now
        }
        synchronized(failedCount) { failedCount[cacheKey] = (failedCount[cacheKey] ?: 0) + 1 }
        // 第362批：失败记账后递增版本，触发已显示占位重组转失败文案
        failureVersion++
    }

    /** 第132批：取自定义封面原始字节（保险箱解密字节仅内存不落盘；锁定/缺失/超限回 null），供哈希键与解码共用。 */
    private fun loadCustomCoverBytes(key: String): ByteArray? {
        val file = MediaLibrary.customCoverFile(key) ?: return null
        val vault = key.startsWith("v:")
        if (vault && me.zhanghai.android.files.core.content.ContentStores.vault?.unlocked?.value != true) return null
        return try {
            if (vault) {
                val enc = file.readBytes()
                if (enc.size > 16 * 1024 * 1024) return null
                me.zhanghai.android.files.core.content.VaultMetadataCiphers.openChunk(enc)
            } else {
                if (file.length() > 16 * 1024 * 1024) return null
                file.readBytes()
            }
        } catch (e: Exception) { null }
    }

    private fun loadCustomCover(key: String): Bitmap? =
        loadCustomCoverBytes(key)?.let { decodeImageThumb(it, MAX_DIMEN) }

    private fun sourceSize(key: String): Long = if (key.startsWith("v:")) {
        ContentStores.vault?.findNode(key.removePrefix("v:"))?.size ?: -1L
    } else {
        File(key.removePrefix("f:")).let { if (it.exists()) it.length() else -1L }
    }

    /** 取文件/保险箱节点的真实文件名（媒体库标题可能是去掉扩展名后的名字）。 */
    private fun sourceName(key: String, title: String): String = if (key.startsWith("v:")) {
        ContentStores.vault?.findNode(key.removePrefix("v:"))?.name
            ?: title.ifBlank { key.substringAfterLast('/') }
    } else {
        File(key.removePrefix("f:")).name
    }

    private fun loadMangaCover(context: Context, key: String): Bitmap? {
        val size = sourceSize(key)
        if (size < 0 || size > MAX_MANGA_BYTES) return null
        val book = MangaBooks.open(context, key, sourceName(key, ""))
        try {
            if (book.pageCount <= 0) return null
            return decodeImageThumb(book.pageBytes(0), MAX_DIMEN)
        } finally {
            runCatching { book.close() }
        }
    }

    private fun decodeImageThumb(bytes: ByteArray, maxDimen: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        // 第281批：封面采样同时受最长边与总像素预算约束，防极端宽高比长图解出巨幅位图
        val sample = ImageDecodeRules.sampleSizeForThumb(bounds.outWidth, bounds.outHeight, maxDimen)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun loadVideoCover(key: String): Bitmap? {
        val size = sourceSize(key)
        if (size < 0) return null
        val retriever = MediaMetadataRetriever()
        var vaultReader: ContentReader? = null
        try {
            if (key.startsWith("v:")) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
                val reader = ContentStores.vault?.openReader(key.removePrefix("v:")) ?: return null
                vaultReader = reader
                retriever.setDataSource(VaultMediaDataSource(reader, size))
            } else {
                retriever.setDataSource(key.removePrefix("f:"))
            }
            val frame = retriever.getFrameAtTime(-1L) ?: retriever.getFrameAtTime(0L) ?: return null
            val maxDim = maxOf(frame.width, frame.height)
            if (maxDim <= MAX_DIMEN) return frame
            val scale = MAX_DIMEN.toFloat() / maxDim
            val scaled = Bitmap.createScaledBitmap(
                frame,
                (frame.width * scale).toInt().coerceAtLeast(1),
                (frame.height * scale).toInt().coerceAtLeast(1),
                true
            )
            if (scaled != frame) frame.recycle()
            return scaled
        } finally {
            runCatching { retriever.release() }
            runCatching { vaultReader?.close() }
        }
    }

    /** 把保险箱随机读取器包装成 MediaMetadataRetriever 可用的数据源（API 23+）。 */
    private class VaultMediaDataSource(
        private val reader: ContentReader,
        private val length: Long
    ) : MediaDataSource() {
        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int =
            reader.read(position, buffer, offset, size)

        override fun getSize(): Long = length

        override fun close() {}
    }
}

/** 媒体库封面缩略图（尺寸由调用方传入，书架卡片为 2:3 竖版）。 */
@Composable
fun MediaThumbnail(
    key: String,
    type: String,
    title: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    // 第362批：书架卡片封面下方已有同名标题时传 false 不在封面内双报标题（拼贴格等无下方标题处默认显示）
    showCoverTitle: Boolean = true
) {
    val context = LocalContext.current
    val coverVersion = MediaThumbnails.coverVersion
    val fingerprint = MediaThumbnails.currentFingerprint(key)
    // 第362批：订阅失败账本版本（失败记账后递增使占位转失败文案，加载中与失败不再同面难分辨）
    val failureVersion362 = MediaThumbnails.failureVersion
    var bitmap by remember(key, type, coverVersion, fingerprint) { mutableStateOf(MediaThumbnails.cached(key, type)) }
    LaunchedEffect(key, type, coverVersion, failureVersion362, fingerprint) {
        // 先取当前缓存（含自定义封面）展示；无缓存则后台重新生成（刷新封面后强制重新生成）
        bitmap = MediaThumbnails.cached(key, type)
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                MediaThumbnails.load(context.applicationContext, key, type, title)
            }
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        when {
            bmp != null -> Image(
                bitmap = bmp.asImageBitmap(),
                // 第393批：书架卡封面 showCoverTitle=false 时图片描述回空不与下方同名 CardTitle 双报（拼贴无下方标题仍以标题作描述）
                contentDescription = me.zhanghai.android.files.ui.media.MediaCardInfoUi381.coverDescription393(title, showCoverTitle),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            type == MediaLibrary.TYPE_NOVEL -> NovelCover(title, Modifier.fillMaxSize(), showCoverTitle)
            else -> PlaceholderCover(type, Modifier.fillMaxSize(), MediaThumbnails.isFailed(key, type))
        }
    }
}

private val NOVEL_COVER_COLORS = listOf(
    listOf(Color(0xFF6D5BD0), Color(0xFF37316E)),
    listOf(Color(0xFF2E7D8A), Color(0xFF17414A)),
    listOf(Color(0xFFB35C4A), Color(0xFF5E2D24)),
    listOf(Color(0xFF4A7A4E), Color(0xFF25402A)),
    listOf(Color(0xFF8A6A2F), Color(0xFF4A3718))
)

@Composable
private fun NovelCover(title: String, modifier: Modifier = Modifier, showCoverTitle: Boolean = true) {
    val colors = NOVEL_COVER_COLORS[(title.hashCode() and 0x7fffffff) % NOVEL_COVER_COLORS.size]
    Box(
        modifier = modifier.background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = LoadFeedback.novelCoverTitleText(title, showCoverTitle),
                // 第121批：封面渐变底恒为深彩色五档（最浅 6D5BD0 对白字 >4.5 已复算），白字保持不随主题变；次要「小说」白 0.75 叠最浅底对比约 3.7，仅作装饰性小字既有口径不硬改
                color = Color.White,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            // 第362批：封面标题隐藏时主字已是类型字样，不再叠第二行重复类型字
            if (showCoverTitle) Spacer(Modifier.height(6.dp))
            if (showCoverTitle) Text(
                text = "小说",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun PlaceholderCover(type: String, modifier: Modifier = Modifier, failed: Boolean = false) {
    Column(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 第362批：真加载中（无失败标记）转圈加短名，失败只显短名加加载失败字样不转圈，两状态分得清（与失败图标重复面已合并为一行文案）
        if (!failed) CircularProgressIndicator(Modifier.padding(bottom = 4.dp).size(14.dp))
        // 第600批：占位失败读屏——失败时整句讲解名，加载中回空由界面不设（类型短名与转圈口径不变）
        val failureDesc600 = LoadFeedback.placeholderFailureDescription600(failed)
        Text(
            text = LoadFeedback.placeholderStateLabel(type, failed),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = if (failureDesc600.isNotEmpty()) Modifier.semantics { contentDescription = failureDesc600 } else Modifier
        )
    }
}
