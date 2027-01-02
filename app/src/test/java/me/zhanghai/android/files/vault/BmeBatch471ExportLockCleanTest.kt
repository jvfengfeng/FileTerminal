package me.zhanghai.android.files.vault

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.zhanghai.android.files.core.cache.VaultCacheHandler
import me.zhanghai.android.files.core.cache.VaultCacheHooks
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import me.zhanghai.android.files.reader.MangaBook
import me.zhanghai.android.files.reader.MangaBooks
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 第471批：保险箱单文件导出与锁定清明文缓存真实往返单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/ingest/export/lock/unlock 与 MangaBooks.open
 *  （保险箱 ZIP 漫画打开产生的明文临时缓存）；目标与缓存均在临时目录真实落盘。
 *  口径（通读 VaultManager.export/exportFileLocked 与 AppInitializers 钩子后确认）：
 *  - 单文件导出目标名经 uniqueFile 去重（已存在同名文件时写 name (1).ext，不覆盖原文件）；
 *    写盘/解密失败删半成品并记 lastExportFailure，长度与节点 size 不符按失败处理且不留文件；
 *    锁定态（index==null）export 直接返回 null、不建目标文件。
 *  - lock() 同步段清缩略图内存并递增 MangaBooks 代次，磁盘旧代次缓存（varc_ 与 x_v_ 前缀）
 *    由后台线程删除；本层以轮询等待（上限约 10 秒）断言清理完成，不断言时序。
 *  - 解锁打开 ZIP 漫画先落 varc_* 加密缓存，再解密到同目录 decrypted_*.tmp 明文临时供
 *    ZipFile 读取（关书由 CleanupZipMangaBook 删除清零；临时明文为压缩 ZIP 字节，标记子串
 *    不在其中）。本批断言：加密缓存非空且无标记明文、打开期间临时明文在册，lock() 后轮询
 *    断言旧代次加密缓存与临时明文均清除（CI #696 口径）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch471ExportLockCleanTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    // 跨 2 个加密块（chunkSize 默认 1 MiB）：1MiB+500KB 级样本保证多块解密路径被走
    private val marker = "VAULT_EXPORT_MARKER_471"
    private val sampleTitle = "SAMPLE_EXPORT_471"
    private val sampleBytes: ByteArray get() {
        val head = (marker + ":").toByteArray(Charsets.UTF_8)
        val body = ByteArray(1024 * 1024 + 500_000) { i -> ('A'.code + (i % 26)).toByte() }
        val tail = (":" + marker + ":END").toByteArray(Charsets.UTF_8)
        return head + body + tail
    }

    private fun vaultDir(): File = File(context.filesDir, "vault")

    private fun mangaCacheRoot(): File = File(context.cacheDir, "manga")

    private fun resetVaultState() {
        runCatching { VaultManager.lock() }
        // 与生产组合根 AppInitializers.initializeVault() 同一注入：ContentStores.vault
        // 只在应用启动时由组合根注册，单测直调 VaultManager.init 不走组合根，
        // MangaBooks.open 的 v: 入口经 ContentStores.vault.findNode 取节点，未注入时恒抛
        // 「条目已不在保险箱中」（与 key 形式无关，CI #693 根因即此）。
        ContentStores.vault = VaultManager
        // 同组合根再注入元数据加密桥：ensureVaultArchive 经 VaultMetadataCiphers.sealStream
        // 把保险箱归档加密落缓存，未注入时 sealStream 返回 -1 → ensureVaultArchive 抛
        // 「无法写入加密缓存」（CI #694，与缓存目录无关，生产代码对目标目录已有 mkdirs）。
        VaultMetadataCiphers.cipher = VaultManager
        // 同组合根再装缓存钩子：lock() 经 VaultCacheHooks.onBeforeLock 同步递增 MangaBooks
        // 代次并在后台线程删旧代次 varc_/x_v_ 缓存（含 archive.zip.enc），不装则钩子恒 null、
        // 加密缓存永不清理（CI #697 残留 archive.zip.enc 即此；关书删除临时明文与钩子无关）。
        VaultCacheHooks.install(object : VaultCacheHandler {
            override fun onProcessStart(context: Context) {}
            override fun onBeforeLock(context: Context): (() -> Unit)? {
                val generation = MangaBooks.newVaultGeneration()
                return { MangaBooks.clearVaultCache(context, generation) }
            }
            override fun onVaultNodeDeleted(context: Context, nodeId: String) {}
        })
        vaultDir().deleteRecursively()
        context.filesDir.listFiles()?.forEach { f ->
            if (f.name.startsWith("vault.rollback.") || f.name.startsWith("vault.new.")) f.deleteRecursively()
        }
        mangaCacheRoot().deleteRecursively()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append(String.format(java.util.Locale.ROOT, "%02x", b.toInt() and 0xFF))
        return sb.toString()
    }

    /** 递归扫目录树找含标记明文的文件（返回相对名列表），不跟随符号链接。 */
    private fun filesContaining(root: File, needle: ByteArray): List<String> {
        if (!root.exists()) return emptyList()
        val hits = ArrayList<String>()
        root.walkTopDown().forEach { f ->
            if (f.isFile && !java.nio.file.Files.isSymbolicLink(f.toPath())) {
                val bytes = f.readBytes()
                var found = false
                if (bytes.size >= needle.size) {
                    outer@ for (i in 0..bytes.size - needle.size) {
                        for (j in needle.indices) if (bytes[i + j] != needle[j]) continue@outer
                        found = true; break
                    }
                }
                if (found) hits.add(f.path.removePrefix(root.path + File.separator))
            }
        }
        return hits
    }

    private fun waitUntil(timeoutMs: Long = 10_000, cond: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (cond()) return true
            Thread.sleep(50)
        }
        return cond()
    }

    private fun createVaultWithSample(passcode: String): String {
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功, 实际=unlocked:" + VaultManager.unlocked.value, VaultManager.createVault(passcode))
        assertTrue("建箱后应解锁, 实际=unlocked:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        val srcDir = File.createTempFile("batch471src", ".bin").parentFile
        val src = File(srcDir, sampleTitle + ".bin")
        src.writeBytes(sampleBytes)
        try {
            val res = VaultManager.ingest(listOf(src))
            assertTrue("导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported == 1)
        } finally { src.delete() }
        val nodes = VaultManager.listAllNodes()
        assertEquals("实际=nodes:" + nodes.map { it.name }, 1, nodes.size)
        assertEquals("实际=nodeName=" + nodes[0].name, sampleTitle + ".bin", nodes[0].name)
        return nodes[0].id
    }

    private fun newOutDir(): File =
        File.createTempFile("batch471out", "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }

    @Test fun singleFileExportByteIdenticalAndDedupNoOverwrite() {
        val pass = "471-export-pass"
        val nodeId = createVaultWithSample(pass)
        val outDir = newOutDir()
        try {
            val exported = VaultManager.export(nodeId, outDir)
            assertNotNull("实际=exportOut:null nodeId=" + nodeId, exported)
            val out = exported!!
            assertTrue("实际=exportedLen:" + out.length() + " expected=" + sampleBytes.size, out.isFile && out.length() > 0L && out.length() == sampleBytes.size.toLong())
            assertEquals("实际=exportedName:" + out.name, sampleTitle + ".bin", out.name)
            assertEquals("实际=sha:" + sha256Hex(out.readBytes()) + " expected=" + sha256Hex(sampleBytes), sha256Hex(sampleBytes), sha256Hex(out.readBytes()))
            assertArrayEquals("实际=exportedBytesSha:" + sha256Hex(out.readBytes()), sampleBytes, out.readBytes())
            // 既有语义：目标同名已存在时不覆盖，写 name (1).ext（uniqueFile 去重）
            val second = VaultManager.export(nodeId, outDir)
            assertNotNull("实际=secondExport:null", second)
            assertEquals("实际=secondName:" + second!!.name, sampleTitle + " (1).bin", second.name)
            assertArrayEquals("实际=secondBytesSha:" + sha256Hex(second.readBytes()), sampleBytes, second.readBytes())
            // 原文件未被覆盖破坏：仍与样本逐字节一致
            assertArrayEquals("实际=firstStillSha:" + sha256Hex(out.readBytes()), sampleBytes, out.readBytes())
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedAndWrongPasscodeExportRejectedNoFileNoLeak() {
        val pass = "471-lock-pass"
        val wrongPass = "471-wrong-pass"
        val nodeId = createVaultWithSample(pass)
        val outDir = newOutDir()
        try {
            VaultManager.lock()
            assertFalse("实际=unlocked锁定后:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
            val lockedOut = VaultManager.export(nodeId, outDir)
            assertEquals("实际=lockedExport:" + lockedOut.toString(), null, lockedOut)
            assertTrue("实际=lockedOutDirFiles:" + (outDir.listFiles()?.map { it.name } ?: emptyList()).toString(), (outDir.listFiles()?.isEmpty() ?: true))
            assertTrue("实际=lockedMarkerFiles:" + filesContaining(outDir, marker.toByteArray(Charsets.UTF_8)).toString(), filesContaining(outDir, marker.toByteArray(Charsets.UTF_8)).isEmpty())
            // 错误暗码解锁失败仍锁定态，导出同样被拒、不产文件
            val wrongOk = VaultManager.unlock(wrongPass)
            assertFalse("实际=wrongUnlockOk:" + wrongOk.toString() + " err=" + VaultManager.lastUnlockError.toString(), wrongOk)
            assertEquals("实际=lastUnlockError:" + VaultManager.lastUnlockError.toString(), VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
            val wrongOut = VaultManager.export(nodeId, outDir)
            assertEquals("实际=wrongPassExport:" + wrongOut.toString(), null, wrongOut)
            assertTrue("实际=wrongOutDirFiles:" + (outDir.listFiles()?.map { it.name } ?: emptyList()).toString(), (outDir.listFiles()?.isEmpty() ?: true))
            // 正确暗码解锁后导出恢复正常且内容一致（证明锁定拒绝不破坏数据）
            val ok = VaultManager.unlock(pass)
            assertTrue("实际=correctUnlockOk:" + ok.toString() + " err=" + VaultManager.lastUnlockError.toString(), ok)
            val restored = VaultManager.export(nodeId, outDir)
            assertNotNull("实际=restoredExport:null", restored)
            assertArrayEquals("实际=restoredSha:" + sha256Hex(restored!!.readBytes()), sampleBytes, restored.readBytes())
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockClearsPlaintextTempCacheAndReUnlockExportStillWorks() {
        val pass = "471-clean-pass"
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功, 实际=unlocked:" + VaultManager.unlocked.value, VaultManager.createVault(pass))
        val pageBytes = ByteArray(8 * 1024) { i -> ('P'.code + (i % 26)).toByte() }
        val zipFile = File(File.createTempFile("batch471zip", ".zip").parentFile, "sample471.cbz")
        ZipOutputStream(zipFile.outputStream()).use { z ->
            // CI #695：页条目须为图片扩展名（ZipFileMangaBook 按 isImageName 的 IMAGE_EXTS 识别、
            // 不嗅探内容），.bin 条目会被过滤致「压缩包内没有图片」；与第467批夹具同口径用 .jpg。
            z.putNextEntry(ZipEntry("page1.jpg"))
            z.write(marker.toByteArray(Charsets.UTF_8))
            z.write(pageBytes)
            z.closeEntry()
        }
        var nodeId: String? = null
        var book: MangaBook? = null
        try {
            // CI #698：ingest 提交成功后第 3 步删除源文件（移动语义既定设计，删失败明确报错），
            // 导入前先把 ZIP 字节读入内存留作对账基线，不再在导出后回读源文件。
            val zipBytesBeforeIngest = zipFile.readBytes()
            val res = VaultManager.ingest(listOf(zipFile))
            assertTrue("导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported == 1)
            val nodes = VaultManager.listAllNodes()
            assertEquals("实际=nodes:" + nodes.map { it.name }, 1, nodes.size)
            nodeId = nodes[0].id
            // 打开漫画（生产入口）：保险箱 ZIP 先落 varc_* 加密缓存（archive.zip.enc，流式分块密文），
            // 再解密到同目录 decrypted_*.tmp 明文临时供 ZipFile 读取（关书删除清零）。
            // CI #696：临时明文是压缩 ZIP 字节、标记串经 DEFLATE 后不在字节流中，按标记子串扫必为空
            // （前轮 plainHitsBeforeLock=[] 即此），故断言改与生产形态一致：加密缓存存在且不含标记明文、
            // 打开期间 decrypted_*.tmp 在册；绝不为凑明文改生产去落明文。
            book = MangaBooks.open(context, "v:" + nodeId, nodes[0].name)
            val markerBytes = marker.toByteArray(Charsets.UTF_8)
            fun cacheFiles(): List<File> = if (mangaCacheRoot().exists()) mangaCacheRoot().walkTopDown().filter { it.isFile }.toList() else emptyList()
            val encFilesBefore = cacheFiles().filter { it.name.endsWith(".enc") }
            assertTrue("实际=encCacheBeforeLock:" + encFilesBefore.map { it.name + ":" + it.length() }.toString() + " （打开后应有非空加密归档缓存）", encFilesBefore.isNotEmpty() && encFilesBefore.all { it.length() > 0L })
            assertTrue("实际=plainTempBeforeLock:" + cacheFiles().map { it.name }.toString() + " （打开期间 decrypted 临时明文应在册）", cacheFiles().any { it.name.startsWith("decrypted_") && it.name.endsWith(".tmp") })
            assertTrue("实际=markerPlainBeforeLock:" + filesContaining(mangaCacheRoot(), markerBytes).toString() + " （加密缓存与压缩临时均不应含标记明文）", filesContaining(mangaCacheRoot(), markerBytes).isEmpty())
            // 关书（正常路径删除并清零临时明文），随后 lock()：同步递增代次，后台删旧代次加密缓存
            book.close()
            book = null
            VaultManager.lock()
            assertFalse("实际=unlocked上锁后:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
            val cleaned = waitUntil { cacheFiles().none { it.name.endsWith(".enc") || it.name.startsWith("decrypted_") } && filesContaining(mangaCacheRoot(), markerBytes).isEmpty() }
            assertTrue("实际=plainHitsAfterLock:" + filesContaining(mangaCacheRoot(), markerBytes).toString() + " files=" + cacheFiles().map { it.name }.toString() + " （上锁后台清理后旧代次加密缓存与临时明文均应清除）", cleaned)
            // 重新解锁后仍可正常导出且内容与原 ZIP 逐字节一致
            val ok = VaultManager.unlock(pass)
            assertTrue("实际=reUnlockOk:" + ok.toString() + " err=" + VaultManager.lastUnlockError.toString(), ok)
            val outDir = newOutDir()
            try {
                val exported = VaultManager.export(nodeId!!, outDir)
                assertNotNull("实际=reExport:null", exported)
                assertArrayEquals("实际=reExportSha:" + sha256Hex(exported!!.readBytes()), zipBytesBeforeIngest, exported.readBytes())
            } finally { outDir.deleteRecursively() }
        } finally {
            runCatching { book?.close() }
            zipFile.delete()
        }
    }

    @Test fun exportFailureToUnwritableTargetDeletesHalfFileAndRecordsReason() {
        val pass = "471-fail-pass"
        val nodeId = createVaultWithSample(pass)
        // 目标父目录为普通文件：mkdirs 后 FileOutputStream(target) 必失败，走 exportFileLocked catch 删半成品路径
        val blocker = File.createTempFile("batch471block", ".file")
        try {
            VaultManager.consumeLastExportFailure()
            val out = VaultManager.export(nodeId, blocker)
            val reasonAfterFail = VaultManager.consumeLastExportFailure()
            assertEquals("实际=unwritableExport:" + out.toString() + " reason=" + reasonAfterFail.toString(), null, out)
            // 目标未冒充成功：blocker 本身仍是原普通文件，其下不可能有样本文件，且没有 0 字节样本文件
            assertTrue("实际=blockerIsFile:" + blocker.isFile, blocker.isFile)
            assertFalse("实际=sampleUnderBlockerExists:" + File(blocker, sampleTitle + ".bin").exists(), File(blocker, sampleTitle + ".bin").exists())
            // 会话仍在解锁态：失败不静默上锁、不破坏后续正常导出
            assertTrue("实际=unlocked失败后:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
            val outDir = newOutDir()
            try {
                val okOut = VaultManager.export(nodeId, outDir)
                assertNotNull("实际=afterFailExport:null reason=" + VaultManager.consumeLastExportFailure().toString(), okOut)
                assertArrayEquals("实际=afterFailSha:" + sha256Hex(okOut!!.readBytes()), sampleBytes, okOut.readBytes())
            } finally { outDir.deleteRecursively() }
        } finally { blocker.delete() }
    }
}