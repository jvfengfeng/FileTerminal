/*
 * 漫画书源：图片文件夹（本地/保险箱）、ZIP/CBZ、7z、CBR/RAR 统一抽象为按页读取字节。
 * ZIP / 本地归档按需随机读取；保险箱内的压缩包先用主密钥流式加密写入缓存再按需读取；
 * RAR / 7z 解包图片到 cacheDir 缓存目录（带单页大小、总量上限、TTL 与容量淘汰）。
 * 保险箱缓存一律密文落盘（*.enc）：归档与解包页都用同一流式分块格式，阅读时解密到内存，
 * 进程被杀/上锁后磁盘只剩密文；临时明文只在内存与短时 .tmp 中出现，用后立即删除。
 */

package me.zhanghai.android.files.reader

import android.content.Context
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import me.zhanghai.android.files.core.media.MediaFileClassifier
import me.zhanghai.android.files.core.media.MediaFileInspector
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import com.github.junrar.Archive
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Collections
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** 单页图片读取上限，避免异常大图一次性分配内存。 */
private const val MAX_PAGE_BYTES = 48 * 1024 * 1024
/** 漫画解包缓存总容量上限与最长保留时间。 */
private const val CACHE_MAX_BYTES = 512L * 1024 * 1024
private const val CACHE_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
private const val MAX_PAGE_MB = MAX_PAGE_BYTES / (1024 * 1024)
/** 单个漫画归档/文件夹允许的最大图片页数，防止大量极小图片拖垮扫描与缓存。 */
private const val MAX_ENTRY_COUNT = 5000
/** 最近刚创建/使用的缓存目录在容量淘汰时予以保留，避免误删正在被其它线程读取的缓存。 */
private const val RECENT_CACHE_GUARD_MS = 60_000L

interface MangaBook : Closeable {
    val title: String
    val pageCount: Int
    @Throws(IOException::class)
    fun pageBytes(index: Int): ByteArray
    override fun close() {}
}

object MangaBooks {
    val IMAGE_EXTS = MediaFileClassifier.IMAGE_EXTS

    fun extensionOf(name: String): String = MediaFileClassifier.extensionOf(name)

    fun isImageName(name: String): Boolean = MediaFileClassifier.isImageName(name)

    // 第249批：归档页条目纯逻辑。macOS 压缩包常带 __MACOSX/._xxx 资源叉条目，扩展名同为图片但内容非图，
    // 若混入页列表会占页并解码失败；与 MediaFileClassifier.zipContainsImages 同口径排除
    // （任一路径段为 __MACOSX 或文件名以 ._* 开头），其余仍按图片扩展名判定。
    fun isMangaPageEntryName(entryName: String): Boolean {
        val segments = entryName.replace('\\', '/').split('/')
        if (segments.any { it == "__MACOSX" }) return false
        val base = segments.lastOrNull().orEmpty()
        if (base.startsWith("._")) return false
        return isImageName(entryName)
    }

    // 第249批：临时明文是否可被 pruneCache 清理的纯逻辑。在用书的解密临时文件登记在活文件集后不得删除。
    fun isPrunableTempFile(file: File, livePlainPaths: Set<String>): Boolean =
        file.name.endsWith(".tmp") && file.absolutePath !in livePlainPaths

    // 第326批：pruneCache 整目录淘汰前的活明文判定纯逻辑。目录内任一路径命中活文件集即整目录本轮保留，
    // 防止 TTL 与容量淘汰整目录删除在用保险箱 ZIP 临时明文（第249批只保护了逐文件 .tmp 删除路径）。
    fun dirContainsLivePlainTemp(filePaths: List<String>, livePlainPaths: Set<String>): Boolean =
        filePaths.any { it in livePlainPaths }

    // 第326批：页读取失败文案纯逻辑——无 message 时透出异常类名与 IO 阶段，不再笼统读取失败；
    // 有可读中文细节时保留原细节（截断防超长），永不含本地全路径或保险箱页名。
    fun pageReadFailureDetail(error: Throwable?): String {
        val detail = (error?.message ?: "").trim()
        if (detail.isNotEmpty() && error != null && error.javaClass.simpleName != "IOException" && detail == error.javaClass.simpleName) {
            return detail
        }
        if (detail.isNotEmpty()) return detail.take(60)
        return error?.javaClass?.simpleName?.ifEmpty { "IOException" } ?: "IOException"
    }

    /** 点击直接进入漫画阅读器的归档格式（zip 保持文件管理器原有“打开为文件夹”行为）。 */
    fun isMangaArchive(name: String): Boolean = MediaFileClassifier.isMangaArchive(name)

    /** zip 内是否包含图片条目（供点击 .zip 时判断是漫画包还是普通压缩包）。 */
    fun zipContainsImages(file: File): Boolean = MediaFileInspector.zipContainsImages(file)

    // 第277批：漫画分页条目归类纯逻辑（与打开链路同口径）。
    // 页序由打开时 NaturalOrder 排序决定，首图即封面，不在读取时重选；
    // 空条目（零字节）不是可显示图片，混入页列表会解码失败占页，按损坏条目跳过不整本失败；
    // 全部条目皆为空/资源叉时整本无可读页，走无图片失败文案。
    enum class PageReject(val label: String) { EMPTY("空条目"), RESOURCE_FORK("资源叉条目") }

    fun pageRejectReason(entryName: String, entrySize: Long): PageReject? = when {
        entrySize <= 0L -> PageReject.EMPTY
        else -> if (isMangaPageEntryName(entryName)) null else PageReject.RESOURCE_FORK
    }

