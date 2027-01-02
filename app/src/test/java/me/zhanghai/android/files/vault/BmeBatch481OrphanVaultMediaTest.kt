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

/** 第481批：保险箱媒体库孤儿登记自愈复查单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/createDirectory/ingest/delete/restoreFromTrash/
 *  purgeTrashItem/lock/unlock/export 与 addToLibrary/setProgress/setCustomCover/
 *  customCoverFile/createGroup/setGroupItems/purgeOrphanVaultKeys；组合根注入按
 *  AppInitializers 同口径（onUnlocked 含孤儿自愈、onVaultNodesPurged 含登记清理）；
 *  定位新节点只用 id 差集；裸空集显式类型；字节导入前留存内存对账、导出 SHA 对账。
 *  孤儿构造选最真实的历史残留方式：登记并落盘后，重置 VaultCacheHooks 为无通知处理器
 *  （模拟修复前旧版进程/旧调用方绕过联动），直接 purgeTrashItem 删节点使登记成孤儿，
 *  再恢复组合根处理器并 lock+unlock——解锁回调应确证节点不存在并自愈清理。
 *  本批真问题（已修生产）：onVaultUnlocked 只回填标题、从不核节点存在性，历史孤儿登记
 *  （v: 指向已删 nodeId）永久占位、点开报错；修法仅解锁且确证不存在时按 purgeVaultKeys
 *  同口径清理，锁定态与回收站节点零误伤。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch481OrphanVaultMediaTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val pass = "481-passcode"

    private fun vaultDir(): File = File(context.filesDir, "vault")
    private fun libraryFile(): File = File(context.filesDir, "library.json")

    private fun installHooks(withNodePurgeNotify: Boolean) {
        VaultCacheHooks.install(object : VaultCacheHandler {
            override fun onProcessStart(context: Context) {}
            override fun onBeforeLock(context: Context): (() -> Unit)? {
                val generation = MangaBooks.newVaultGeneration()
                return { MangaBooks.clearVaultCache(context, generation) }
            }
            override fun onVaultNodeDeleted(context: Context, nodeId: String) {}
            override fun onVaultNodeRenamed(context: Context, nodeId: String, oldName: String, newName: String) {
                val key = "v:" + nodeId
                if (MediaLibrary.titleOf(key) == oldName) MediaLibrary.renameDisplayName(key, newName)
            }
            override fun onVaultNodesPurged(context: Context, nodeIds: Collection<String>) {
                if (withNodePurgeNotify && nodeIds.isNotEmpty()) MediaLibrary.purgeVaultKeys(nodeIds)
            }
        })
    }

    private fun resetVaultState() {
        runCatching { VaultManager.lock() }
        ContentStores.vault = VaultManager
        VaultMetadataCiphers.cipher = VaultManager
        VaultMetadataCiphers.onUnlocked = {
            MediaLibrary.onVaultUnlocked()
            runCatching { MediaLibrary.purgeOrphanVaultKeys { id -> VaultManager.existsInIndex(id) } }
        }
        VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
        installHooks(withNodePurgeNotify = true)
        runCatching { MediaLibrary.flush(2000L) }
        vaultDir().deleteRecursively()
        context.filesDir.listFiles()?.forEach { f ->
            if (f.name.startsWith("vault.rollback.") || f.name.startsWith("vault.new.")) f.deleteRecursively()
        }
        File(context.filesDir, "manga").deleteRecursively()
        File(context.cacheDir, "manga").deleteRecursively()
        File(context.filesDir, "library_covers").deleteRecursively()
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

    private fun pngBytes(): ByteArray {
        val ints = intArrayOf(137, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68, 82, 0, 0, 0, 2, 0, 0, 0, 2, 8, 6, 0, 0, 0, 114, 182, 13, 36, 0, 0, 0, 17, 73, 68, 65, 84, 120, 156, 99, 248, 159, 173, 33, 252, 0, 0, 0, 0, 73, 69, 78, 68, 174, 66, 96, 130)
        return ints.map { it.toByte() }.toByteArray()
    }

    private fun newTempDir(tag: String): File =
        File.createTempFile(tag, "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }

    private fun createVault() {
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功 unlocked=" + VaultManager.unlocked.value.toString(), VaultManager.createVault(pass))
        assertTrue("建箱后应解锁", VaultManager.unlocked.value)
    }

    private fun importRootFile(name: String, bytes: ByteArray): String {
        val srcRoot = File.createTempFile("batch481src", ".tmp").parentFile
        val src = File(srcRoot, name)
        src.writeBytes(bytes)
        assertArrayEquals("导入前基线-" + name, bytes, src.readBytes())
        val beforeIds: Set<String> = VaultManager.listAllNodes().map { it.id }.toSet()
        try {
            val res = VaultManager.ingest(listOf(src))
            assertTrue("导入应成功 name=" + name + " failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported == 1)
            assertFalse("导入后源应已被移动删除", src.exists())
        } finally { src.delete() }
        val diff: List<VaultNode> = VaultManager.listAllNodes().filter { it.id !in beforeIds }
        assertEquals("差集应恰一个新根节点 name=" + name + " diff=" + diff.map { it.name }.toString(), 1, diff.size)
        return diff[0].id
    }

    private fun itemOf(key: String) =
        MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).firstOrNull { it.key == key }

    private fun register(key: String, title: String, progressValue: Long) {
        assertTrue("登记应成功 key=" + key, MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, key, title))
        MediaLibrary.setProgress(key, MediaLibrary.TYPE_NOVEL, title, progressValue, null, 100L)
        assertNotNull("登记后应可查 key=" + key, itemOf(key))
        assertEquals("进度应登记 key=" + key, progressValue, MediaLibrary.getProgress(key)?.value)
    }

    private fun assertCleared(label: String, key: String) {
        assertNull(label + " 登记应清 key=" + key, itemOf(key))
        assertNull(label + " 进度应清 key=" + key, MediaLibrary.getProgress(key))
        assertNull(label + " 自定义封面记录应清 key=" + key, MediaLibrary.customCoverFile(key))
        val cover = File(MediaLibrary.coversDir()!!, MediaLibrary.coverFileName(key))
        assertFalse(label + " 封面文件应清 key=" + key, cover.exists())
    }

    private fun assertExportSha(label: String, nodeId: String, expected: ByteArray, outDir: File) {
        val exported = VaultManager.export(nodeId, outDir)
        assertNotNull("导出应成功 label=" + label + " failure=" + VaultManager.consumeLastExportFailure(), exported)
        assertEquals(label + " Sha 对账", sha256Hex(expected), sha256Hex(exported!!.readBytes()))
        assertArrayEquals(label + " 字节对账", expected, exported.readBytes())
    }

    @Test fun orphanRegistrationHealedOnUnlockRealEntriesIntact() {
        createVault()
        val outDir = newTempDir("batch481out")
        try {
            val keepBytes = sampleBytes("KEEP481", 1500)
            val orphanBytes = sampleBytes("ORPHAN481", 1600)
            val keepId = importRootFile("keep481.txt", keepBytes)
            val orphanId = importRootFile("orphan481.txt", orphanBytes)
            val keepKey = "v:" + keepId
            val orphanKey = "v:" + orphanId
            register(keepKey, "keep481.txt", 3L)
            register(orphanKey, "orphan481.txt", 9L)
            assertTrue("孤儿封面应设置成功", MediaLibrary.setCustomCover(orphanKey, pngBytes()))
            val group = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "g481", MediaLibrary.SCOPE_VAULT)
            assertNotNull("分组应创建成功", group)
            assertTrue("入分组应成功", MediaLibrary.setGroupItems(group!!.id, listOf(Pair(orphanKey, "orphan481.txt"), Pair(keepKey, "keep481.txt"))))
            assertTrue("落盘应可排空", MediaLibrary.flush(5000L))

            // 构造历史孤儿：摘掉节点彻底删除通知后删节点，模拟修复前旧版进程残留
            installHooks(withNodePurgeNotify = false)
            assertTrue("孤儿节点进回收站应成功", VaultManager.delete(orphanId))
            assertTrue("孤儿节点彻底删除应成功", VaultManager.purgeTrashItem(orphanId))
            installHooks(withNodePurgeNotify = true)
            assertFalse("节点应确证不存在", VaultManager.existsInIndex(orphanId))
            assertNotNull("删后解锁前孤儿登记残留（历史残留面）", itemOf(orphanKey))

            VaultManager.lock()
            // 锁定态绝不能按不存在清理：孤儿与真实登记都保留占位
            assertEquals("锁定态孤儿自愈应返回 0（不确证不清理）", 0, MediaLibrary.purgeOrphanVaultKeys { id -> VaultManager.existsInIndex(id) })
            assertNotNull("锁定态真登记保留", itemOf(keepKey))
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            // 解锁回调应已自愈：孤儿登记/进度/封面/分组引用全清
            assertCleared("解锁自愈后孤儿", orphanKey)
            assertEquals("分组只剩真实条目", listOf(keepKey), MediaLibrary.groupItems(group.id).map { it.key })
            assertNotNull("真实条目完好", itemOf(keepKey))
            assertEquals("真实进度完好", 3L, MediaLibrary.getProgress(keepKey)?.value)
            assertEquals("真实标题回填", "keep481.txt", itemOf(keepKey)?.title)
            assertExportSha("keep-after-heal", keepId, keepBytes, outDir)
            assertTrue("落盘应可排空", MediaLibrary.flush(5000L))
            assertFalse("落盘不应含孤儿标题明文", libraryFile().readText(Charsets.UTF_8).contains("orphan481"))
            assertFalse("落盘不应含真实标题明文", libraryFile().readText(Charsets.UTF_8).contains("keep481"))
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedRegistrationPlaceholderSurvivesAndBackfillsOnUnlock() {
        createVault()
        val realBytes = sampleBytes("REAL481", 1400)
        val realId = importRootFile("real481.txt", realBytes)
        val key = "v:" + realId
        register(key, "real481.txt", 6L)
        assertTrue("落盘应可排空", MediaLibrary.flush(5000L))
        VaultManager.lock()
        assertEquals("锁定态内存标题应为占位", "保险箱文件", itemOf(key)?.title)
        assertEquals("锁定态自愈应返回 0 不清理", 0, MediaLibrary.purgeOrphanVaultKeys { id -> VaultManager.existsInIndex(id) })
        assertNotNull("锁定态登记保留不被误删", itemOf(key))
        assertEquals("锁定态进度保留", 6L, MediaLibrary.getProgress(key)?.value)
        assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
        assertEquals("解锁后标题回填真名", "real481.txt", itemOf(key)?.title)
        assertEquals("解锁后进度完好", 6L, MediaLibrary.getProgress(key)?.value)
    }

    @Test fun trashNodeRegistrationIsNotOrphanRestoreIntact() {
        createVault()
        val outDir = newTempDir("batch481out")
        try {
            val bytes = sampleBytes("TRASH481", 1700)
            val id = importRootFile("trash481.txt", bytes)
            val key = "v:" + id
            register(key, "trash481.txt", 12L)
            assertTrue("封面应设置成功", MediaLibrary.setCustomCover(key, pngBytes()))
            assertTrue("删除进回收站应成功", VaultManager.delete(id))
            assertTrue("回收站节点应判存在（非孤儿）", VaultManager.existsInIndex(id))
            // 解锁态显式自愈也不应清回收站节点登记
            assertEquals("回收站节点自愈应清 0 条", 0, MediaLibrary.purgeOrphanVaultKeys { n -> VaultManager.existsInIndex(n) })
            assertNotNull("回收站登记保留", itemOf(key))
            assertEquals("回收站进度保留", 12L, MediaLibrary.getProgress(key)?.value)
            assertNotNull("回收站封面记录保留", MediaLibrary.customCoverFile(key))
            VaultManager.lock()
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            assertNotNull("重解锁后回收站登记仍保留", itemOf(key))
            assertTrue("恢复应成功", VaultManager.restoreFromTrash(id))
            assertNotNull("恢复后登记完好", itemOf(key))
            assertEquals("恢复后进度完好", 12L, MediaLibrary.getProgress(key)?.value)
            assertExportSha("trash481-restored", id, bytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun orphanHealIdempotentRepeatedUnlock() {
        createVault()
        val outDir = newTempDir("batch481out")
        try {
            val keepBytes = sampleBytes("KEEP481I", 1300)
            val ghostBytes = sampleBytes("GHOST481", 1200)
            val keepId = importRootFile("keepi481.txt", keepBytes)
            val ghostId = importRootFile("ghost481.txt", ghostBytes)
            register("v:" + keepId, "keepi481.txt", 4L)
            register("v:" + ghostId, "ghost481.txt", 10L)
            installHooks(withNodePurgeNotify = false)
            assertTrue("ghost 进回收站应成功", VaultManager.delete(ghostId))
            assertTrue("ghost 彻底删除应成功", VaultManager.purgeTrashItem(ghostId))
            installHooks(withNodePurgeNotify = true)
            VaultManager.lock()
            assertTrue("首次解锁应成功", VaultManager.unlock(pass))
            assertCleared("首次解锁自愈后 ghost", "v:" + ghostId)
            assertNotNull("真实条目首次解锁后完好", itemOf("v:" + keepId))
            // 重复触发：显式自愈返回 0 且不牵连真实条目
            assertEquals("重复自愈应清 0 条（幂等）", 0, MediaLibrary.purgeOrphanVaultKeys { n -> VaultManager.existsInIndex(n) })
            assertNotNull("真实条目重复自愈后完好", itemOf("v:" + keepId))
            VaultManager.lock()
            assertTrue("二次解锁应成功", VaultManager.unlock(pass))
            assertNotNull("真实条目二次解锁后完好", itemOf("v:" + keepId))
            assertEquals("真实进度二次解锁后完好", 4L, MediaLibrary.getProgress("v:" + keepId)?.value)
            assertCleared("二次解锁后 ghost 仍清", "v:" + ghostId)
            assertExportSha("keepi481", keepId, keepBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }
}
