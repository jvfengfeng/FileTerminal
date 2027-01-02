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

/** 第483批: 保险箱批量导入取消/中断一致性复查单测 (Robolectric JVM)。
 *  全程生产入口 init/createVault/ingest/cancelIngest/lock/unlock/exportEncryptedBackup/
 *  applyBackupImport/export; 组合根注入按 AppInitializers 同口径; 新节点只用 id 差集定位;
 *  字节导入前留存内存、导出 SHA 对账; 样本本地临时目录真实落盘。
 *  取消触发: 后台线程跑 ingest, 主线程轮询 progress 后调用生产入口 cancelIngest()/lock() 真触发。
 *  本批无生产 bug 结论 (以测试锁死): 逐项独立提交(加密锁外, 提交短暂持锁 saveIndexLocked,
 *  失败回滚内存节点并删临时 blob, 源仅在提交后删除); 取消中当前项丢弃临时 blob 且 break,
 *  已提交项保留 (与界面文案/pendingAfterCancel 口径一致); 单项失败 continue 不牵连其余;
 *  导入中 lock() 置 cancel+lockAfterIngest 在 finally 收口上锁, 备份导出/恢复由 ingestRunning 守卫拒绝。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch483IngestCancelConsistencyTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val pass = "483-ingest-pass"
    private val wrongPass = "483-ingest-WRONG"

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

    private fun srcRoot(): File = File.createTempFile("batch483src", ".tmp").parentFile

    private fun importRootFile(name: String, bytes: ByteArray): String {
        val src = File(srcRoot(), name)
        src.writeBytes(bytes)
        assertArrayEquals("导入前基线-" + name, bytes, src.readBytes())
        val beforeIds = VaultManager.listAllNodes().map { it.id }.toSet()
        try {
            val res = VaultManager.ingest(listOf(src))
            assertTrue("导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported == 1)
            assertFalse("导入后源应已被移动删除", src.exists())
        } finally { src.delete() }
        val diff = VaultManager.listAllNodes().filter { it.id !in beforeIds }; assertEquals(1, diff.size); return diff[0].id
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

    private fun exportBytes(nodeId: String, outDir: File): ByteArray {
        val exported = VaultManager.export(nodeId, outDir)
        assertNotNull("导出应成功, id=" + nodeId + " failure=" + VaultManager.consumeLastExportFailure(), exported)
        return exported!!.readBytes()
    }

    private fun assertExportEquals(label: String, nodeId: String, expected: ByteArray, outDir: File) {
        val actual = exportBytes(nodeId, outDir)
        assertEquals("实际=" + label + "Sha:" + sha256Hex(expected), sha256Hex(expected), sha256Hex(actual))
        assertArrayEquals("实际=" + label + "Sha:" + sha256Hex(expected), expected, actual)
    }

    private fun blobNames(): Set<String> = blobsDir().listFiles()?.filter { it.isFile }?.map { it.name }?.toSet() ?: emptySet<String>()

    private fun assertIndexBlobConsistent(label: String, extraAllowed: Set<String> = emptySet<String>()) {
        val nodeIds = VaultManager.listAllNodes().filter { !it.isDirectory }.map { it.id }.toSet()
        val blobs = blobNames()
        val expectedBlobNames = nodeIds.map { it + ".bin" }.toSet()
        for (id in nodeIds) {
            assertTrue(label + " index node blob must exist id=" + id, File(blobsDir(), id + ".bin").isFile)
        }
        val orphans = blobs - expectedBlobNames - extraAllowed
        assertEquals(label + " orphan blobs expected empty extra=" + extraAllowed.toString(), emptySet<String>(), orphans)
    }

    private fun writeSrc(name: String, bytes: ByteArray): File {
        val src = File(srcRoot(), name)
        src.writeBytes(bytes)
        assertArrayEquals("baseline-" + name, bytes, src.readBytes())
        return src
    }

    @Test fun batchCancelMidwayKeepsCommittedDropsInFlightNoOrphan() {
        createVault()
        val outDir = newTempDir("batch483out")
        val srcs = ArrayList<File>()
        val expected = HashMap<String, ByteArray>()
        for (i in 0 until 6) {
            val b = sampleBytes("CANCEL483-" + i, 700_000)
            val name = "cancel483_" + i + ".txt"
            expected[name] = b
            srcs.add(writeSrc(name, b))
        }
        try {
            val resultHolder = arrayOfNulls<IngestResult>(1)
            val errorHolder = arrayOfNulls<Throwable>(1)
            val worker = Thread {
                try { resultHolder[0] = VaultManager.ingest(srcs) } catch (t: Throwable) { errorHolder[0] = t }
            }
            worker.start()
            var sawProgress = false
            val deadline = System.currentTimeMillis() + 15000L
            while (System.currentTimeMillis() < deadline && worker.isAlive) {
                val p = VaultManager.progress.value
                if (p != null) { sawProgress = true; VaultManager.cancelIngest(); break }
                Thread.sleep(2L)
            }
            worker.join(30000L)
            assertFalse("ingest worker must finish", worker.isAlive)
            assertNull("ingest must not throw: " + errorHolder[0].toString(), errorHolder[0])
            assertTrue("progress must have been observed (cancel triggered mid-ingest)", sawProgress)
            val res = resultHolder[0] ?: throw AssertionError("missing ingest result")
            assertTrue("cancelled or completed race must be explicit: " + res.toString(), res.cancelled || res.imported == srcs.size)
            assertEquals("progress cleared after ingest", null, VaultManager.progress.value)
            assertTrue("still unlocked after cancel (no lock requested)", VaultManager.unlocked.value)
            val nodes = VaultManager.listAllNodes()
            assertEquals("imported count must equal node count", res.imported, nodes.size)
            for (node in nodes) {
                val exp = expected[node.name] ?: throw AssertionError("unexpected node name=" + node.name)
                assertExportEquals("cancel483-kept-" + node.name, node.id, exp, outDir)
            }
            for (src in srcs) {
                val nodeExists = nodes.any { it.name == src.name }
                if (nodeExists) {
                    assertFalse("committed source must be deleted " + src.name, src.exists())
                } else {
                    assertTrue("uncommitted source must remain " + src.name, src.exists())
                    assertArrayEquals("uncommitted source bytes unchanged " + src.name, expected[src.name], src.readBytes())
                }
            }
            assertIndexBlobConsistent("after-cancel")
            if (res.cancelled) {
                val pending = VaultImportCheck.pendingAfterCancel(srcs.size, res.imported, res.failed.size)
                assertEquals("cancelledSkipped arithmetic", srcs.size - res.imported - res.failed.size, pending)
            }
        } finally {
            srcs.forEach { it.delete() }
            outDir.deleteRecursively()
        }
    }

    @Test fun batchSingleFailureDoesNotAffectOthersAndStaysConsistent() {
        createVault()
        val outDir = newTempDir("batch483out")
        val ok1Bytes = sampleBytes("BOK1483", 3000)
        val dirSubBytes = sampleBytes("BDIR483", 2500)
        val ok2Bytes = sampleBytes("BOK2483", 3000)
        val ok1 = writeSrc("bok483a.txt", ok1Bytes)
        val ok2 = writeSrc("bok483b.txt", ok2Bytes)
        val missing = File(srcRoot(), "batch483-missing.txt")
        assertFalse("missing source must not exist", missing.exists())
        val dirSrc = File(srcRoot(), "batch483dir483")
        dirSrc.mkdirs()
        val inner = File(dirSrc, "inner483.txt")
        inner.writeBytes(dirSubBytes)
        assertArrayEquals("baseline-inner483", dirSubBytes, inner.readBytes())
        try {
            val res = VaultManager.ingest(listOf(ok1, missing, dirSrc, ok2))
            assertEquals("three successes expected: " + res.toString(), 3, res.imported)
            assertEquals("one failure expected: " + res.toString(), 1, res.failed.size)
            assertTrue("failure must name the missing item: " + res.failed.toString(), res.failed[0].contains("batch483-missing.txt"))
            assertFalse("result must not be cancelled", res.cancelled)
            assertFalse("ok1 source deleted", ok1.exists())
            assertFalse("ok2 source deleted", ok2.exists())
            assertFalse("dir source deleted", dirSrc.exists())
            assertFalse("missing source still absent (no fabrication)", missing.exists())
            val nodes = VaultManager.listAllNodes()
            assertEquals("node count", 4, nodes.size)
            val ok1Node = nodes.first { it.name == "bok483a.txt" }
            val ok2Node = nodes.first { it.name == "bok483b.txt" }
            val dirNode = nodes.first { it.name == "batch483dir483" }
            assertTrue("dir node", dirNode.isDirectory)
            val innerNode = nodes.first { it.name == "inner483.txt" }
            assertExportEquals("bok483a", ok1Node.id, ok1Bytes, outDir)
            assertExportEquals("bok483b", ok2Node.id, ok2Bytes, outDir)
            assertExportEquals("batch483-inner", innerNode.id, dirSubBytes, outDir)
            assertIndexBlobConsistent("after-mixed-failure")
        } finally {
            ok1.delete(); ok2.delete(); missing.delete(); dirSrc.deleteRecursively()
            outDir.deleteRecursively()
        }
    }

    @Test fun emptyFileTopLevelIngestsAsZeroByteNode() {
        createVault()
        val outDir = newTempDir("batch483out")
        val empty = writeSrc("empty483.txt", ByteArray(0))
        try {
            val res = VaultManager.ingest(listOf(empty))
            assertTrue("empty ingest must be explicit: " + res.toString(), (res.imported == 1) xor res.failed.isNotEmpty())
            if (res.imported == 1) {
                val node = VaultManager.listAllNodes().first { it.name == "empty483.txt" }
                assertEquals("zero size node", 0L, node.size)
                assertExportEquals("empty483", node.id, ByteArray(0), outDir)
                assertTrue("empty blob file should exist for indexed node", File(blobsDir(), node.id + ".bin").isFile)
            } else {
                assertTrue("empty source retained on failure", empty.exists())
            }
            assertIndexBlobConsistent("after-empty")
        } finally { empty.delete(); outDir.deleteRecursively() }
    }

    @Test fun ingestGuardsLockAndBackupRestoreDuringIngest() {
        createVault()
        val outDir = newTempDir("batch483out")
        try {
            val seedBytes = sampleBytes("SEED483", 2500)
            val seedId = importRootFile("seed483.txt", seedBytes)
            val bkDir0 = newTempDir("batch483bk")
            val backup = run {
                val exported = VaultManager.exportEncryptedBackup(bkDir0, "batch483-seed.zip")
                val success = exported as? VaultManager.BackupExportResult.Success ?: throw AssertionError("backup export should succeed: " + exported.toString())
                success.file
            }
            val bigBytes = sampleBytes("BIG483", 3_000_000)
            val bigSrc = writeSrc("big483.txt", bigBytes)
            val resHolder = arrayOfNulls<IngestResult>(1)
            val errHolder = arrayOfNulls<Throwable>(1)
            val worker = Thread {
                try { resHolder[0] = VaultManager.ingest(listOf(bigSrc)) } catch (t: Throwable) { errHolder[0] = t }
            }
            worker.start()
            var sawProgress = false
            val deadline = System.currentTimeMillis() + 15000L
            while (System.currentTimeMillis() < deadline && worker.isAlive) {
                if (VaultManager.progress.value != null) { sawProgress = true; break }
                Thread.sleep(2L)
            }
            assertTrue("ingest must be running (progress observed)", sawProgress)
            val bkDir = newTempDir("batch483bk2")
            try {
                val exportRes = VaultManager.exportEncryptedBackup(bkDir, "during483.zip")
                val msg = when (exportRes) {
                    is VaultManager.BackupExportResult.Failed -> exportRes.message
                    else -> ""
                }
                assertEquals("backup export during ingest must fail: " + exportRes.toString(), "保险箱正在导入文件，请稍后再导出备份", msg)
            } finally { bkDir.deleteRecursively() }
            val applyRes = VaultManager.applyBackupImport(backup)
            val applyMsg = when (applyRes) {
                is VaultManager.BackupApplyResult.Failed -> applyRes.message
                else -> ""
            }
            assertEquals("backup apply during ingest must fail: " + applyRes.toString(), "保险箱正在导入文件，无法导入备份", applyMsg)
            VaultManager.lock()
            worker.join(30000L)
            assertFalse("worker must finish", worker.isAlive)
            assertNull("worker must not throw: " + errHolder[0].toString(), errHolder[0])
            assertFalse("vault must be locked after ingest-with-lock-request", VaultManager.unlocked.value)
            assertArrayEquals("big source bytes intact", bigBytes, bigSrc.readBytes())
            assertTrue("seed blob still present locked", File(blobsDir(), seedId + ".bin").isFile)
            assertTrue("unlock after guarded ingest", VaultManager.unlock(pass))
            val nodesAfter = VaultManager.listAllNodes()
            // big file either committed before lock took effect at item boundary or dropped; seed must remain and be consistent.
            // lock() sets cancel flag, so in-flight item is dropped at next chunk check OR committed then loop ends and finally locks.
            // Assert seed intact and index/blob consistency whatever the race; bigSrc existence must match node presence.
            val bigNode = nodesAfter.firstOrNull { it.name == "big483.txt" }
            if (bigNode == null) {
                assertTrue("big source remains when node absent", bigSrc.exists())
            } else {
                assertExportEquals("big483-committed", bigNode.id, bigBytes, outDir)
                assertFalse("big source deleted when committed", bigSrc.exists())
            }
            assertExportEquals("seed483-after-guards", seedId, seedBytes, outDir)
            assertIndexBlobConsistent("after-guards")
            val afterBytes = sampleBytes("AFTER483", 2000)
            val afterId = importRootFile("after483.txt", afterBytes)
            assertExportEquals("after483", afterId, afterBytes, outDir)
            bigSrc.delete()
        } finally {
            outDir.deleteRecursively()
        }
    }

    @Test fun sameNameBatchAutoNumbersWithoutOverwrite() {
        createVault()
        val outDir = newTempDir("batch483out")
        val aBytes = sampleBytes("DUPA483", 2600)
        val bBytes = sampleBytes("DUPB483", 2600)
        try {
            val firstId = importRootFile("dup483.txt", aBytes)
            assertEquals("first keeps name", "dup483.txt", findActive(firstId).name)
            val sub = File(srcRoot(), "batch483sub")
            sub.mkdirs()
            val b = File(sub, "dup483.txt")
            b.writeBytes(bBytes)
            assertArrayEquals("baseline-dup483-b", bBytes, b.readBytes())
            try {
                val res = VaultManager.ingest(listOf(b))
                assertEquals("second import count", 1, res.imported)
                assertTrue("second failed empty", res.failed.isEmpty())
            } finally { b.delete(); sub.delete() }
            val second = VaultManager.listAllNodes().first { it.name == "dup483 (1).txt" }
            assertEquals("second auto-numbered", "dup483 (1).txt", second.name)
            assertExportEquals("dup483-first", firstId, aBytes, outDir)
            assertExportEquals("dup483-second", second.id, bBytes, outDir)
            assertTrue("both blobs independent", File(blobsDir(), firstId + ".bin").isFile && File(blobsDir(), second.id + ".bin").isFile)
            assertFalse("ids distinct", firstId == second.id)
            assertIndexBlobConsistent("after-samename")
        } finally { outDir.deleteRecursively() }
    }
}