    fun isUsablePageEntry(entryName: String, entrySize: Long): Boolean = pageRejectReason(entryName, entrySize) == null

    fun noUsablePagesMessage(rejectedEmpty: Int, rejectedFork: Int, totalImageEntries: Int): String = when {
        totalImageEntries <= 0 -> "压缩包内没有图片"
        rejectedFork > 0 && rejectedFork + rejectedEmpty >= totalImageEntries -> "压缩包内仅有资源叉条目，没有可读图片页"
        rejectedEmpty >= totalImageEntries -> "压缩包内的图片条目皆为空，没有可读图片页"
        else -> "压缩包内没有图片"
    }

    // 第277批：损坏归档分类纯逻辑——ZIP 损坏抛出的裸异常类名透出真实类别，不再笼统一句。
    fun archiveDamageLabel(error: Throwable?): String {
        var cursor: Throwable? = error
        var depth = 0
        while (cursor != null && depth < 6) {
            val simple = cursor.javaClass.simpleName
            if (simple == "ZipException" || simple == "EOFException") return "归档损坏"
            if (simple.contains("Zip") && simple.contains("Exception")) return "归档损坏"
            cursor = cursor.cause
            depth++
        }
        return "无法读取"
    }

    /** 任何可作为漫画打开的归档（含 zip，用于行内菜单与保险箱内）。 */
    fun isMangaFile(name: String): Boolean = MediaFileClassifier.isMangaFile(name)

    fun titleFromName(name: String): String = name.substringBeforeLast('.').trim().ifEmpty { name }

    fun open(context: Context, key: String, nameHint: String): MangaBook {
        val appContext = context.applicationContext
        pruneCache(appContext)
        val name = nameHint.ifBlank { key.substringAfterLast('/') }
        return if (key.startsWith("v:")) {
            val nodeId = key.substring(2)
            val node = ContentStores.vault?.findNode(nodeId) ?: throw IOException("条目已不在保险箱中")
            if (node.isDirectory) {
                val pages = ContentStores.vault?.listChildren(nodeId).orEmpty()
                    .filter { !it.isDirectory && isImageName(it.name) }
                    .sortedWith(compareBy(NaturalOrder) { it.name })
                    .map { it.id to it.name }
                if (pages.isEmpty()) throw IOException("文件夹里没有图片")
                if (pages.size > MAX_ENTRY_COUNT) {
                    throw IOException("图片页数过多（超过 $MAX_ENTRY_COUNT 页）")
                }
                VaultFolderMangaBook(node.name, pages)
            } else {
                // 节点真实文件名带扩展名，用它判断格式（调用方传入的标题可能已去掉扩展名）
                val realName = node.name.ifBlank { name }
                val title = titleFromName(realName)
                val cacheKey = "v:$nodeId"
                when (extensionOf(realName)) {
                    "zip", "cbz" -> {
                        // 密文归档解密到临时明文供 ZipFile 读取，关书时删除并清零临时明文
                        val archive = ensureVaultArchive(appContext, cacheKey, nodeId, "zip")
                        val plain = encryptedVaultArchive(appContext, archive)
                        livePlainTemps.add(plain.absolutePath)
                        try { CleanupZipMangaBook(title, plain) } catch (e: Exception) { livePlainTemps.remove(plain.absolutePath); deletePlainTemp(plain); throw e }
                    }
                    "cbr", "rar" -> {
                        val archive = ensureVaultArchive(appContext, cacheKey, nodeId, "rar")
                        val plain = encryptedVaultArchive(appContext, archive)
                        try { extractRarBook(appContext, title, cacheKey, plain, extractFingerprint(node.size, node.lastModified)) } finally { deletePlainTemp(plain) }
                    }
                    "7z" -> {
                        val archive = ensureVaultArchive(appContext, cacheKey, nodeId, "7z")
                        val plain = encryptedVaultArchive(appContext, archive)
                        try { extract7zBook(appContext, title, cacheKey, plain, extractFingerprint(node.size, node.lastModified)) } finally { deletePlainTemp(plain) }
                    }
                    else -> throw IOException("不支持的漫画格式")
                }
            }
        } else {
            val file = File(key.removePrefix("f:"))
            if (file.isDirectory) {
                val pages = (file.listFiles() ?: emptyArray())
                    .filter { it.isFile && isImageName(it.name) }
                    .sortedWith(compareBy(NaturalOrder) { it.name })
                if (pages.isEmpty()) throw IOException("文件夹里没有图片")
                if (pages.size > MAX_ENTRY_COUNT) {
                    throw IOException("图片页数过多（超过 $MAX_ENTRY_COUNT 页）")
                }
                FileListMangaBook(titleFromName(file.name), pages)
            } else {
                when (extensionOf(file.name)) {
                    "zip", "cbz" -> ZipFileMangaBook(titleFromName(file.name), file)
                    "cbr", "rar" -> extractRarBook(appContext, titleFromName(file.name), key, file)
                    "7z" -> extract7zBook(appContext, titleFromName(file.name), key, file)
                    else -> {
                        if (isImageName(file.name)) {
                            FileListMangaBook(titleFromName(file.name), listOf(file))
                        } else {
                            throw IOException("不支持的漫画格式")
                        }
                    }
                }
            }
        }
    }

    // ---- 具体书源 ----

