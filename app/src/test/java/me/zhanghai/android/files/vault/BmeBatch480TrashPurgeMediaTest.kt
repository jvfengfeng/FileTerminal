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
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 第480批：保险箱回收站彻底删除四条路径与媒体库登记联动全路径复查单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/createDirectory/ingest/move/delete/restoreFromTrash/
 *  purgeTrashItem/emptyTrash/emptyTrashOutcome/purgeExpiredTrashOutcome/lock/unlock/export
 *  与 addToLibrary/setProgress/setCustomCover/customCoverFile；组合根注入按 AppInitializers
 *  同口径（VaultCacheHooks 处理器镜像组合根 onVaultNodesPurged 与 onVaultNodeRenamed，
 *  VaultMetadataCiphers 解锁/上锁回调一并接线）。定位新节点只用 id 差集；
 *  裸空集一律显式类型；ZIP 条目用 .jpg 图片扩展名；字节导入前留存内存对账。
 *  本批真 bug（已修生产）：purgeTrashItem/emptyTrash 此前只删节点与 blob，
 *  媒体库登记/进度/封面清理仅靠 VaultActivity 界面层手动配对 purgeVaultKeys，
 *  生产入口本身不通知组合根——绕过该界面配对（如 emptyTrash 布尔入口、后续新调用方）
 *  即留孤儿登记；过期清理仅解锁自动路径走组合根名单，手动 purgeExpiredTrashOutcome
 *  依赖界面配对同样不对称。修法：VaultManager.purgeSubtreeLocked 在索引落盘成功后
 *  经 VaultCacheHooks.onVaultNodesPurged 统一通知组合根（成功才通知、回滚不通知、
 *  runCatching 不反噬删除、锁定态守卫不通知），组合根调 purgeVaultKeys 清登记/进度/封面文件；
 *  VaultActivity 四处手动配对改走同一生产口径（重复调用幂等故行为不变）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch480TrashPurgeMediaTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val pass = "480-passcode"

    private fun vaultDir(): File = File(context.filesDir, "vault")
    private fun blobsDir(): File = File(vaultDir(), "b")

    private fun resetVaultState() {
        runCatching { VaultManager.lock() }
        ContentStores.vault = VaultManager
        VaultMetadataCiphers.cipher = VaultManager
        VaultMetadataCiphers.onUnlocked = { MediaLibrary.onVaultUnlocked() }
        VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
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
                if (nodeIds.isNotEmpty()) MediaLibrary.purgeVaultKeys(nodeIds)
            }
        })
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

    private fun zipBytes(): ByteArray {
        val baos = ByteArrayOutputStream()
        val zip = ZipOutputStream(baos)
        zip.putNextEntry(ZipEntry("page1.jpg"))
        zip.write(pngBytes())
        zip.closeEntry()
        zip.putNextEntry(ZipEntry("page2.jpg"))
        zip.write(sampleBytes("PAGE480-2", 300))
        zip.closeEntry()
        zip.close()
        return baos.toByteArray()
    }

    private fun newTempDir(tag: String): File =
        File.createTempFile(tag, "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }

    private fun createVault() {
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功 unlocked=" + VaultManager.unlocked.value.toString(), VaultManager.createVault(pass))
        assertTrue("建箱后应解锁", VaultManager.unlocked.value)
    }

    private fun srcRoot(): File = File.createTempFile("batch480src", ".tmp").parentFile

    private fun importRootFile(name: String, bytes: ByteArray): String {
        val src = File(srcRoot(), name)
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

    private fun createFolder(parentId: String?, name: String): String {
        val beforeIds: Set<String> = VaultManager.listAllNodes().map { it.id }.toSet()
        assertTrue("建文件夹应成功 name=" + name, VaultManager.createDirectory(parentId, name))
        val diff: List<VaultNode> = VaultManager.listAllNodes().filter { it.isDirectory && it.id !in beforeIds }
        assertEquals("新建文件夹应恰一个 name=" + name, 1, diff.size)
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

    @Test fun singleAndSubtreePurgeClearsRegistrationProgressCoverOthersUnaffected() {
        createVault()
        val outDir = newTempDir("batch480out")
        try {
            val keepBytes = sampleBytes("KEEP480", 1500)
            val singleBytes = sampleBytes("SINGLE480", 1600)
            val childABytes = sampleBytes("CHILDA480", 1700)
            val childBBytes = zipBytes()
            val keepId = importRootFile("keep480.txt", keepBytes)
            val singleId = importRootFile("single480.txt", singleBytes)
            val folderId = createFolder(null, "folder480")
            val childAId = importRootFile("childa480.txt", childABytes)
            val childBId = importRootFile("manga480.zip", childBBytes)
            assertTrue("子文件移入文件夹应成功", VaultManager.move(childAId, folderId))
            assertTrue("漫画移入文件夹应成功", VaultManager.move(childBId, folderId))

            val keepKey = "v:" + keepId
            val singleKey = "v:" + singleId
            val childAKey = "v:" + childAId
            val childBKey = "v:" + childBId
            register(keepKey, "keep480.txt", 3L)
            register(singleKey, "single480.txt", 5L)
            register(childAKey, "childa480.txt", 7L)
            register(childBKey, "manga480.zip", 9L)
            assertTrue("单条自定义封面应设置成功", MediaLibrary.setCustomCover(singleKey, pngBytes()))
            assertTrue("子树子文件自定义封面应设置成功", MediaLibrary.setCustomCover(childAKey, pngBytes()))
            assertTrue("子树漫画自定义封面应设置成功", MediaLibrary.setCustomCover(childBKey, pngBytes()))
            val group = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "g480", MediaLibrary.SCOPE_VAULT)
            assertNotNull("分组应创建成功", group)
            assertTrue("单条入分组应成功", MediaLibrary.setGroupItems(group!!.id, listOf(Pair(singleKey, "single480.txt"), Pair(childAKey, "childa480.txt"), Pair(keepKey, "keep480.txt"))))

            // 单条彻底删除：只调生产入口 purgeTrashItem，不再手动配对 purgeVaultKeys
            assertTrue("单条删除进回收站应成功", VaultManager.delete(singleId))
            assertNotNull("进回收站登记保留", itemOf(singleKey))
            assertTrue("单条彻底删除应成功", VaultManager.purgeTrashItem(singleId))
            assertCleared("单条彻底删除后", singleKey)
            assertNotNull("保留条目登记不受牵连", itemOf(keepKey))
            assertEquals("保留进度不受牵连", 3L, MediaLibrary.getProgress(keepKey)?.value)
            assertEquals("分组应只剩保留与子树子项", setOf(keepKey, childAKey), MediaLibrary.groupItems(group.id).map { it.key }.toSet())
            assertExportSha("keep-after-single-purge", keepId, keepBytes, outDir)

            // 子树彻底删除：文件夹整棵（含子文件与漫画子项）登记/进度/封面全清
            assertTrue("文件夹删除进回收站应成功", VaultManager.delete(folderId))
            assertNotNull("进回收站子树登记保留", itemOf(childAKey))
            assertTrue("文件夹彻底删除应成功", VaultManager.purgeTrashItem(folderId))
            assertCleared("子树彻底删除后子文件", childAKey)
            assertCleared("子树彻底删除后漫画子项", childBKey)
            assertNull("文件夹本身无登记不新建", itemOf("v:" + folderId))
            assertNotNull("保留条目仍在", itemOf(keepKey))
            assertEquals("分组只剩保留条目", listOf(keepKey), MediaLibrary.groupItems(group.id).map { it.key })
            assertFalse("子文件 blob 应删", File(blobsDir(), childAId + ".bin").exists())
            assertFalse("漫画子项 blob 应删", File(blobsDir(), childBId + ".bin").exists())
            assertTrue("保留 blob 仍在", File(blobsDir(), keepId + ".bin").exists())
            assertExportSha("keep-after-subtree-purge", keepId, keepBytes, outDir)
            assertTrue("落盘应可排空", MediaLibrary.flush(5000L))
            assertEquals("回收站应空", 0, VaultManager.trashCount())
        } finally { outDir.deleteRecursively() }
    }

    @Test fun emptyTrashClearsAllRegistrationsActiveKept() {
        createVault()
        val outDir = newTempDir("batch480out")
        try {
            val keepBytes = sampleBytes("KEEP480E", 1400)
            val aBytes = sampleBytes("A480E", 1500)
            val bBytes = sampleBytes("B480E", 1600)
            val keepId = importRootFile("keepe480.txt", keepBytes)
            val aId = importRootFile("a480.txt", aBytes)
            val bId = importRootFile("b480.txt", bBytes)
            register("v:" + keepId, "keepe480.txt", 2L)
            register("v:" + aId, "a480.txt", 4L)
            register("v:" + bId, "b480.txt", 6L)
            assertTrue("待清封面应设置成功", MediaLibrary.setCustomCover("v:" + aId, pngBytes()))
            assertTrue("a 进回收站应成功", VaultManager.delete(aId))
            assertTrue("b 进回收站应成功", VaultManager.delete(bId))
            assertEquals("清空前回收站应有两项", 2, VaultManager.trashCount())
            // 只调布尔生产入口 emptyTrash（此前无任何登记清理通知，仅靠界面 Outcome 名单手动配对）
            assertTrue("emptyTrash 应成功", VaultManager.emptyTrash())
            assertCleared("emptyTrash 后 a", "v:" + aId)
            assertCleared("emptyTrash 后 b", "v:" + bId)
            assertNotNull("活动保留条目登记保留", itemOf("v:" + keepId))
            assertEquals("活动保留进度保留", 2L, MediaLibrary.getProgress("v:" + keepId)?.value)
            assertEquals("回收站应空", 0, VaultManager.trashCount())
            assertExportSha("keep-after-empty", keepId, keepBytes, outDir)
            // 空回收站再调仍成功且不牵连活动条目
            assertTrue("空回收站 emptyTrash 应成功", VaultManager.emptyTrash())
            assertNotNull("活动条目仍在", itemOf("v:" + keepId))
        } finally { outDir.deleteRecursively() }
    }

    @Test fun expiredPurgeOutcomeClearsRegistrationAndUnlockDoesNotRevive() {
        createVault()
        val outDir = newTempDir("batch480out")
        try {
            val keepBytes = sampleBytes("KEEP480X", 1300)
            val oldBytes = sampleBytes("OLD480X", 1400)
            val keepId = importRootFile("keepx480.txt", keepBytes)
            val oldId = importRootFile("old480.txt", oldBytes)
            register("v:" + keepId, "keepx480.txt", 1L)
            register("v:" + oldId, "old480.txt", 8L)
            assertTrue("过期项封面应设置成功", MediaLibrary.setCustomCover("v:" + oldId, pngBytes()))
            assertTrue("过期项进回收站应成功", VaultManager.delete(oldId))
            val trashNode = VaultManager.trashItems().single { it.id == oldId }
            val futureMs = trashNode.trashedAt + VaultTrash.RETENTION_MS + 1000L
            // 走生产过期入口 purgeExpiredTrashOutcome（回收站菜单与解锁自动清理同源 purgeSubtreeLocked）
            val outcome = VaultManager.purgeExpiredTrashOutcome(futureMs)
            assertEquals("过期清理应恰清一项", 1, outcome.first)
            assertEquals("过期名单应含被删子树", setOf(oldId), outcome.second.toSet())
            assertCleared("过期清理后", "v:" + oldId)
            assertNotNull("保留条目仍在", itemOf("v:" + keepId))
            assertExportSha("keep-after-expired", keepId, keepBytes, outDir)
            VaultManager.lock()
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            assertCleared("过期清理后重解锁仍清", "v:" + oldId)
            assertNotNull("重解锁后保留条目仍在", itemOf("v:" + keepId))
            assertExportSha("keep-after-relock", keepId, keepBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun trashWithoutPurgeKeepsRegistrationRestoreIntact() {
        createVault()
        val outDir = newTempDir("batch480out")
        try {
            val bytes = sampleBytes("RESTORE480", 1800)
            val id = importRootFile("restore480.txt", bytes)
            val key = "v:" + id
            register(key, "restore480.txt", 21L)
            assertTrue("自定义封面应设置成功", MediaLibrary.setCustomCover(key, pngBytes()))
            val coverBefore = MediaLibrary.customCoverFile(key)
            assertNotNull("封面前应在", coverBefore)
            assertTrue("删除进回收站应成功", VaultManager.delete(id))
            assertNotNull("进回收站登记保留（防误删）", itemOf(key))
            assertEquals("进回收站进度保留", 21L, MediaLibrary.getProgress(key)?.value)
            assertNotNull("进回收站封面文件保留", MediaLibrary.customCoverFile(key))
            assertTrue("恢复应成功", VaultManager.restoreFromTrash(id))
            assertNotNull("恢复后登记完好", itemOf(key))
            assertEquals("恢复后进度完好", 21L, MediaLibrary.getProgress(key)?.value)
            assertNotNull("恢复后封面完好", MediaLibrary.customCoverFile(key))
            assertExportSha("restored-480", id, bytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedGuardsRejectPurgeAndKeepRegistrations() {
        createVault()
        val outDir = newTempDir("batch480out")
        try {
            val bytes = sampleBytes("LOCKED480", 1700)
            val keepBytes = sampleBytes("LKEEP480", 1650)
            val id = importRootFile("locked480.txt", bytes)
            val keepId = importRootFile("lkeep480.txt", keepBytes)
            val key = "v:" + id
            register(key, "locked480.txt", 13L)
            register("v:" + keepId, "lkeep480.txt", 14L)
            assertTrue("封面应设置成功", MediaLibrary.setCustomCover(key, pngBytes()))
            assertTrue("删除进回收站应成功", VaultManager.delete(id))
            VaultManager.lock()
            assertFalse("锁定态未解锁", VaultManager.unlocked.value)
            // 生产语义（第472/474批已锁）：锁定态 index 为空，purge/emptyTrash/过期 outcome 全拒且名单空
            assertFalse("锁定态彻底删除应被拒", VaultManager.purgeTrashItem(id))
            assertFalse("锁定态 emptyTrash 应被拒", VaultManager.emptyTrash())
            val emptyOutcome = VaultManager.emptyTrashOutcome()
            assertEquals("锁定态 emptyTrashOutcome 名单应空", emptyList<String>(), emptyOutcome.second)
            val expired = VaultManager.purgeExpiredTrashOutcome(System.currentTimeMillis() + VaultTrash.RETENTION_MS + 1000L)
            assertEquals("锁定态过期清理应为 0", 0, expired.first)
            assertEquals("锁定态过期名单应空", emptyList<String>(), expired.second)
            // 登记不被误删（与生产语义一致：拒删即不通知清理）
            assertNotNull("锁定态登记保留", itemOf(key))
            assertEquals("锁定态进度保留", 13L, MediaLibrary.getProgress(key)?.value)
            assertNotNull("锁定态封面文件保留", MediaLibrary.customCoverFile(key))
            assertTrue("锁定态 blob 保留", File(blobsDir(), id + ".bin").exists())
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            assertNotNull("解锁后登记仍在", itemOf(key))
            assertEquals("解锁后进度仍在", 13L, MediaLibrary.getProgress(key)?.value)
            assertTrue("解锁后仍可恢复", VaultManager.restoreFromTrash(id))
            assertExportSha("locked480-restored", id, bytes, outDir)
            assertExportSha("lkeep480", keepId, keepBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }
}
