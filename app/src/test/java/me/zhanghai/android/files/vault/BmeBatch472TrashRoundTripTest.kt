package me.zhanghai.android.files.vault

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.zhanghai.android.files.core.cache.VaultCacheHandler
import me.zhanghai.android.files.core.cache.VaultCacheHooks
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.library.MediaScanner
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
import java.util.zip.ZipFile

/** 第472批：保险箱删除进回收站、恢复与彻底删除真实往返单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/ingest/delete/trashItems/restoreFromTrash/
 *  purgeTrashItem/lock/unlock/export/exportEncryptedBackup/applyBackupImport，
 *  保险箱与样本均在临时目录真实落盘。通读 VaultManager 删除链路后确认既有语义：
 *  - delete 仅改索引把顶层节点迁入回收站根（不删 blob），活动列表/findNode/媒体扫描
 *    都排除回收站节点，节点本身仍在加密索引与密文区，故可一键恢复；
 *  - restoreFromTrash 回原父目录（原父目录不存在或在回收站则回根），同名冲突按
 *    与导入同口径自动编号，恢复后清 trashedAt/originalParentId，只有顶层回收站项可恢复；
 *  - purgeTrashItem 仅接受回收站顶层项：先删索引子树并落盘，再删 b/<id>.bin，
 *    失败回滚索引；彻底删除后界面层再调 MediaLibrary.purgeVaultKeys 清媒体库条目
 *    （本批单测在彻底删除断言中按同一生产口径调用）；
 *  - 备份打包按 index.allNodes() 选 blob：仅进回收站未彻底删除的条目仍被备份完整携带
 *    （这是可恢复语义的必然结果，备份恢复后自然仍在回收站）；彻底删除后节点与 blob
 *    均不在索引内，备份不含其 blob 条目，恢复备份不复活已删文件；
 *  - 锁定态 index==null：delete/restoreFromTrash/purgeTrashItem 均返回 false 不改数据；
 *    不存在的 id 与非目标状态调用均返回 false 不崩、不误删。
 *  组合根注入与第471批同口径补齐：ContentStores.vault、VaultMetadataCiphers.cipher、
 *  VaultCacheHooks.install 三项须按 AppInitializers.initializeVault() 在测试前置注入，
 *  否则媒体扫描/封面/锁定清理等生产入口在单测里会缺桥假阴；ingest 为移动语义，
 *  导入成功删源文件，故样本字节须在导入前留存内存对账。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch472TrashRoundTripTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val pass = "472-trash-pass"
    private val keepTitle = "KEEP_SAMPLE_472"
    private val delTitle = "DELETE_SAMPLE_472"
    // 样本走小说扩展名：MediaScanner 保险箱作用域按扩展名识别小说候选，便于断言回收站文件消失于媒体库扫描
    private val keepBytes: ByteArray get() = ("KEEP_472_MARKER:".toByteArray(Charsets.UTF_8) + ByteArray(5000) { i -> ('K'.code + (i % 26)).toByte() })
    private val delBytes: ByteArray get() = ("DELETE_472_MARKER:".toByteArray(Charsets.UTF_8) + ByteArray(6000) { i -> ('D'.code + (i % 26)).toByte() })

    private fun vaultDir(): File = File(context.filesDir, "vault")

    private fun blobsDir(): File = File(vaultDir(), "b")

    private fun resetVaultState() {
        runCatching { VaultManager.lock() }
        // 与组合根 AppInitializers.initializeVault() 同口径三项注入（第471批 CI 连环修复口径）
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

    private fun containsBytes(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return true
        }
        return false
    }

    private fun newTempDir(tag: String): File =
        File.createTempFile(tag, "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }

    /** 建箱并导入保留/待删两个样本，返回 (保留 id, 待删 id)；样本字节于导入前已留存于属性对账。 */
    private fun createVaultWithTwoSamples(): Pair<String, String> {
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功, 实际=unlocked:" + VaultManager.unlocked.value, VaultManager.createVault(pass))
        assertTrue("建箱后应解锁, 实际=unlocked:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        val srcDir = File.createTempFile("batch472src", ".tmp").parentFile
        val keepSrc = File(srcDir, keepTitle + ".txt")
        val delSrc = File(srcDir, delTitle + ".txt")
        keepSrc.writeBytes(keepBytes)
        delSrc.writeBytes(delBytes)
        val keepBefore = keepSrc.readBytes()
        val delBefore = delSrc.readBytes()
        assertArrayEquals("导入前基线-保留", keepBytes, keepBefore)
        assertArrayEquals("导入前基线-待删", delBytes, delBefore)
        try {
            val res = VaultManager.ingest(listOf(keepSrc, delSrc))
            assertTrue("导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported,
                res.failed.isEmpty() && res.imported == 2)
            // ingest 移动语义：成功后源文件被删除（既定设计），对账走导入前内存基线
            assertFalse("导入后保留源应已被移动删除", keepSrc.exists())
            assertFalse("导入后待删源应已被移动删除", delSrc.exists())
        } finally {
            keepSrc.delete(); delSrc.delete()
        }
        val nodes = VaultManager.listAllNodes()
        assertEquals("实际=nodes:" + nodes.map { it.name }, 2, nodes.size)
        val keepId = nodes.first { it.name == keepTitle + ".txt" }.id
        val delId = nodes.first { it.name == delTitle + ".txt" }.id
        assertEquals("保留节点大小", keepBytes.size.toLong(), VaultManager.findNode(keepId)?.size)
        assertEquals("待删节点大小", delBytes.size.toLong(), VaultManager.findNode(delId)?.size)
        return keepId to delId
    }

    private fun exportToString(nodeId: String, outDir: File): ByteArray {
        val exported = VaultManager.export(nodeId, outDir)
        assertNotNull("实际=export:null nodeId=" + nodeId, exported)
        return exported!!.readBytes()
    }

    @Test fun deleteToTrashHidesFromActiveAndMediaScanRestoreByteIdentical() {
        val (keepId, delId) = createVaultWithTwoSamples()
        val outDir = newTempDir("batch472out")
        try {
            val delNodeBefore = VaultManager.findNode(delId)!!
            val delSizeBefore = delNodeBefore.size
            val delNameBefore = delNodeBefore.name
            val delBlobBefore = File(blobsDir(), delId + ".bin")
            assertTrue("待删 blob 应存在", delBlobBefore.isFile)
            // 进媒体库（保险箱条目走 v: key）后删除：活动列表/媒体扫描/findNode 均不应再显示
            val added = MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, listOf("v:" + delId to delNameBefore, "v:" + keepId to keepTitle + ".txt"))
            assertEquals("实际=added:" + added.toString(), 2, added.added)
            assertTrue("删除前媒体扫描应含待删文件",
                MediaScanner.scan(MediaLibrary.SCOPE_VAULT, MediaLibrary.TYPE_NOVEL).any { it.key == "v:" + delId })

            assertTrue("删除进回收站应成功", VaultManager.delete(delId))

            val activeAfter = VaultManager.listAllNodes()
            assertEquals("删除后活动列表只剩保留文件: 实际=" + activeAfter.map { it.name }, 1, activeAfter.size)
            assertEquals("保留文件不受影响", keepTitle + ".txt", activeAfter[0].name)
            assertEquals("待删节点 findNode 应为 null", null, VaultManager.findNode(delId))
            assertTrue("isInTrash 应为真", VaultManager.isInTrash(delId))
            assertEquals("回收站计数", 1, VaultManager.trashCount())
            val trash = VaultManager.trashItems()
            assertEquals("回收站应只含被删项", listOf(delId), trash.map { it.id })
            assertEquals("回收站项标题不变", delNameBefore, trash[0].name)
            assertEquals("回收站项大小不变", delSizeBefore, trash[0].size)
            assertTrue("回收站期间 blob 保留（恢复语义）", delBlobBefore.isFile)
            // 媒体库扫描只遍历活动节点：已删项不再是候选，保留项仍在
            val scanAfterDelete = MediaScanner.scan(MediaLibrary.SCOPE_VAULT, MediaLibrary.TYPE_NOVEL)
            assertFalse("删除后媒体扫描不应含已删文件: 实际=" + scanAfterDelete.map { it.key },
                scanAfterDelete.any { it.key == "v:" + delId })
            assertTrue("删除后媒体扫描应仍含保留文件",
                scanAfterDelete.any { it.key == "v:" + keepId })
            // 已手动登记的媒体库条目：移入回收站本身不由 VaultManager 清理（界面在彻底删除时清）；
            // 本批断言媒体库扫描面不含已删项，彻底删除轮再断言 purgeVaultKeys 清理面。

            // 重复删除已在回收站的节点按既有口径返回 false，不崩、不影响回收站项
            assertFalse("重复删除回收站项应被拒", VaultManager.delete(delId))
            assertEquals("重复删除后回收站不变", listOf(delId), VaultManager.trashItems().map { it.id })

            // 恢复：回根目录、原名、原大小，内容逐字节一致，保留文件同期不受影响
            assertTrue("恢复应成功", VaultManager.restoreFromTrash(delId))
            assertFalse("恢复后不应在回收站", VaultManager.isInTrash(delId))
            assertEquals("恢复后回收站应空", 0, VaultManager.trashCount())
            val restored = VaultManager.findNode(delId)
            assertNotNull("恢复后 findNode 应命中", restored)
            assertEquals("恢复后标题不变", delNameBefore, restored!!.name)
            assertEquals("恢复后大小不变", delSizeBefore, restored.size)
            assertEquals("恢复后仍在活动列表", 2, VaultManager.listAllNodes().size)
            assertArrayEquals("实际=restoredSha:" + sha256Hex(delBytes),
                delBytes, exportToString(delId, outDir))
            assertArrayEquals("实际=keepSha:" + sha256Hex(keepBytes),
                keepBytes, exportToString(keepId, outDir))
        } finally { outDir.deleteRecursively() }
    }

    @Test fun purgeTrashItemRemovesBlobAndIndexRevivesNotAfterRelock() {
        val (keepId, delId) = createVaultWithTwoSamples()
        val outDir = newTempDir("batch472out")
        try {
            MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, listOf("v:" + delId to delTitle + ".txt"))
            // 尚未进回收站的节点不能彻底删除（防误删活动文件）
            assertFalse("活动节点彻底删除应被拒", VaultManager.purgeTrashItem(delId))
            assertTrue("被拒后活动节点仍在", VaultManager.findNode(delId) != null)

            assertTrue("删除进回收站应成功", VaultManager.delete(delId))
            val delBlob = File(blobsDir(), delId + ".bin")
            assertTrue("进回收站后 blob 尚存", delBlob.isFile)
            val keepBlob = File(blobsDir(), keepId + ".bin")
            assertTrue("保留 blob 应存在", keepBlob.isFile)

            // 与 VaultActivity 同口径：彻底删除成功后由界面调 purgeVaultKeys 清媒体库条目
            val subtree = VaultManager.subtreeIds(delId)
            assertTrue("彻底删除应成功", VaultManager.purgeTrashItem(delId))
            MediaLibrary.purgeVaultKeys(subtree)
            assertFalse("彻底删除后 blob 应不存在", delBlob.exists())
            assertTrue("保留 blob 不受影响", keepBlob.isFile)
            assertEquals("彻底删除后回收站应空", 0, VaultManager.trashCount())
            assertEquals("彻底删除后媒体库应无已删条目",
                emptyList<String>(), MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).map { it.key })

            // 锁定后重解锁：index 中已无残留（findNode/trash 均空），保留文件仍可导出一致
            VaultManager.lock()
            assertFalse("锁定后应未解锁", VaultManager.unlocked.value)
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            assertEquals("重解锁后已删节点仍不存在", null, VaultManager.findNode(delId))
            assertFalse("重解锁后已删 blob 仍不存在", delBlob.exists())
            assertEquals("重解锁后回收站仍空", 0, VaultManager.trashCount())
            assertEquals("重解锁后活动列表只剩保留文件", 1, VaultManager.listAllNodes().size)
            assertArrayEquals("实际=keepAfterPurgeSha:" + sha256Hex(keepBytes),
                keepBytes, exportToString(keepId, outDir))
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedStateDeleteRestorePurgeRejectedAndMissingIdSafe() {
        val (keepId, delId) = createVaultWithTwoSamples()
        val outDir = newTempDir("batch472out")
        try {
            assertTrue("删除进回收站应成功", VaultManager.delete(delId))

            // 不存在的 id：三入口均返回 false，不崩、不误删其他节点
            val missing = "nonexistent-472-id"
            assertFalse("不存在 id 删除应被拒", VaultManager.delete(missing))
            assertFalse("不存在 id 恢复应被拒", VaultManager.restoreFromTrash(missing))
            assertFalse("不存在 id 彻底删除应被拒", VaultManager.purgeTrashItem(missing))
            assertEquals("不存在 id 后活动列表不变", 1, VaultManager.listAllNodes().size)
            assertEquals("不存在 id 后回收站不变", listOf(delId), VaultManager.trashItems().map { it.id })

            // 非目标状态：活动节点恢复应被拒（不在回收站顶层）；回收站项重复删已在上轮覆盖
            assertFalse("活动节点恢复应被拒", VaultManager.restoreFromTrash(keepId))
            assertTrue("被拒后保留节点仍在", VaultManager.findNode(keepId) != null)

            // 锁定态：三入口全部被拒且数据不变（blob 与回收站项原样保留在盘）
            val delBlob = File(blobsDir(), delId + ".bin")
            assertTrue("锁定前待删 blob 应存在", delBlob.isFile)
            VaultManager.lock()
            assertFalse("锁定后应未解锁", VaultManager.unlocked.value)
            assertFalse("锁定态删除应被拒", VaultManager.delete(keepId))
            assertFalse("锁定态恢复应被拒", VaultManager.restoreFromTrash(delId))
            assertFalse("锁定态彻底删除应被拒", VaultManager.purgeTrashItem(delId))
            assertTrue("锁定被拒后 blob 仍在盘", delBlob.isFile)
            assertEquals("锁定态回收站列表口径（无索引为空）", 0, VaultManager.trashItems().size)
            assertEquals("锁定态 findNode 应为 null", null, VaultManager.findNode(keepId))

            // 重新解锁：数据与锁定前一致，回收站/恢复链路重新可用且内容不变
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            assertEquals("重解锁后回收站项仍在", listOf(delId), VaultManager.trashItems().map { it.id })
            assertTrue("重解锁后仍可恢复", VaultManager.restoreFromTrash(delId))
            assertArrayEquals("实际=afterLockRejectSha:" + sha256Hex(delBytes),
                delBytes, exportToString(delId, outDir))
            assertArrayEquals("实际=keepSha:" + sha256Hex(keepBytes),
                keepBytes, exportToString(keepId, outDir))
        } finally { outDir.deleteRecursively() }
    }

    @Test fun backupAfterPurgeExcludesDeletedBlobAndRestoreDoesNotRevive() {
        val (keepId, delId) = createVaultWithTwoSamples()
        val backupDir = newTempDir("batch472backup")
        val outDir = newTempDir("batch472out")
        try {
            assertTrue("删除进回收站应成功", VaultManager.delete(delId))
            assertTrue("彻底删除应成功", VaultManager.purgeTrashItem(delId))

            val exported = VaultManager.exportEncryptedBackup(backupDir, "batch472-backup.zip")
            val success = exported as? VaultManager.BackupExportResult.Success
                ?: throw AssertionError("导出备份应成功: " + exported.toString())
            val backupFile = success.file
            assertTrue("备份文件应存在且非空", backupFile.isFile && backupFile.length() > 0L)
            val backupBytes = backupFile.readBytes()
            // 按备份格式可查范围断言：备份为密文包，不得含样本标记/标题明文；
            // 条目表中不得有已彻底删除节点 blob（b/<delId>.bin），只保留保留文件 blob
            assertFalse("备份不得含待删样本标记明文", containsBytes(backupBytes, delBytes))
            assertFalse("备份不得含待删标题明文", containsBytes(backupBytes, delTitle.toByteArray(Charsets.UTF_8)))
            val entryNames = ArrayList<String>()
            ZipFile(backupFile).use { zip ->
                val en = zip.entries()
                while (en.hasMoreElements()) entryNames.add(en.nextElement().name)
            }
            assertFalse("备份条目不应含已删 blob: 实际=" + entryNames, entryNames.contains("b/" + delId + ".bin"))
            assertTrue("备份条目应含保留 blob: 实际=" + entryNames, entryNames.contains("b/" + keepId + ".bin"))
            val indexEntry = ZipFile(backupFile).use { zip ->
                val entry = zip.getEntry("index.bin") ?: throw AssertionError("缺少 index.bin 条目")
                zip.getInputStream(entry).use { it.readBytes() }
            }
            assertFalse("备份 index 不得含待删标题明文", containsBytes(indexEntry, delTitle.toByteArray(Charsets.UTF_8)))

            assertTrue("校验备份应通过: " + VaultManager.validateBackupZip(backupFile).toString(),
                VaultManager.validateBackupZip(backupFile) is VaultManager.BackupImportResult.Validated)
            val applied = VaultManager.applyBackupImport(backupFile)
            assertTrue("应用备份应成功: " + applied.toString(), applied is VaultManager.BackupApplyResult.Success)
            assertFalse("恢复备份后应保持锁定态", VaultManager.unlocked.value)
            // 与第468/470批同口径：applyBackupImport 后的正确暗码解锁不在 JVM 层作门
            // （Robolectric renameTo 影子语义假阴由仪器化覆盖）；JVM 层以恢复后密文文件面断言：
            // 已删 blob 不复活文件、保留 blob 与备份条目逐字节一致、不存在已删 blob 文件。
            val restoredDelBlob = File(blobsDir(), delId + ".bin")
            assertFalse("恢复备份后已删 blob 不应复活", restoredDelBlob.exists())
            val restoredKeepBlob = File(blobsDir(), keepId + ".bin")
            assertTrue("恢复备份后保留 blob 应存在", restoredKeepBlob.isFile)
            val keepEntry = ZipFile(backupFile).use { zip ->
                val entry = zip.getEntry("b/" + keepId + ".bin") ?: throw AssertionError("缺少保留 blob 条目")
                zip.getInputStream(entry).use { it.readBytes() }
            }
            assertArrayEquals("实际=restoredKeepBlobSha:" + sha256Hex(keepEntry), keepEntry, restoredKeepBlob.readBytes())
            // 盘上 index 密文亦不含已删标题明文（双保险）
            val diskIndex = File(vaultDir(), "index.bin")
            assertTrue("恢复后 index.bin 应存在", diskIndex.isFile)
            assertFalse("恢复后 index 不得含已删标题明文", containsBytes(diskIndex.readBytes(), delTitle.toByteArray(Charsets.UTF_8)))
        } finally {
            backupDir.deleteRecursively()
            outDir.deleteRecursively()
        }
    }
}