    private class FileListMangaBook(override val title: String, private val files: List<File>) : MangaBook {
        override val pageCount: Int get() = files.size
        override fun pageBytes(index: Int): ByteArray {
            val file = files[index]
            if (file.length() > MAX_PAGE_BYTES) {
                throw IOException("第 ${index + 1} 页图片过大（超过 $MAX_PAGE_MB MB）")
            }
            return FileInputStream(file).use { BookLoader.readAll(it, MAX_PAGE_BYTES) }
        }
    }

    private class VaultFolderMangaBook(
        override val title: String,
        private val pages: List<Pair<String, String>>
    ) : MangaBook {
        override val pageCount: Int get() = pages.size
        override fun pageBytes(index: Int): ByteArray {
            val id = pages[index].first
            val reader = ContentStores.vault?.openReader(id) ?: throw IOException("无法解密第 ${index + 1} 页")
            return reader.use { BookLoader.readAll(it.inputStream(), MAX_PAGE_BYTES) }
        }
    }

    private class ZipFileMangaBook(override val title: String, file: File) : MangaBook {
        // CI #682：第467批真实文件测试发现截断 PK 头时 ZipFile 构造即抛 ZipException（zip END header not found），
        // 发生在 entries 初始化之前绕过下方损坏归类包装，会以裸 ZipException 直达阅读器显笼统失败；
        // 此处在构造点补同批口径包装：IOException 一律包成归档损坏或无法读取加原信息，其余异常原样透出。
        private val zip = try { ZipFile(file) } catch (e: IOException) { throw IOException(archiveDamageLabel(e) + "：" + (e.message ?: e.javaClass.simpleName), e) }
        // 边遍历边计数：发现超过页数上限立即中止，不先把全部条目收集进列表；
        // 任何异常（页数超限、损坏归档等）都会先关闭 ZipFile 再抛出
        private val entries: List<ZipEntry> = try {
            val collected = ArrayList<ZipEntry>()
            var rejectedEmpty = 0
            var rejectedFork = 0
            var totalImageEntries = 0
            val enumeration = zip.entries()
            while (enumeration.hasMoreElements()) {
                val entry = enumeration.nextElement()
                if (entry.isDirectory) continue
                if (!isImageName(entry.name)) continue
                val entrySize = entry.size
                if (isMangaPageEntryName(entry.name)) totalImageEntries++
                // 第277批：零字节图片条目不是可显示页，跳过不整本失败；资源叉沿用第249批过滤口径。
                when (pageRejectReason(entry.name, entrySize)) {
                    PageReject.EMPTY -> rejectedEmpty++
                    PageReject.RESOURCE_FORK -> rejectedFork++
                    null -> Unit
                }
                if (!isUsablePageEntry(entry.name, entrySize)) continue
                if (collected.size >= MAX_ENTRY_COUNT) {
                    throw IOException("图片页数过多（超过 $MAX_ENTRY_COUNT 页）")
                }
                collected.add(entry)
            }
            if (collected.isEmpty()) {
                throw IOException(noUsablePagesMessage(rejectedEmpty, rejectedFork, totalImageEntries))
            }
            collected.sortWith(compareBy(NaturalOrder) { it.name })
            collected
        } catch (t: Throwable) {
            runCatching { zip.close() }
            // 第277批：损坏归档透出真实类别（页数上限等既有 IOException 原样透出，不改写）。
            if (t is IOException && t.message != null && (t.message!!.contains("图片页数过多") || t.message!!.contains("没有可读") || t.message!!.contains("没有图片"))) throw t
            if (t is IOException) throw IOException(archiveDamageLabel(t) + "：" + (t.message ?: t.javaClass.simpleName), t)
            throw t
        }

        override val pageCount: Int get() = entries.size

        // 第249批：阅读器分页预加载与页面图可在 IO 线程并发调同一 ZipFile（libcore 并发解压非线程安全，
        // 可抛同步异常且无 message → 笼统“读取失败”）；串行化单书页读取，关书同步等待在途读结束。
        private val ioLock = Any()
        override fun pageBytes(index: Int): ByteArray = synchronized(ioLock) {
            zip.getInputStream(entries[index]).use { BookLoader.readAll(it, MAX_PAGE_BYTES) }
        }

        override fun close() {
            synchronized(ioLock) { zip.close() }
        }
    }

    /** 保险箱 ZIP：打开临时明文的 ZipFile，关书时删除并清零临时明文。 */
    private class CleanupZipMangaBook(title: String, private val plain: File) : MangaBook {
        private val delegate = ZipFileMangaBook(title, plain)
        override val title: String get() = delegate.title
        override val pageCount: Int get() = delegate.pageCount
        override fun pageBytes(index: Int): ByteArray = delegate.pageBytes(index)
        override fun close() { try { delegate.close() } finally { livePlainTemps.remove(plain.absolutePath); deletePlainTemp(plain) } }
    }

    // ---- 缓存目录管理 ----

    private fun cacheRoot(context: Context): File = File(context.cacheDir, "manga")

    private fun hashKey(key: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder()
        for (i in 0 until 8) {
            sb.append(String.format(Locale.ROOT, "%02x", digest[i]))
        }
        return sb.toString()
    }

    /** Batch112: source fingerprint for extraction reuse (size+mtime). */
    fun extractFingerprint(size: Long, mtimeMillis: Long): String = size.toString() + ":" + mtimeMillis.toString()

