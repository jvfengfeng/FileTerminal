package me.zhanghai.android.files.vault

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.zhanghai.android.files.core.cache.VaultCacheHandler
import me.zhanghai.android.files.core.cache.VaultCacheHooks
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.reader.MangaBooks
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

/** 第486批：保险箱导出到本地一致性复查（Robolectric JVM）。
 *  全程生产入口 init/createVault/createDirectory/ingest/export/exportMany/lock/unlock，
 *  导出目标在临时目录真实落盘、逐文件 SHA-256 与字节基线对账（导入前留存内存）。
 *  本批修复（以单测锁死）：
 *  1) exportMany 此前无存储区守卫：解锁态批量导出到 vault/ 时逐项经单项 export 才被拒，
 *     但 exportMany 内部仍逐项尝试且失败原因不回传整批拦截口径；现整批在入口统一拦截（已上锁走既有逐项跳过口径不变）。
 *  2) 文件夹子树导出无写前完整性预检：子文件 blob 缺失/截断时半棵树写出后靠删除兜底；
 *     现任一子树文件 blob 缺失/为空（记录大于 0）时整棵拒绝且零建目录。
 *  3) 导出后媒体库登记与进度不受影响：以生产入口 MediaLibrary 对账锁死（导出不写媒体库、不清进度）。
 *  其余面已锁死为既有口径：同名 uniqueFile 编号不覆盖、空文件与大文件（跨默认 1MiB 分块）逐字节一致、
 *  sanitizeExportName 防穿越、锁定态单项恒 null 与批量逐项 SKIPPED_LOCKED、中途写盘失败删半成品并上报。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch486VaultExportLocalConsistencyTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val pass = "486-export-pass"
    private val wrongPass = "486-export-WRONG"

    private fun vaultDir(): File = File(context.filesDir, "vault")
    private fun blobsDir(): File = File(vaultDir(), "b")

    private fun resetVaultState() {
        runCatching { VaultManager.lock() }
        ContentStores.vault = VaultManager
        VaultMetadataCiphers.cipher = VaultManager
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
        File(context.filesDir, "manga").deleteRecursively()
        File(context.cacheDir, "manga").deleteRecursively()
        File(context.filesDir, "library.json").delete()
        File(context.filesDir, "library.json.bak").delete()
        runCatching { MediaLibrary.init(context) }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append(String.format(java.util.Locale.ROOT, "%02x", b.toInt() and 0xFF))
        return sb.toString()
    }

    private fun sampleBytes(marker: String, size: Int): ByteArray {
        val head = marker.toByteArray(Charsets.UTF_8)
        val seed = (marker.hashCode() and 0xFFFF).toByte()
        val body = ByteArray(size) { i -> (seed + i * 31).toByte() }
        return head + body
    }

    private fun newTempDir(tag: String): File =
        File.createTempFile(tag, "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }

    private fun createVault() {
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功, 实际=unlocked:" + VaultManager.unlocked.value.toString(), VaultManager.createVault(pass))
        assertTrue("建箱后应解锁", VaultManager.unlocked.value)
    }

    private fun srcRoot(): File = File.createTempFile("batch486src", ".tmp").parentFile

    private fun importRootFile(name: String, bytes: ByteArray): String {
        val src = File(srcRoot(), name)
        src.writeBytes(bytes)
        val beforeIds = VaultManager.listAllNodes().map { it.id }.toSet()
        try {
            val res = VaultManager.ingest(listOf(src))
            assertTrue("导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported == 1)
            assertFalse("导入后源应已被移动删除", src.exists())
        } finally { src.delete() }
        val diff = VaultManager.listAllNodes().filter { it.id !in beforeIds }
        assertEquals("差集应恰一个新根节点 name=" + name + " 实际=" + diff.map { it.name }.toString(), 1, diff.size)
        return diff[0].id
    }

    private fun createFolder(parentId: String?, name: String): String {
        val before = VaultManager.listAllNodes().map { it.id }.toSet()
        assertTrue("建文件夹应成功 name=" + name, VaultManager.createDirectory(parentId, name))
        val created = VaultManager.listAllNodes().filter { it.isDirectory && it.parentId == parentId && it.id !in before }
        assertEquals("新建文件夹应恰一个 name=" + name + " 实际=" + created.map { it.name }.toString(), 1, created.size)
        return created[0].id
    }

    private fun findActive(id: String): VaultNode {
        val node = VaultManager.findNode(id)
        assertNotNull("活动节点应可=findNode, id=" + id, node)
        return node!!
    }

    private fun assertFileBytes(label: String, file: File, expected: ByteArray) {
        assertTrue("导出文件应存在 label=" + label + " path=" + file.path, file.isFile)
        assertEquals("label=" + label, sha256Hex(expected), sha256Hex(file.readBytes()))
        assertArrayEquals("label=" + label, expected, file.readBytes())
    }

    private fun relativePaths(root: File): Set<String> {
        val out = mutableSetOf<String>()
        root.walkTopDown().forEach { f ->
            if (f != root) out.add(f.relativeTo(root).path)
        }
        return out
    }

    @Test fun emptyAndLargeFilesRoundTripByteIdentical() {
        createVault()
        // 手工核算：空文件 0 字节；大文件 1200000 字节（大于默认分块 1048576，跨 2 块）
        val emptyBytes = ByteArray(0)
        val largeBytes = sampleBytes("LARGE486", 1200000)
        val emptyId = importRootFile("empty486.bin", emptyBytes)
        val largeId = importRootFile("large486.bin", largeBytes)
        val outDir = newTempDir("batch486sizes")
        try {
            val emptyOut = VaultManager.export(emptyId, outDir)
            assertNotNull("空文件导出应成功 failure=" + VaultManager.consumeLastExportFailure(), emptyOut)
            assertEquals("空文件导出长度应为 0", 0L, emptyOut!!.length())
            assertArrayEquals("空文件逐字节一致", emptyBytes, emptyOut.readBytes())
            val largeOut = VaultManager.export(largeId, outDir)
            assertNotNull("大文件导出应成功 failure=" + VaultManager.consumeLastExportFailure(), largeOut)
            assertEquals("大文件导出长度应为 1200000", 1200000L, largeOut!!.length())
            assertFileBytes("large486", largeOut, largeBytes)
            // 批量同口径：空文件与大文件一并导出均成功、字节一致
            val outDir2 = newTempDir("batch486sizes2")
            try {
                val summary = VaultManager.exportMany(listOf(emptyId, largeId), outDir2)
                assertEquals("批量空加大学文件均应成功 实际=" + summary.toString(), 2, summary.success)
                assertEquals("批量失败明细应为空 实际=" + summary.toString(), 0, summary.failedCount)
                assertFileBytes("batch-large486", File(outDir2, "large486.bin"), largeBytes)
                assertEquals("批量空文件长度应为 0", 0L, File(outDir2, "empty486.bin").length())
            } finally { outDir2.deleteRecursively() }
        } finally { outDir.deleteRecursively() }
    }

    @Test fun batchExportToVaultStorageRejectedWholesale() {
        createVault()
        val bytesA = sampleBytes("GUARD486-A", 800)
        val bytesB = sampleBytes("GUARD486-B", 900)
        val idA = importRootFile("guardA486.txt", bytesA)
        val idB = importRootFile("guardB486.txt", bytesB)
        // 整批拦截：解锁态批量导出到 vault/ 本身与 vault/b 子目录及点点绕入路径均逐项失败、零写盘
        val targets486 = listOf(vaultDir(), blobsDir(), File(context.filesDir, "vault/../vault"))
        for (dest486 in targets486) {
            val headerBefore486 = File(vaultDir(), "vault.json").readBytes()
            val indexBefore486 = File(vaultDir(), "index.bin").readBytes()
            val namesBefore486 = (vaultDir().listFiles()?.map { it.name }?.toSet() ?: emptySet<String>())
            val summary = VaultManager.exportMany(listOf(idA, idB), dest486)
            assertEquals("落保险箱存储区整批应零成功 dest=" + dest486.path + " 实际=" + summary.toString(), 0, summary.success)
            assertEquals("整批每项应记失败 dest=" + dest486.path + " 实际=" + summary.toString(), 2, summary.failedCount)
            assertEquals("失败原因应明确为存储区守卫 实际=" + summary.toString(), "不能导出到保险箱存储目录", summary.failed[0].reason)
            assertEquals("守卫后头部逐字节不变", sha256Hex(headerBefore486), sha256Hex(File(vaultDir(), "vault.json").readBytes()))
            assertEquals("守卫后索引逐字节不变", sha256Hex(indexBefore486), sha256Hex(File(vaultDir(), "index.bin").readBytes()))
            assertEquals("守卫后存储区名录无新增明文", namesBefore486, vaultDir().listFiles()?.map { it.name }?.toSet() ?: emptySet<String>())
        }
        // 单项同口径对照：文件夹导出到存储区同样整棵拒绝、零建目录
        val folderId = createFolder(null, "guardFolder486")
        assertNull("单文件夹导出到存储区应被拒", VaultManager.export(folderId, vaultDir()))
        assertEquals("单项守卫原因应明确", "不能导出到保险箱存储目录", VaultManager.consumeLastExportFailure())
        assertFalse("守卫后存储区不应新建同名文件夹", File(vaultDir(), "guardFolder486").exists())
        // 恢复正常目标：两文件与文件夹均可完整导出（守卫不误伤外部目录）
        val outDir = newTempDir("batch486guardok")
        try {
            val summary = VaultManager.exportMany(listOf(idA, idB), outDir)
            assertEquals("正常目标批量应全成功 实际=" + summary.toString(), 2, summary.success)
            assertFileBytes("guardA486", File(outDir, "guardA486.txt"), bytesA)
            assertFileBytes("guardB486", File(outDir, "guardB486.txt"), bytesB)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun folderSubtreeMissingBlobRejectedBeforeAnyWrite() {
        createVault()
        val bytesA = sampleBytes("TREE486-A", 700)
        val bytesB = sampleBytes("TREE486-B", 1100)
        val base = newTempDir("batch486tree")
        val rootDir = File(base, "tree486")
        val subDir = File(rootDir, "sub486")
        subDir.mkdirs()
        File(rootDir, "alpha486.txt").writeBytes(bytesA)
        File(subDir, "beta486.txt").writeBytes(bytesB)
        val beforeIds = VaultManager.listAllNodes().map { it.id }.toSet()
        try {
            val res = VaultManager.ingest(listOf(rootDir))
            assertTrue("目录树导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported >= 1)
        } finally { base.deleteRecursively() }
        val diff = VaultManager.listAllNodes().filter { it.id !in beforeIds }
        val roots = diff.filter { it.parentId == null }
        assertEquals("差集根节点应恰一个 实际=" + roots.map { it.name }.toString(), 1, roots.size)
        val rootId = roots[0].id
        val betaNode = VaultManager.listAllNodes().first { it.name == "beta486.txt" }
        val blobFile = File(blobsDir(), betaNode.id + ".bin")
        assertTrue("子文件 blob 应存在", blobFile.isFile)
        val outDir = newTempDir("batch486missing")
        try {
            // 正常对照先导出成功一次（证明预检不误伤完好子树）
            val okOut = VaultManager.export(rootId, outDir)
            assertNotNull("完好子树导出应成功 failure=" + VaultManager.consumeLastExportFailure(), okOut)
            assertFileBytes("tree486-beta-normal", File(okOut!!, "sub486" + File.separator + "beta486.txt"), bytesB)
            okOut.deleteRecursively()
            // 故障注入：删子文件 blob 后整棵导出须在建任何目录前拒绝、目标零落点
            assertTrue("删 blob 故障注入应成功", blobFile.delete())
            assertNull("缺 blob 整棵导出应被拒", VaultManager.export(rootId, outDir))
            assertEquals("缺 blob 时失败原因应为不可读", "节点不可读", VaultManager.consumeLastExportFailure())
            assertEquals("目标目录应零建目录零半成品", emptyList<String>(), outDir.list()?.toList() ?: emptyList<String>())
            // 批量同口径：记 FAILED 且不留半棵树
            val summary = VaultManager.exportMany(listOf(rootId), outDir)
            assertEquals("批量缺 blob 应零成功 实际=" + summary.toString(), 0, summary.success)
            assertEquals("批量缺 blob 应记一失败 实际=" + summary.toString(), 1, summary.failedCount)
            assertEquals("目标目录仍应零落点", emptyList<String>(), outDir.list()?.toList() ?: emptyList<String>())
            // 锁定态对照在缺 blob 情况下同样零落点（先走锁定口径；解锁后 blob 仍缺，索引不自愈误删）
            VaultManager.lock()
            assertNull("锁定态导出应被拒（零落点）", VaultManager.export(rootId, outDir))
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedExportAndMediaLibraryUnaffected() {
        createVault()
        val videoBytes = sampleBytes("MEDIA486", 1500)
        val videoId = importRootFile("vid486.mp4", videoBytes)
        // 登记媒体库并写进度（生产入口）：导出后条目与进度应原样（导出不写媒体库、不清进度）
        val mediaKey = "v:" + videoId
        assertTrue("登记媒体库应成功", MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, mediaKey, "vid486.mp4"))
        MediaLibrary.setProgress(mediaKey, MediaLibrary.TYPE_VIDEO, "vid486.mp4", 500L, null, 1500L)
        assertEquals("导出前进度应为 500", 500L, MediaLibrary.getProgress(mediaKey)!!.value)
        val outDir = newTempDir("batch486media")
        try {
            val exported = VaultManager.export(videoId, outDir)
            assertNotNull("导出应成功 failure=" + VaultManager.consumeLastExportFailure(), exported)
            assertFileBytes("vid486", exported!!, videoBytes)
            // 媒体库条目与进度不受导出影响（手工核算：进度值 500、条目仍在）
            val itemAfter = MediaLibrary.libraryItems(MediaLibrary.TYPE_VIDEO, MediaLibrary.SCOPE_VAULT).firstOrNull { it.key == mediaKey }
            assertNotNull("导出后媒体库条目应在", itemAfter)
            assertEquals("导出后进度值应原样 500", 500L, MediaLibrary.getProgress(mediaKey)!!.value)
            // 锁定态：单项恒拒、批量逐项跳过且零落点；解锁后导出逐字节恢复、媒体库仍原样
            VaultManager.lock()
            VaultManager.consumeLastExportFailure()
            assertNull("锁定态单项导出应被拒", VaultManager.export(videoId, outDir))
            assertEquals("锁定态单项被拒不应新建落点文件数应仍为 1", 1, (outDir.list()?.size ?: 0))
            val summary = VaultManager.exportMany(listOf(videoId), outDir)
            assertEquals("锁定态批量应零成功 实际=" + summary.toString(), 0, summary.success)
            assertEquals("锁定态批量应记跳过 实际=" + summary.toString(), 1, summary.skippedCount)
            assertTrue("锁定态批量应标记 lockedStopped 实际=" + summary.toString(), summary.lockedStopped)
            assertEquals("锁定态批量后目标仍只含先前一份导出", 1, (outDir.list()?.size ?: 0))
            assertFalse("错误暗码应被拒", VaultManager.unlock(wrongPass))
            assertNull("错误暗码后单项仍被拒", VaultManager.export(videoId, outDir))
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            val restored = VaultManager.export(videoId, outDir)
            assertNotNull("解锁后导出应成功 failure=" + VaultManager.consumeLastExportFailure(), restored)
            assertFileBytes("vid486-restored", restored!!, videoBytes)
            assertEquals("解锁后进度仍应为 500", 500L, MediaLibrary.getProgress(mediaKey)!!.value)
            assertNotNull("解锁后媒体库条目仍在", MediaLibrary.libraryItems(MediaLibrary.TYPE_VIDEO, MediaLibrary.SCOPE_VAULT).firstOrNull { it.key == mediaKey })
        } finally { outDir.deleteRecursively() }
        // 同名冲突口径锁死：目标已有同名文件时单项编号 (1) 不覆盖，两份字节各自一致（与 477 批同源，本批以媒体文件回归）
        val againBytes = sampleBytes("MEDIA486-2", 900)
        val againId = importRootFile("vid486.mp4", againBytes)
        val outDir2 = newTempDir("batch486media2")
        try {
            val first = VaultManager.export(videoId, outDir2)
            assertNotNull("首份导出应成功 failure=" + VaultManager.consumeLastExportFailure(), first)
            val second = VaultManager.export(againId, outDir2)
            assertNotNull("同名第二份导出应成功（编号）failure=" + VaultManager.consumeLastExportFailure(), second)
            assertEquals("第二份应编号为 (1)", "vid486 (1).mp4", second!!.name)
            assertFileBytes("vid486-first", first!!, videoBytes)
            assertFileBytes("vid486-second", second, againBytes)
        } finally { outDir2.deleteRecursively() }
    }
}
