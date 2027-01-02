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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

/** 第476批：保险箱新建目录同名冲突与 ingest 同名/失败半程真实往返单测（Robolectric JVM）。
 *  先排查复制入口结论：VaultManager 无 duplicate/copy/clone 节点入口（图谱 copy 均为本地
 *  FileJobs），唯一同内容再入方式是导出到本地后重新 ingest（移动语义，导出后即独立节点与
 *  blob）；本批聚焦 createDirectory 与 ingest 同名、非法名、批量失败与锁定语义。
 *  全程走生产入口 init/createVault/createDirectory/ingest/move/rename/delete/restoreFromTrash/
 *  lock/unlock/export，样本在临时目录真实落盘。通读确认的既有语义：
 *  - createDirectory 同名走 uniqueName 自动编号（文件与目录同名同样编号，不覆盖）与非法名返回 false；
 *  - ingest 根级同名走 uniqueName 编号不覆盖，目录树子项同名在树内按 importRecursive 原名保留、
 *    整棵根名与现有同名时仅根自动编号；逐项独立提交：单项失败清理其密文并继续，
 *    已成功项落锁内提交且源移动删除在提交后，失败项源保留；会话中途上锁则该项密文丢弃结束。
 *  本批发现并修复的真 bug：createDirectory 不校验父目录——父不存在或父在回收站时旧实现
 *  仍建出目录，索引留父链断裂的孤儿（列表/findNode 不见、无入口可达），属静默残留；
 *  已按 move 同口径补父存在、为目录、非活动回收站检查，父非法一律 false 不落盘。
 *  组合根三项注入与第475批同口径；ingest 移动语义删源，对账字节导入前留存内存。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch476VaultCreateIngestConflictTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val pass = "476-create-pass"
    private val wrongPass = "476-create-WRONG"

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

    private fun srcRoot(): File = File.createTempFile("batch476src", ".tmp").parentFile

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
        return VaultManager.listAllNodes().filter { it.id !in beforeIds }.maxByOrNull { it.lastModified }!!.id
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

    @Test fun createDirectorySameNameAutoNumbersForFolderAndFile() {
        createVault()
        val outDir = newTempDir("batch476out")
        try {
            val fileBytes = sampleBytes("CFILE476", 2600)
            val fileId = importRootFile("taken476.txt", fileBytes)
            val firstId = createFolder(null, "dup476")
            assertEquals("首建文件名应为原名", "dup476", findActive(firstId).name)

            // 与已有目录同名：自动编号，两目录并存
            val secondId = createFolder(null, "dup476")
            assertEquals("同名目录应自动编号", "dup476 (1)", findActive(secondId).name)
            assertEquals("首目录原名不受影响", "dup476", findActive(firstId).name)
            val thirdId = createFolder(null, "dup476")
            assertEquals("再同名应续号", "dup476 (2)", findActive(thirdId).name)

            // 与已有文件同名（含扩展名口径）：同样自动编号不覆盖文件
            val dirAsFileId = createFolder(null, "taken476.txt")
            assertEquals("与文件同名目录应自动编号", "taken476 (1).txt", findActive(dirAsFileId).name)
            assertEquals("文件保留原名", "taken476.txt", findActive(fileId).name)
            assertExportEquals("create-file-kept", fileId, fileBytes, outDir)

            // 子目录内同名独立编号（作用域为同父）
            val child1 = createFolder(firstId, "child476")
            val child2 = createFolder(firstId, "child476")
            assertEquals("子目录同名应编号", "child476 (1)", findActive(child2).name)
            assertEquals("子目录首个原名", "child476", findActive(child1).name)
            assertEquals("不同父目录同名不冲突", "dup476", findActive(createFolder(secondId, "dup476")).name)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun createDirectoryInvalidNamesAndBadParentsRejected() {
        createVault()
        val outDir = newTempDir("batch476out")
        try {
            val keeperBytes = sampleBytes("KEEP476", 2200)
            val keeperId = importRootFile("keeper476.txt", keeperBytes)
            val folderId = createFolder(null, "ok476")
            val separator = File.separator
            val slashName = "a" + separator + "b476"
            val backslashName = "a" + 92.toChar() + "b476"
            val controlName = "bad" + 10.toChar() + "name476"
            val tabName = "bad" + 9.toChar() + "name476"
            val invalidNames = listOf("", "   ", slashName, backslashName, controlName, tabName, "bad476.", ".", "..", "n".repeat(256))
            val countBefore = VaultManager.listAllNodes().size
            for (candidate in invalidNames) {
                assertFalse("无效名建目录应被拒, nameLen=" + candidate.length.toString() + " name=" + candidate.take(24), VaultManager.createDirectory(null, candidate))
            }
            assertEquals("无效名不应新增任何节点", countBefore, VaultManager.listAllNodes().size)

            // 父目录非法：不存在、为文件、父在回收站（真 bug 回归面）
            val missing = "nonexistent-476-id"
            assertFalse("父不存在建目录应被拒", VaultManager.createDirectory(missing, "orphan476"))
            assertFalse("父为普通文件建目录应被拒", VaultManager.createDirectory(keeperId, "underfile476"))
            assertTrue("删除文件夹应成功（制造回收站父）", VaultManager.delete(folderId))
            assertFalse("父在回收站建目录应被拒", VaultManager.createDirectory(folderId, "orphan476"))
            assertEquals("被拒建目录不应落盘孤儿节点（回收站仍只有被删文件夹）", listOf(folderId), VaultManager.trashItems().map { it.id })
            assertEquals("被拒后活动列表仍只有保留文件", listOf(keeperId), VaultManager.listAllNodes().map { it.id })
            assertFalse("keeper 不应在回收站", VaultManager.isInTrash(keeperId))
            // 恢复父后建子目录恢复可用，证明拒收没有污染索引
            assertTrue("恢复文件夹应成功", VaultManager.restoreFromTrash(folderId))
            val childId = createFolder(folderId, "nowok476")
            assertEquals("恢复后建子目录父应正确", folderId, findActive(childId).parentId)
            assertExportEquals("badparent-keeper", keeperId, keeperBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun ingestSameNameNumbersAndPreparedRenameRespected() {
        createVault()
        val outDir = newTempDir("batch476out")
        try {
            val aBytes = sampleBytes("IA476", 2800)
            val bBytes = sampleBytes("IB476", 2800)
            val cBytes = sampleBytes("IC476", 2400)
            val firstId = importRootFile("dup476.txt", aBytes)
            val secondId = importRootFile("dup476.txt", bBytes)
            assertEquals("同名第二次导入应自动编号", "dup476 (1).txt", findActive(secondId).name)
            assertEquals("首次导入原名不变", "dup476.txt", findActive(firstId).name)
            assertExportEquals("ingest-first", firstId, aBytes, outDir)
            assertExportEquals("ingest-second", secondId, bBytes, outDir)
            assertTrue("两次导入 blob 应各自独立", File(blobsDir(), firstId + ".bin").isFile && File(blobsDir(), secondId + ".bin").isFile)
            assertFalse("两节点 id 应不同", firstId == secondId)

            // 预检 AUTO_RENAME 口径：renamedNames 指定的编号名被尊重且仍过 uniqueName 兜底
            val src = File(srcRoot(), "dup476.txt")
            src.writeBytes(cBytes)
            assertArrayEquals("导入前基线-c", cBytes, src.readBytes())
            try {
                val res = VaultManager.ingest(listOf(src), mapOf(src.absolutePath to "dup476 (9).txt"))
                assertTrue("带预检编号名导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported == 1)
                assertFalse("导入后源应已被移动删除", src.exists())
            } finally { src.delete() }
            val third = VaultManager.listAllNodes().single { it.name == "dup476 (9).txt" }
            assertEquals("预检编号名应被尊重", "dup476 (9).txt", third.name)
            assertExportEquals("ingest-third", third.id, cBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun ingestMixedBatchFailedItemKeepsSourceAndSuccessesStand() {
        createVault()
        val outDir = newTempDir("batch476out")
        try {
            val ok1Bytes = sampleBytes("MIXOK1476", 3000)
            val ok2Bytes = sampleBytes("MIXOK2476", 3000)
            val missingSrc = File(srcRoot(), "batch476-missing-source.txt")
            val ok1 = File(srcRoot(), "mix476a.txt")
            val ok2 = File(srcRoot(), "mix476b.txt")
            ok1.writeBytes(ok1Bytes)
            ok2.writeBytes(ok2Bytes)
            assertArrayEquals("导入前基线-ok1", ok1Bytes, ok1.readBytes())
            assertArrayEquals("导入前基线-ok2", ok2Bytes, ok2.readBytes())
            assertFalse("缺失源不应存在", missingSrc.exists())
            var res: IngestResult? = null
            try {
                res = VaultManager.ingest(listOf(ok1, missingSrc, ok2))
                assertTrue("混合批应至少成功一项: 实际=" + res.toString(), res.imported >= 1)
                assertFalse("源缺失项应明确报错不静默: 实际=" + res.failed.toString(), res.failed.isEmpty())
                assertFalse("成功源应已被移动删除（ok1）", ok1.exists())
                assertEquals("成功后 ok2 行为应与结果一致", res.imported == 2, !ok2.exists())
                if (res.imported == 2) assertTrue("两成功项均应已移入", VaultManager.listAllNodes().size >= 2)
            } finally { ok1.delete(); ok2.delete(); missingSrc.delete() }
            // 已成功导入项内容完整可导出（中途失败不回滚已成功项、源删除口径以提交为准）
            val importedA = VaultManager.listAllNodes().firstOrNull { it.name == "mix476a.txt" }
            assertNotNull("首项应已导入", importedA)
            assertExportEquals("mix-a", importedA!!.id, ok1Bytes, outDir)
            val importedB = VaultManager.listAllNodes().firstOrNull { it.name == "mix476b.txt" }
            if (res!!.imported == 2) {
                assertNotNull("尾项应已导入（失败项不阻断后续项）", importedB)
                assertExportEquals("mix-b", importedB!!.id, ok2Bytes, outDir)
            } else {
                assertEquals("结果为仅一项成功时尾项不应导入", null, importedB)
            }
        } finally { outDir.deleteRecursively() }
    }

    @Test fun exportedCopyReimportIsIndependentNodeAndBlob() {
        createVault()
        val outDir = newTempDir("batch476out")
        try {
            val origBytes = sampleBytes("COPY476", 3400)
            val origId = importRootFile("orig476.txt", origBytes)
            val copyDir = newTempDir("batch476copy")
            try {
                // 无节点复制入口后的唯一同内容再入路径：导出到本地再 ingest（移动语义原件删除）
                val exported = VaultManager.export(origId, copyDir)
                assertNotNull("导出应成功 failure=" + VaultManager.consumeLastExportFailure(), exported)
                val copySrc = exported!!
                assertEquals("导出文件名应为原名", "orig476.txt", copySrc.name)
                assertArrayEquals("导出字节应与基线一致", origBytes, copySrc.readBytes())
                val res = VaultManager.ingest(listOf(copySrc))
                assertTrue("副本重新导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported == 1)
                assertFalse("重新导入后导出源应已被移动删除", copySrc.exists())
            } finally { copyDir.deleteRecursively() }
            val copyNode = VaultManager.listAllNodes().single { it.name == "orig476 (1).txt" }
            assertFalse("副本节点 id 应独立于原件", copyNode.id == origId)
            assertTrue("原件与副本 blob 应各自独立存在", File(blobsDir(), origId + ".bin").isFile && File(blobsDir(), copyNode.id + ".bin").isFile)
            val renamed = VaultManager.rename(copyNode.id, "copy476-renamed.txt")
            assertEquals("改副本名应成功", VaultRenameStatus.RENAMED, renamed.status)
            assertEquals("原件名不受副本改名影响", "orig476.txt", findActive(origId).name)
            assertExportEquals("copy-orig-still", origId, origBytes, outDir)
            // 删除并彻底删除副本，原件与内容不受影响
            assertTrue("删除副本应成功", VaultManager.delete(copyNode.id))
            assertTrue("彻底删除副本应成功", VaultManager.purgeTrashItem(copyNode.id))
            assertFalse("副本 blob 应已删", File(blobsDir(), copyNode.id + ".bin").exists())
            assertTrue("原件 blob 应保留", File(blobsDir(), origId + ".bin").isFile)
            assertExportEquals("copy-orig-after-purge", origId, origBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedCreateAndIngestRejectedWithoutDataLoss() {
        createVault()
        val outDir = newTempDir("batch476out")
        try {
            val bytes = sampleBytes("LOCK476", 2600)
            val fileId = importRootFile("lock476.txt", bytes)
            val src = File(srcRoot(), "lock476-src.txt")
            src.writeBytes(bytes)
            assertArrayEquals("导入前基线-locksrc", bytes, src.readBytes())
            VaultManager.lock()
            assertFalse("锁定后应未解锁", VaultManager.unlocked.value)
            assertFalse("锁定态建目录应被拒", VaultManager.createDirectory(null, "locked476"))
            assertEquals("锁定态活动列表应为空（无索引）", 0, VaultManager.listAllNodes().size)
            var lockedRes: IngestResult? = null
            try {
                lockedRes = VaultManager.ingest(listOf(src))
                assertEquals("锁定态导入成功数应为 0: 实际=" + lockedRes.toString(), 0, lockedRes.imported)
                assertFalse("锁定态导入应明确失败上报: 实际=" + lockedRes.failed.toString(), lockedRes.failed.isEmpty())
                assertTrue("锁定态导入被拒后源应保留（移动语义不触发删除）", src.exists())
                assertArrayEquals("被拒后源字节应不变", bytes, src.readBytes())
            } finally { src.delete() }
            assertTrue("锁定被拒后原件 blob 仍在盘", File(blobsDir(), fileId + ".bin").isFile)
            assertFalse("错误暗码不得解锁", VaultManager.unlock(wrongPass))
            assertEquals("实际=lastUnlockError:" + VaultManager.lastUnlockError.toString(), VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
            assertFalse("错误暗码后建目录仍应被拒", VaultManager.createDirectory(null, "locked476"))
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            assertEquals("重解锁后原文件仍在且原名", "lock476.txt", findActive(fileId).name)
            val folderId = createFolder(null, "afterlock476")
            assertEquals("重解锁后建目录可用", "afterlock476", findActive(folderId).name)
            assertExportEquals("locked-476", fileId, bytes, outDir)
        } finally { outDir.deleteRecursively() }
    }
}