    private fun writeExtractMeta(dir: File, fingerprint: String, sourceKey: String, ordered: List<File>) {
        runCatching {
            val lines = mutableListOf(fingerprint, sourceKey)
            ordered.forEach { lines.add(it.name) }
            File(dir, ".fp").writeText(lines.joinToString("\n"))
        }
    }

    private fun readExtractMeta(dir: File): Triple<String, String, List<String>>? {
        val meta = File(dir, ".fp")
        if (!meta.isFile) return null
        val lines = runCatching { meta.readLines() }.getOrNull() ?: return null
        if (lines.size < 2) return null
        return Triple(lines[0], lines[1], lines.drop(2).filter { it.isNotBlank() })
    }

    private fun reusableExtractFiles(dir: File, fingerprint: String): List<File>? {
        val meta = readExtractMeta(dir) ?: return null
        if (meta.first != fingerprint) return null
        if (meta.third.isEmpty()) return null
        val files = meta.third.map { File(dir, it) }
        if (files.any { !it.isFile || it.length() <= 0L }) return null
        return files
    }

    /** Batch112: true when a local extraction dir's source file (from .fp meta line 2) no longer exists. */
    fun localSourceMissing(metaSourceKey: String?, exists: (String) -> Boolean): Boolean {
        if (metaSourceKey == null || !metaSourceKey.startsWith("f:")) return false
        return !exists(metaSourceKey.removePrefix("f:"))
    }

    private fun isOrphanLocalExtract(dir: File): Boolean {
        val meta = readExtractMeta(dir) ?: return false
        return localSourceMissing(meta.second) { path -> File(path).exists() }
    }

    /**
     * 保险箱缓存代次：每次上锁清理时递增。缓存目录名带代次（varc_<gen>_<hash> / x_v_<gen>_<hash>），
     * 清理线程只删除旧代次目录，不会误删重新解锁后新生成的缓存。
     */
    // 第249批：在用保险箱 ZIP 解密临时明文的活文件登记（绝对路径）。关书删除时注销，pruneCache 跳过活文件，
    // 避免封面/相邻漫画的并发 open 在 prune 时删掉正在阅读的书的临时明文（此前 prune 无条件删全部 .tmp）。
    private val livePlainTemps: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    private fun livePlainTempSnapshot(): Set<String> = synchronized(livePlainTemps) { livePlainTemps.toSet() }

    private val cacheGenLock = Any()
    @Volatile
    private var vaultCacheGen = 0

    private fun currentVaultGen(): Int = vaultCacheGen

    /** 解包目录名：保险箱内容带代次（x_v_<gen>_<hash>），本地内容为 x_l_<hash>。 */
    private fun extractDir(context: Context, key: String): File {
        return if (key.startsWith("v:")) {
            File(cacheRoot(context), "x_v_${currentVaultGen()}_${hashKey(key)}")
        } else {
            File(cacheRoot(context), "x_l_${hashKey(key)}")
        }
    }

    /** 保险箱压缩包密文缓存文件（varc_<gen>_<hash>/archive.<ext>.enc），内容为流式分块密文。 */
    private fun vaultArchiveFile(context: Context, key: String, ext: String, gen: Int): File =
        File(File(cacheRoot(context), "varc_${gen}_${hashKey(key)}"), "archive.${ext}.enc")

    /**
     * 把密文归档缓存解密到同目录的临时明文文件供 ZipFile/解压库读取，用完调用方必须删除。
     * 临时文件命名 *.tmp，进程启动/上锁清理与 pruneCache 都会一并删除；正常路径由调用方 finally 删除并清零内容。
     */
    private fun encryptedVaultArchive(context: Context, encFile: File): File {
        if (!encFile.isEncryptedCacheFile()) return encFile
        val parentDir = encFile.parentFile ?: encFile.absoluteFile.parentFile
        parentDir.mkdirs()
        val plain = File.createTempFile("decrypted_", ".tmp", parentDir)
        FileOutputStream(plain).use { out ->
            FileInputStream(encFile).use { input ->
                VaultMetadataCiphers.openStream(input) { bytes, off, len ->
                    if (off != 0 || len != bytes.size) out.write(bytes, off, len) else out.write(bytes)
                }
            }
            out.flush(); out.fd.sync()
        }
        return plain
    }

    private fun File.isEncryptedCacheFile(): Boolean = name.endsWith(".enc")

    /** 删除解密临时明文并覆写清零（尽力；失败也删除文件）。 */
    private fun deletePlainTemp(file: File) {
        runCatching {
            if (file.exists() && file.length() in 1..(512L * 1024 * 1024)) {
                val zeros = ByteArray(64 * 1024)
                RandomAccessFile(file, "rw").use { raf ->
                    var remaining = raf.length(); raf.seek(0)
                    while (remaining > 0) { val n = minOf(remaining, zeros.size.toLong()).toInt(); raf.write(zeros, 0, n); remaining -= n }
                    raf.fd.sync()
                }
            }
        }
        runCatching { file.delete() }
    }

    /** 删除缓存目录；失败时不抛异常，但保留目录并记录日志（后续清理会再次尝试）。 */
    private fun deleteCacheDir(dir: File, reason: String): Boolean {
        val ok = runCatching { dir.deleteRecursively() }.getOrDefault(false)
        if (!ok || dir.exists()) {
            android.util.Log.w("MangaBooks", "清理缓存目录失败（$reason）: ${dir.name}")
            return false
        }
        return true
    }

    /**
     * 进程启动清理（组合根在应用启动、保险箱解锁前调用）：
     * 上一进程可能遗留保险箱明文的解包/归档缓存（varc_* / x_v_*），此时本进程尚无新的保险箱缓存，
     * 直接全部删除；并把内存代次抬升到不低于现存目录的最大代次——即使个别目录本次删除失败，
     * 之后上锁时的清理（新代次更大）也会将其纳入范围。
     */
    fun resetVaultCacheOnProcessStart(context: Context) {
        val dirs = cacheRoot(context.applicationContext).listFiles() ?: return
        var maxGen = currentVaultGen()
        for (dir in dirs) {
            val name = dir.name
            if (!name.startsWith("varc_") && !name.startsWith("x_v_")) continue
            val gen = generationOf(name)
            if (gen > maxGen) maxGen = gen
            if (dir.isDirectory) {
                deleteCacheDir(dir, "进程启动清理旧保险箱缓存")
            }
        }
        synchronized(cacheGenLock) {
            if (vaultCacheGen < maxGen) vaultCacheGen = maxGen
        }
    }

    /**
     * 进程启动清理的后台版本（第 103 批）：仅在缓存根目录下做一次轻量列举来抬升内存代次
     * （列举本身是单目录、数量有限），实际删除旧保险箱明文缓存目录放到调用方后台线程执行，
     * 避免启动路径在主线程同步 deleteRecursively 大目录树拖慢冷启动。代次抬升必须同步完成：
     * 之后新缓存使用 >= maxGen 的代次，旧目录（代次 < 新 maxGen 的目录在下次上锁清理时
     * 仍会被代次比较纳入，或在本函数后台删除范围内）不会被误用为当前代次。
     * 调用方须在后台线程调用本函数；返回旧目录列表由调用方自行删除（或忽略，留待下次启动/上锁清理）。
     */
    fun resetVaultCacheOnProcessStartLight(context: Context): List<File> {
        val dirs = cacheRoot(context.applicationContext).listFiles()?.toList().orEmpty()
        val picked = staleVaultDirs(dirs)
        synchronized(cacheGenLock) {
            if (vaultCacheGen < picked.maxGen) vaultCacheGen = picked.maxGen
        }
        return picked.staleDirs // 代次下限即当前全局代次（vaultCacheGen 只增不减），无需另行抬升
    }

    /** 启动清理的纯选择逻辑：从缓存根目录条目中挑出保险箱遗留目录（varc_/x_v_ 前缀且为目录）、
     *  并算出名字中代次的最大值（无法解析按 -1 计，不抬升代次）；local 缓存 x_l_ 与普通文件不入选。 */
    fun staleVaultDirs(entries: List<File>): StaleVaultPick {
        // 纯函数从 0 起算（不读全局代次）：maxGen 只由本次条目决定，单测可确定性复算；
        // Light 包装器再以全局代次为下限抬升（见 resetVaultCacheOnProcessStartLight）。
        var maxGen = 0
        val stale = ArrayList<File>()
        for (dir in entries) {
            val name = dir.name
            if (!name.startsWith("varc_") && !name.startsWith("x_v_")) continue
            val gen = generationOf(name)
            if (gen > maxGen) maxGen = gen
            if (dir.isDirectory) stale.add(dir)
        }
        return StaleVaultPick(stale, maxGen)
    }

    data class StaleVaultPick(val staleDirs: List<File>, val maxGen: Int)

    /** 清理某个 key 对应的解包/归档缓存（保险箱节点被删除时调用）。 */
    fun evictCache(context: Context, key: String) {
        runCatching {
            val root = cacheRoot(context.applicationContext)
            val hash = hashKey(key)
            val vault = key.startsWith("v:")
            root.listFiles()?.forEach { dir ->
                if (!dir.isDirectory) return@forEach
                val name = dir.name
                val match = if (vault) {
                    (name.startsWith("varc_") || name.startsWith("x_v_")) && name.endsWith("_$hash")
                } else {
                    name == "x_l_$hash"
                }
                if (match) deleteCacheDir(dir, "节点删除淘汰缓存")
            }
        }
    }

    /**
     * 递增保险箱缓存代次并返回新代次。必须在上锁流程持锁阶段同步调用，
     * 使后台清理线程运行前产生的新缓存就已经使用新代次，不会被清理线程误删。
     */
    fun newVaultGeneration(): Int = synchronized(cacheGenLock) {
        vaultCacheGen += 1
        vaultCacheGen
    }

    /** 缓存目录名中的代次（varc_<gen>_<hash> / x_v_<gen>_<hash>）；无法解析返回 -1。 */
    private fun generationOf(name: String): Int {
        val rest = when {
            name.startsWith("varc_") -> name.substring("varc_".length)
            name.startsWith("x_v_") -> name.substring("x_v_".length)
            else -> return -1
        }
        return rest.substringBefore('_').toIntOrNull() ?: -1
    }

    /**
     * 清理保险箱内容的全部磁盘缓存（上锁时调用，避免明文解包副本在锁后残留）。
     * 只删除代次低于 [generation] 的旧缓存目录；重新解锁后以新代次创建的缓存不会被误删。
     * 上锁时已同步递增代次（[newVaultGeneration]），本函数可在后台线程安全执行。
     */
    fun clearVaultCache(context: Context, generation: Int) {
        val dirs = cacheRoot(context.applicationContext).listFiles() ?: return
        for (dir in dirs) {
            val name = dir.name
            if (!name.startsWith("varc_") && !name.startsWith("x_v_")) continue
            val gen = generationOf(name)
            if (gen < generation) deleteCacheDir(dir, "上锁清理代次<$generation")
        }
    }

    /**
     * 按 TTL 与总容量上限清理缓存：删除过期目录；超容量时从最久未使用的目录开始淘汰
     * （最近 60 秒内使用过的目录视为可能正在读取，不参与本轮淘汰）。
     * 启动时（后台线程）以及每次打开漫画前调用。
     */
    @Synchronized
    fun pruneCache(context: Context) {
        val root = cacheRoot(context.applicationContext)
        val dirs = root.listFiles() ?: return
        val now = System.currentTimeMillis()
        var total = 0L
        val live = ArrayList<Pair<File, Long>>()
        for (dir in dirs) {
            if (!dir.isDirectory) {
                runCatching { dir.delete() }
                continue
            }
            // 清理异常退出遗留的临时文件（pruneCache 与 ensureVaultArchive 同为 @Synchronized，不会删到正在写的文件）；
            // 第249批：正在阅读的保险箱 ZIP 临时明文已登记活文件集，跳过清理避免并发 open 在此删掉在用明文。
            val livePaths = livePlainTempSnapshot()
            dir.listFiles()?.forEach { f ->
                if (f.isFile && isPrunableTempFile(f, livePaths)) runCatching { f.delete() }
            }
            // Batch112: local source deleted -> drop its orphan extraction cache instead of leaving it until TTL.
            if (dir.name.startsWith("x_l_") && isOrphanLocalExtract(dir)) {
                runCatching { dir.deleteRecursively() }
                continue
            }
            var size = 0L
            var newest = dir.lastModified()
            dir.walkBottomUp().forEach { f ->
                if (f.isFile) {
                    size += f.length()
                    if (f.lastModified() > newest) newest = f.lastModified()
                }
            }
            if (now - newest > CACHE_MAX_AGE_MS) {
                // 第326批：整目录 TTL 淘汰同样跳过含活明文的目录，与逐文件 .tmp 清理同口径。
                val liveNow = livePlainTempSnapshot()
                val paths = ArrayList<String>()
                dir.walkBottomUp().forEach { f -> if (f.isFile) paths.add(f.absolutePath) }
                if (!dirContainsLivePlainTemp(paths, liveNow)) runCatching { dir.deleteRecursively() } else { total += size; live += dir to newest }
                continue
            }
            total += size
            live += dir to newest
        }
        if (total <= CACHE_MAX_BYTES) return
        live.sortedBy { it.second }.forEach { (dir, newest) ->
            if (total <= CACHE_MAX_BYTES) return@forEach
            if (now - newest < RECENT_CACHE_GUARD_MS) return@forEach
            val liveNow = livePlainTempSnapshot()
            val paths = ArrayList<String>()
            dir.walkBottomUp().forEach { f -> if (f.isFile) paths.add(f.absolutePath) }
            if (dirContainsLivePlainTemp(paths, liveNow)) return@forEach
            val size = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
            if (runCatching { dir.deleteRecursively() }.getOrDefault(false)) total -= size
        }
    }


    /**
     * 把保险箱内的压缩包流式解密到缓存文件（按节点 id + 当前代次缓存，内容不可变可复用）。
     * 同步执行：并发打开同一节点时串行化；临时文件使用唯一名称，避免互相覆盖。
     * 复制过程强制 512 MiB 上限，超限立即中止并清理，不会占满存储。
     */
    @Synchronized
    private fun ensureVaultArchive(
        context: Context,
        key: String,
        nodeId: String,
        ext: String
    ): File {
        val target = vaultArchiveFile(context, key, ext, currentVaultGen())
        if (target.exists() && target.length() in 1..CACHE_MAX_BYTES) {
            target.parentFile?.setLastModified(System.currentTimeMillis())
            return target
        }
        if (target.exists()) target.delete()
        val reader = ContentStores.vault?.openReader(nodeId) ?: throw IOException("无法读取保险箱文件")
        reader.use { r ->
            val dir = target.parentFile!!
            if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建缓存目录")
            val tmp = File.createTempFile("archive", ".tmp", dir)
            try {
                r.inputStream().use { input ->
                    var plainTotal = 0L
                    FileOutputStream(tmp).use { out ->
                        var cipherWritten = 0L
                        val written = VaultMetadataCiphers.sealStream(input) { bytes, off, len ->
                            // 写回调中途统计密文量，超上限立即中止（sealStream 会把异常转 -1 并删临时文件）
                            cipherWritten += len
                            if (cipherWritten > CACHE_MAX_BYTES + 16L * 1024 * 1024) throw IOException("文件过大（超过 ${CACHE_MAX_BYTES / (1024 * 1024)} MB）")
                            out.write(bytes, off, len)
                        }
                        if (written < 0) throw IOException("无法写入加密缓存")
                        plainTotal = written
                        if (plainTotal > CACHE_MAX_BYTES) throw IOException("文件过大（超过 ${CACHE_MAX_BYTES / (1024 * 1024)} MB）")
                        out.flush(); out.fd.sync()
                    }
                }
                if (!tmp.renameTo(target)) throw IOException("无法写入缓存文件")
            } catch (e: Exception) {
                runCatching { tmp.delete() }
                runCatching { target.delete() }
                if (e is IOException) throw e
                throw IOException(e.message ?: "无法读取保险箱文件", e)
            }
        }
        target.parentFile?.setLastModified(System.currentTimeMillis())
        return target
    }

    // ---- RAR / 7z 解包到缓存目录 ----

    /** 带字节上限的输出流：超过上限立即抛出 IOException，避免异常压缩包写满磁盘/内存。 */
    private class LimitedOutputStream(
        private val out: OutputStream,
        private val limit: Long,
        private val errorMessage: String
    ) : OutputStream() {
        var written = 0L
            private set

        private fun ensure(extra: Int) {
            if (written + extra > limit) throw IOException(errorMessage)
        }

        override fun write(b: Int) {
            ensure(1)
            out.write(b)
            written++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            ensure(len)
            out.write(b, off, len)
            written += len
        }

        override fun flush() = out.flush()
        override fun close() = out.close()
    }

    private fun pageLimitError(totalBytes: Long): String {
        val remaining = CACHE_MAX_BYTES - totalBytes
        return if (remaining < MAX_PAGE_BYTES) "压缩包解压后过大（超过 ${CACHE_MAX_BYTES / (1024 * 1024)} MB）"
        else "图片过大（超过 $MAX_PAGE_MB MB）"
    }

    /** 把解包页明文文件逐页加密为 *.enc（原明文文件随即删除），返回密文文件（保持顺序）。 */
    private fun encryptPageFiles(files: List<File>): List<File> {
        val outFiles = ArrayList<File>(files.size)
        for (f in files) {
            val enc = File(f.parentFile, f.name + ".enc")
            FileInputStream(f).use { input ->
                FileOutputStream(enc).use { out ->
                    val written = VaultMetadataCiphers.sealStream(input) { bytes, off, len -> out.write(bytes, off, len) }
                    if (written < 0) { runCatching { enc.delete() }; throw IOException("无法加密缓存页") }
                    out.flush(); out.fd.sync()
                }
            }
            deletePlainTemp(f)
            outFiles.add(enc)
        }
        return outFiles
    }

    /** 保险箱解包页书源：页面只以密文落盘，读取时解密到内存（单页上限保护）。 */
    private class EncryptedPagesMangaBook(override val title: String, private val files: List<File>) : MangaBook {
        override val pageCount: Int get() = files.size
        override fun pageBytes(index: Int): ByteArray {
            val baos = java.io.ByteArrayOutputStream()
            FileInputStream(files[index]).use { input ->
                VaultMetadataCiphers.openStream(input) { bytes, off, len ->
                    if (baos.size() + len > MAX_PAGE_BYTES) throw IOException("图片过大")
                    baos.write(bytes, off, len)
                }
            }
            return baos.toByteArray()
        }
    }

    private fun extractRarBook(
        context: Context,
        title: String,
        key: String,
        file: File,
        fingerprint: String? = null
    ): MangaBook {
        val dir = extractDir(context, key)
        val fp = fingerprint ?: extractFingerprint(file.length(), file.lastModified())
        val reused = reusableExtractFiles(dir, fp)
        if (reused != null) {
            dir.setLastModified(System.currentTimeMillis())
            return if (key.startsWith("v:")) EncryptedPagesMangaBook(title, reused) else FileListMangaBook(title, reused)
        }
        dir.deleteRecursively()
        if (!dir.mkdirs()) throw IOException("无法创建缓存目录")
        try {
            val extracted = ArrayList<Pair<String, File>>()
            var totalBytes = 0L
            var index = 0
            Archive(file).use { archive ->
                var rejectedEmpty = 0
                var rejectedFork = 0
                var totalImageEntries = 0
                for (header in archive.fileHeaders) {
                    if (header.isDirectory) continue
                    val name = header.fileNameW ?: header.fileNameString ?: continue
                    if (!isImageName(name)) continue
                    totalImageEntries++
                    // 第277批：与 ZIP 同口径——资源叉排除、零字节跳过，不写缓存不占页。
                    when (pageRejectReason(name, header.fullUnpackSize)) {
                        PageReject.EMPTY -> rejectedEmpty++
                        PageReject.RESOURCE_FORK -> rejectedFork++
                        null -> Unit
                    }
                    if (!isUsablePageEntry(name, header.fullUnpackSize)) continue
                    if (index >= MAX_ENTRY_COUNT) {
                        throw IOException("图片页数过多（超过 $MAX_ENTRY_COUNT 页）")
                    }
                    val out = File(dir, String.format(Locale.ROOT, "p_%05d.img", index))
                    val remaining = (CACHE_MAX_BYTES - totalBytes).coerceAtLeast(0L)
                    val limit = minOf(MAX_PAGE_BYTES.toLong(), remaining)
                    val limited = LimitedOutputStream(FileOutputStream(out), limit, pageLimitError(totalBytes))
                    limited.use { stream -> archive.extractFile(header, stream) }
                    if (out.length() <= 0L) { rejectedEmpty++; runCatching { out.delete() }; continue }
                    totalBytes += out.length()
                    index++
                    extracted.add(name to out)
                }
                if (extracted.isEmpty()) {
                    throw IOException(noUsablePagesMessage(rejectedEmpty, rejectedFork, totalImageEntries))
                }
            }
            if (extracted.isEmpty()) throw IOException("压缩包内没有图片")
            extracted.sortWith(compareBy(NaturalOrder) { it.first })
            val files = extracted.map { it.second }
            // Batch112: meta lists final on-disk files (.enc for vault after page encryption, .img for local)
            val finalFiles = if (key.startsWith("v:")) encryptPageFiles(files) else files
            writeExtractMeta(dir, fp, key, finalFiles)
            dir.setLastModified(System.currentTimeMillis())
            return if (key.startsWith("v:")) EncryptedPagesMangaBook(title, finalFiles) else FileListMangaBook(title, finalFiles)
        } catch (e: Exception) {
            dir.deleteRecursively()
            throw if (e is IOException) e else IOException(e.message ?: "解压失败", e)
        }
    }

    private fun extract7zBook(
        context: Context,
        title: String,
        key: String,
        file: File,
        fingerprint: String? = null
    ): MangaBook {
        val dir = extractDir(context, key)
        val fp = fingerprint ?: extractFingerprint(file.length(), file.lastModified())
        val reused = reusableExtractFiles(dir, fp)
        if (reused != null) {
            dir.setLastModified(System.currentTimeMillis())
            return if (key.startsWith("v:")) EncryptedPagesMangaBook(title, reused) else FileListMangaBook(title, reused)
        }
        dir.deleteRecursively()
        if (!dir.mkdirs()) throw IOException("无法创建缓存目录")
        try {
            val extracted = ArrayList<Pair<String, File>>()
            var totalBytes = 0L
            var index = 0
            var rejectedEmpty = 0
            var rejectedFork = 0
            var totalImageEntries = 0
            SevenZFile(file).use { sz ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val entry = sz.nextEntry ?: break
                    if (entry.isDirectory || !isImageName(entry.name)) continue
                    // 第277批：与 ZIP 同口径——资源叉排除、零字节跳过，不写缓存不占页。
                    if (isMangaPageEntryName(entry.name) && entry.size > 0L && index >= MAX_ENTRY_COUNT) {
                        throw IOException("图片页数过多（超过 $MAX_ENTRY_COUNT 页）")
                    }
                    totalImageEntries++
                    when (pageRejectReason(entry.name, entry.size)) {
                        PageReject.EMPTY -> rejectedEmpty++
                        PageReject.RESOURCE_FORK -> rejectedFork++
                        null -> Unit
                    }
                    if (!isUsablePageEntry(entry.name, entry.size)) continue
                    val out = File(dir, String.format(Locale.ROOT, "p_%05d.img", index))
                    val remaining = (CACHE_MAX_BYTES - totalBytes).coerceAtLeast(0L)
                    val limit = minOf(MAX_PAGE_BYTES.toLong(), remaining)
                    val limited = LimitedOutputStream(FileOutputStream(out), limit, pageLimitError(totalBytes))
                    limited.use { stream ->
                        while (true) {
                            val n = sz.read(buffer, 0, buffer.size)
                            if (n < 0) break
                            stream.write(buffer, 0, n)
                        }
                    }
                    if (out.length() <= 0L) { rejectedEmpty++; runCatching { out.delete() }; continue }
                    totalBytes += out.length()
                    index++
                    extracted.add(entry.name to out)
                }
                if (extracted.isEmpty()) {
                    throw IOException(noUsablePagesMessage(rejectedEmpty, rejectedFork, totalImageEntries))
                }
            }
            if (extracted.isEmpty()) throw IOException("压缩包内没有图片")
            extracted.sortWith(compareBy(NaturalOrder) { it.first })
            val files = extracted.map { it.second }
            // Batch112: meta lists final on-disk files (.enc for vault after page encryption, .img for local)
            val finalFiles = if (key.startsWith("v:")) encryptPageFiles(files) else files
            writeExtractMeta(dir, fp, key, finalFiles)
            dir.setLastModified(System.currentTimeMillis())
            return if (key.startsWith("v:")) EncryptedPagesMangaBook(title, finalFiles) else FileListMangaBook(title, finalFiles)
        } catch (e: Exception) {
            dir.deleteRecursively()
            throw if (e is IOException) e else IOException(e.message ?: "解压失败", e)
        }
    }
}

/** 自然排序：把连续数字按数值比较，保证 page2 排在 page10 前面。 */
object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            // 第204批：数值段仅认 ASCII 数字：Char.isDigit 含非 ASCII 十进制数字（阿拉伯-印度等），其与 ASCII 混排时
            // trimStart('0') 与字典序量级不符会误序；非 ASCII 数字按普通字符定序（确定性不回退）
            if (ca in '0'..'9' && cb in '0'..'9') {
                var si = i
                var sj = j
                while (si < a.length && a[si] in '0'..'9') si++
                while (sj < b.length && b[sj] in '0'..'9') sj++
                val na = a.substring(i, si).trimStart('0').ifEmpty { "0" }
                val nb = b.substring(j, sj).trimStart('0').ifEmpty { "0" }
                if (na.length != nb.length) return na.length - nb.length
                val cmp = na.compareTo(nb)
                if (cmp != 0) return cmp
                // 第135批：数值相等但前导零位数不同（第2话 vs 第02话）不立即返回，继续比较余段；
                // 全部段相等后由尾部决胜（原始长度短者先），保证不同名恒可判序、下一话判定不靠输入顺序
                i = si
                j = sj
            } else {
                val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (cmp != 0) return cmp
                i++
                j++
            }
        }
        val lenCmp = (a.length - i) - (b.length - j)
        if (lenCmp != 0) return lenCmp
        // 第135批：全段自然相等（仅前导零或大小写不同，如「第02话」vs「第2话」）以原始串决胜：
        // 短串先（第2话 在 第02话 前），同长按原始字典序（大写先），杜绝比较返回 0 导致 sortedWith 顺序漂移
        if (a.length != b.length) return a.length - b.length
        return a.compareTo(b)
    }
}
