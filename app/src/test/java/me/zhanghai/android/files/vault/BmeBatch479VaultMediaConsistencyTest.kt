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

/** 第479批：保险箱媒体库登记一致性真实往返单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/createDirectory/ingest/rename/batchRename/
 *  move/delete/restoreFromTrash/purgeTrashItem/subtreeIds/changePasscode/
 *  lock/unlock/export 与媒体库 addToLibrary(单条与批量)/setProgress/getProgress/
 *  setCustomCover/customCoverFile/createGroup/setGroupItems/purgeVaultKeys/
 *  renameDisplayName/flush。组合根三项注入按 AppInitializers 同口径（VaultCacheHooks
 *  处理器镜像组合根重命名回调：库内标题仍是旧文件名时才跟随改名），VaultMetadataCiphers
 *  解锁/上锁回调一并按组合根口径接线。样本字节导入前留存内存，导出逐文件 SHA-256
 *  对账；定位新节点只用导入前后 id 差集。
 *  本批真 bug（已修生产）：保险箱节点单条/批量重命名此前不联动媒体库登记，
 *  节点改名后库内标题与进度标题长期停留在旧名（仅回收站恢复路径在界面层同步）。
 *  修法沿 VaultCacheHooks 组合根回调口径：VaultManager 改名落盘成功后通知组合根，
 *  组合根在登记标题仍等于旧文件名时调 renameDisplayName 跟随新名；自定义显示名
 *  不覆盖、未登记不建条目、失败回滚不通知。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch479VaultMediaConsistencyTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val oldPass = "479-old-passcode"
    private val newPass = "479-new-passcode"

    private fun vaultDir(): File = File(context.filesDir, "vault")
    private fun libraryFile(): File = File(context.filesDir, "library.json")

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
                if (MediaLibrary.titleOf(key) == oldName) {
                    MediaLibrary.renameDisplayName(key, newName)
                }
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
        val ints = intArrayOf(137, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68, 82, 0, 0, 0, 2, 0, 0, 0, 2, 8, 6, 0, 0, 0, 114, 182, 13, 36, 0, 0, 0, 17, 73, 68, 65, 84, 120, 156, 99, 248, 207, 192, 240, 31, 4, 33, 196, 127, 0, 62, 209, 8, 248, 159, 173, 33, 252, 0, 0, 0, 0, 73, 69, 78, 68, 174, 66, 96, 130)
        return ints.map { it.toByte() }.toByteArray()
    }

    private fun zipBytes(): ByteArray {
        val baos = ByteArrayOutputStream()
        val zip = ZipOutputStream(baos)
        zip.putNextEntry(ZipEntry("page1.jpg"))
        zip.write(pngBytes())
        zip.closeEntry()
        zip.putNextEntry(ZipEntry("page2.jpg"))
        zip.write(sampleBytes("PAGE479-2", 300))
        zip.closeEntry()
        zip.close()
        return baos.toByteArray()
    }

    private fun newTempDir(tag: String): File =
        File.createTempFile(tag, "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }

    private fun createVault() {
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功 unlocked=" + VaultManager.unlocked.value.toString(), VaultManager.createVault(oldPass))
        assertTrue("建箱后应解锁", VaultManager.unlocked.value)
    }

    private fun srcRoot(): File = File.createTempFile("batch479src", ".tmp").parentFile

    private fun importRootFile(name: String, bytes: ByteArray): String {
        val src = File(srcRoot(), name)
        src.writeBytes(bytes)
        assertArrayEquals("导入前基线-" + name, bytes, src.readBytes())
        val beforeIds = VaultManager.listAllNodes().map { it.id }.toSet()
        try {
            val res = VaultManager.ingest(listOf(src))
            assertTrue("导入应成功 name=" + name + " failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported == 1)
            assertFalse("导入后源应已被移动删除", src.exists())
        } finally { src.delete() }
        val diff = VaultManager.listAllNodes().filter { it.id !in beforeIds }
        assertEquals("差集应恰一个新根节点 name=" + name + " diff=" + diff.map { it.name }.toString(), 1, diff.size)
        return diff[0].id
    }

    private fun createFolder(parentId: String?, name: String): String {
        val before = VaultManager.listAllNodes().map { it.id }.toSet()
        assertTrue("建文件夹应成功 name=" + name, VaultManager.createDirectory(parentId, name))
        val created = VaultManager.listAllNodes().filter { it.isDirectory && it.parentId == parentId && it.id !in before }
        assertEquals("新建文件夹应恰一个 name=" + name + " created=" + created.map { it.name }.toString(), 1, created.size)
        return created[0].id
    }

    private fun itemOf(type: String, key: String) =
        MediaLibrary.libraryItems(type, MediaLibrary.SCOPE_VAULT).firstOrNull { it.key == key }

    private fun assertExportSha(label: String, nodeId: String, expected: ByteArray, outDir: File) {
        val exported = VaultManager.export(nodeId, outDir)
        assertNotNull("导出应成功 label=" + label + " failure=" + VaultManager.consumeLastExportFailure(), exported)
        assertEquals(label + " Sha 对账", sha256Hex(expected), sha256Hex(exported!!.readBytes()))
        assertArrayEquals(label + " 字节对账", expected, exported.readBytes())
    }

    @Test fun fourTypesLifecycleRenameMoveTrashRestorePurge() {
        createVault()
        val folderId = createFolder(null, "folder479")
        val videoBytes = sampleBytes("V479-VIDEO", 1200)
        val novelBytes = sampleBytes("N479-NOVEL", 1100)
        val mangaBytes = zipBytes()
        val pdfBytes = sampleBytes("P479-PDF", 1000)
        val videoId = importRootFile("video479.mp4", videoBytes)
        val novelId = importRootFile("novel479.txt", novelBytes)
        val mangaId = importRootFile("manga479.zip", mangaBytes)
        val pdfId = importRootFile("paper479.pdf", pdfBytes)

        val videoKey = "v:" + videoId
        val novelKey = "v:" + novelId
        val mangaKey = "v:" + mangaId
        val pdfKey = "v:" + pdfId

        assertTrue("视频登记应成功", MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, videoKey, "video479.mp4"))
        assertTrue("小说登记应成功", MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, novelKey, "novel479.txt"))
        assertTrue("漫画登记应成功", MediaLibrary.addToLibrary(MediaLibrary.TYPE_MANGA, mangaKey, "manga479.zip"))
        assertTrue("PDF登记应成功", MediaLibrary.addToLibrary(MediaLibrary.TYPE_PDF, pdfKey, "paper479.pdf"))
        MediaLibrary.setProgress(videoKey, MediaLibrary.TYPE_VIDEO, "video479.mp4", 42000L, null, 180000L)
        MediaLibrary.setProgress(novelKey, MediaLibrary.TYPE_NOVEL, "novel479.txt", 7L, "ch7", 30L)
        MediaLibrary.setProgress(mangaKey, MediaLibrary.TYPE_MANGA, "manga479.zip", 3L, null, 12L)
        MediaLibrary.setProgress(pdfKey, MediaLibrary.TYPE_PDF, "paper479.pdf", 5L, null, 20L)

        val group = MediaLibrary.createGroup(MediaLibrary.TYPE_VIDEO, "videos479", MediaLibrary.SCOPE_VAULT)
        assertNotNull("保险箱视频分组应创建成功", group)
        assertTrue("视频加入分组应成功", MediaLibrary.setGroupItems(group!!.id, listOf(Pair(videoKey, "video479.mp4"))))
        assertEquals("分组应恰含视频一条", listOf(videoKey), MediaLibrary.groupItems(group.id).map { it.key })

        assertTrue("漫画自定义封面应设置成功", MediaLibrary.setCustomCover(mangaKey, pngBytes()))
        val coverFile = MediaLibrary.customCoverFile(mangaKey)
        assertNotNull("自定义封面文件应存在", coverFile)
        assertTrue("封面文件应为加密文件", coverFile!!.exists())
        val coverOnDisk = coverFile.readBytes()
        assertFalse("保险箱封面落盘不应是明文 PNG 字节", coverOnDisk.contentEquals(pngBytes()))
        assertEquals("封面条目应记录自定义封面", MediaLibrary.coverFileName(mangaKey), itemOf(MediaLibrary.TYPE_MANGA, mangaKey)?.customCover)

        assertEquals("视频条目标题应登记", "video479.mp4", itemOf(MediaLibrary.TYPE_VIDEO, videoKey)?.title)
        assertEquals("视频进度应登记", 42000L, MediaLibrary.getProgress(videoKey)?.value)
        assertEquals("小说进度应登记", 7L, MediaLibrary.getProgress(novelKey)?.value)
        assertEquals("漫画进度应登记", 3L, MediaLibrary.getProgress(mangaKey)?.value)
        assertEquals("PDF进度应登记", 5L, MediaLibrary.getProgress(pdfKey)?.value)

        val outDir = newTempDir("batch479out")
        try {
            val ren = VaultManager.rename(videoId, "clip479.mp4")
            assertEquals("视频改名状态应为已重命名", VaultRenameStatus.RENAMED, ren.status)
            assertEquals("视频改名最终名", "clip479.mp4", ren.finalName)
            assertEquals("改名后媒体库标题应跟随新名", "clip479.mp4", itemOf(MediaLibrary.TYPE_VIDEO, videoKey)?.title)
            assertEquals("改名后进度标题应跟随新名", "clip479.mp4", MediaLibrary.getProgress(videoKey)?.title)
            assertEquals("改名后分组内标题应跟随新名", "clip479.mp4", MediaLibrary.groupItems(group.id).firstOrNull { it.key == videoKey }?.title)
            assertEquals("改名后视频进度值不应变", 42000L, MediaLibrary.getProgress(videoKey)?.value)
            assertExportSha("video-renamed", videoId, videoBytes, outDir)

            assertTrue("设置小说自定义显示名应成功", MediaLibrary.renameDisplayName(novelKey, "我的小说479"))
            val renNovel = VaultManager.rename(novelId, "story479.txt")
            assertEquals("小说节点改名应成功", VaultRenameStatus.RENAMED, renNovel.status)
            assertEquals("自定义显示名不应被节点改名覆盖", "我的小说479", itemOf(MediaLibrary.TYPE_NOVEL, novelKey)?.title)
            assertEquals("自定义显示名进度标题不应被覆盖", "我的小说479", MediaLibrary.getProgress(novelKey)?.title)

            assertTrue("漫画移入文件夹应成功", VaultManager.move(mangaId, folderId))
            assertEquals("移动后漫画登记应仍在", "manga479.zip", itemOf(MediaLibrary.TYPE_MANGA, mangaKey)?.title)
            assertEquals("移动后漫画进度不应变", 3L, MediaLibrary.getProgress(mangaKey)?.value)
            assertExportSha("manga-moved", mangaId, mangaBytes, outDir)

            assertTrue("PDF 移入回收站应成功", VaultManager.delete(pdfId))
            assertNotNull("删除进回收站后登记应保留可恢复", itemOf(MediaLibrary.TYPE_PDF, pdfKey))
            assertEquals("回收站中进度应保留", 5L, MediaLibrary.getProgress(pdfKey)?.value)
            assertTrue("PDF 恢复应成功", VaultManager.restoreFromTrash(pdfId))
            assertNotNull("恢复后登记应仍在", itemOf(MediaLibrary.TYPE_PDF, pdfKey))
            assertExportSha("pdf-restored", pdfId, pdfBytes, outDir)

            val changed = VaultManager.batchRename(listOf(novelId, pdfId), VaultBatchRename.Rule(prefix = "B479-"))
            assertEquals("批量改名应恰改两条", 2, changed)
            assertEquals("批量改名后自定义标题仍不覆盖", "我的小说479", itemOf(MediaLibrary.TYPE_NOVEL, novelKey)?.title)
            assertEquals("批量改名后派生标题应跟随", "B479-paper479.pdf", itemOf(MediaLibrary.TYPE_PDF, pdfKey)?.title)
            assertEquals("批量改名后 PDF 进度标题应跟随", "B479-paper479.pdf", MediaLibrary.getProgress(pdfKey)?.title)
            assertEquals("批量改名后小说进度值不应变", 7L, MediaLibrary.getProgress(novelKey)?.value)

            assertEquals("改暗码应成功", VaultChangePasscodeResult.SUCCESS, VaultManager.changePasscode(oldPass, newPass))
            VaultManager.lock()
            assertTrue("改密后以新暗码解锁应成功", VaultManager.unlock(newPass))
            assertEquals("重解锁后视频登记应完好", "clip479.mp4", itemOf(MediaLibrary.TYPE_VIDEO, videoKey)?.title)
            assertEquals("重解锁后视频进度应完好", 42000L, MediaLibrary.getProgress(videoKey)?.value)
            assertEquals("重解锁后漫画进度应完好", 3L, MediaLibrary.getProgress(mangaKey)?.value)
            assertEquals("重解锁后 PDF 进度应完好", 5L, MediaLibrary.getProgress(pdfKey)?.value)
            assertEquals("重解锁后自定义标题应完好", "我的小说479", itemOf(MediaLibrary.TYPE_NOVEL, novelKey)?.title)
            assertExportSha("video-reopen", videoId, videoBytes, outDir)
            assertExportSha("manga-reopen", mangaId, mangaBytes, outDir)

            assertTrue("漫画移入回收站应成功", VaultManager.delete(mangaId))
            val subtree = VaultManager.subtreeIds(mangaId)
            assertEquals("漫画子树应只含自身", setOf(mangaId), subtree)
            val purgedBefore = VaultManager.purgeTrashItem(mangaId)
            assertTrue("漫画彻底删除应成功", purgedBefore)
            val purgeCount = MediaLibrary.purgeVaultKeys(subtree)
            assertEquals("彻底删除应清理恰一条媒体库登记", 1, purgeCount)
            assertNull("彻底删除后登记不应残留孤儿", itemOf(MediaLibrary.TYPE_MANGA, mangaKey))
            assertNull("彻底删除后进度不应残留", MediaLibrary.getProgress(mangaKey))
            assertNull("彻底删除后自定义封面记录不应残留", MediaLibrary.customCoverFile(mangaKey))
            assertFalse("彻底删除后封面文件应已删除", File(MediaLibrary.coversDir()!!, MediaLibrary.coverFileName(mangaKey)).exists())
            assertNull("节点应已不存在", VaultManager.findNode(mangaId))
            assertEquals("其余三类登记不应受牵连", 1, MediaLibrary.libraryItems(MediaLibrary.TYPE_VIDEO, MediaLibrary.SCOPE_VAULT).size)
            assertEquals("小说登记应仍恰一条无重复", 1, MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).size)
            assertEquals("PDF 登记应仍恰一条无重复", 1, MediaLibrary.libraryItems(MediaLibrary.TYPE_PDF, MediaLibrary.SCOPE_VAULT).size)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedBatchRegistrationPlaceholderThenUnlockBackfill() {
        createVault()
        val aBytes = sampleBytes("L479-A", 800)
        val bBytes = sampleBytes("L479-B", 800)
        val aId = importRootFile("lockalpha479.txt", aBytes)
        val bId = importRootFile("lockbeta479.txt", bBytes)
        val keyA = "v:" + aId
        val keyB = "v:" + bId

        VaultManager.lock()
        val res = MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, listOf(Pair(keyA, "lockalpha479.txt"), Pair(keyB, "lockbeta479.txt")))
        assertEquals("锁定批量登记应新增两条", 2, res.added)
        assertEquals("锁定批量登记不应有已存在", 0, res.alreadyPresent)
        assertTrue("落盘应可排空", MediaLibrary.flush(5000L))
        val onDiskLocked = libraryFile().readText(Charsets.UTF_8)
        assertFalse("锁定登记落盘不应含明文标题 alpha", onDiskLocked.contains("lockalpha479"))
        assertFalse("锁定登记落盘不应含明文标题 beta", onDiskLocked.contains("lockbeta479"))
        assertEquals("锁定内存标题应为占位", "保险箱文件", itemOf(MediaLibrary.TYPE_NOVEL, keyA)?.title)
        assertEquals("锁定 displayTitle 应为占位", "保险箱文件", MediaLibrary.displayTitle(keyA, "fallback479"))

        assertTrue("解锁应成功", VaultManager.unlock(oldPass))
        assertEquals("解锁后标题应回填 alpha", "lockalpha479.txt", itemOf(MediaLibrary.TYPE_NOVEL, keyA)?.title)
        assertEquals("解锁后标题应回填 beta", "lockbeta479.txt", itemOf(MediaLibrary.TYPE_NOVEL, keyB)?.title)
        assertEquals("解锁后 displayTitle 应为真名", "lockalpha479.txt", MediaLibrary.displayTitle(keyA, "fallback479"))
        assertTrue("回填后落盘应可排空", MediaLibrary.flush(5000L))
        val onDiskUnlocked = libraryFile().readText(Charsets.UTF_8)
        assertFalse("v2 落盘不应回写明文标题 alpha", onDiskUnlocked.contains("lockalpha479"))
        assertTrue("v2 落盘应含 titleEnc 密文字段", onDiskUnlocked.contains("titleEnc"))

        VaultManager.lock()
        assertTrue("二次落盘应可排空", MediaLibrary.flush(5000L))
        val onDiskRelocked = libraryFile().readText(Charsets.UTF_8)
        assertFalse("重锁定落盘不应含明文标题", onDiskRelocked.contains("lockalpha479"))
        assertFalse("重锁定落盘不应含明文标题 beta", onDiskRelocked.contains("lockbeta479"))
        runCatching { MediaLibrary.init(context) }
        assertEquals("重 init 锁定态标题应为占位", "保险箱文件", MediaLibrary.displayTitle(keyA, "fallback479"))
        assertTrue("再次解锁应成功", VaultManager.unlock(oldPass))
        assertEquals("再次解锁后标题应回填", "lockalpha479.txt", itemOf(MediaLibrary.TYPE_NOVEL, keyA)?.title)
        assertEquals("再次解锁后 beta 应回填", "lockbeta479.txt", itemOf(MediaLibrary.TYPE_NOVEL, keyB)?.title)
        val dupCheck = MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, listOf(Pair(keyA, "lockalpha479.txt"), Pair(keyA, "lockalpha479.txt")))
        assertEquals("重复批量登记不应新增重复条目", 0, dupCheck.added)
        assertEquals("重复批量登记应识别已存在一条", 1, dupCheck.alreadyPresent)
        assertEquals("同 key 登记应仍只有一条", 1, MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).count { it.key == keyA })
    }

    @Test fun sameNameFilesIndependentRegistrations() {
        createVault()
        val bytes1 = sampleBytes("D479-ONE", 900)
        val bytes2 = sampleBytes("D479-TWO", 900)
        val firstId = importRootFile("dup479.txt", bytes1)
        val secondId = importRootFile("dup479.txt", bytes2)
        assertFalse("两节点 id 应互不相同", firstId == secondId)
        val secondNodeName = VaultManager.findNode(secondId)?.name
        assertNotNull("第二节点应可达", secondNodeName)
        val key1 = "v:" + firstId
        val key2 = "v:" + secondId
        assertTrue("第一份登记应成功", MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, key1, "dup479.txt"))
        assertTrue("第二份登记应成功", MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, key2, secondNodeName!!))
        MediaLibrary.setProgress(key1, MediaLibrary.TYPE_NOVEL, "dup479.txt", 11L, null, 100L)
        MediaLibrary.setProgress(key2, MediaLibrary.TYPE_NOVEL, secondNodeName, 99L, null, 100L)

        val ren = VaultManager.rename(firstId, "first479.txt")
        assertEquals("第一份改名应成功", VaultRenameStatus.RENAMED, ren.status)
        assertEquals("第一份标题应跟随新名", "first479.txt", itemOf(MediaLibrary.TYPE_NOVEL, key1)?.title)
        assertEquals("第二份标题不应被牵连", secondNodeName, itemOf(MediaLibrary.TYPE_NOVEL, key2)?.title)
        assertEquals("第一份进度值不应被串扰", 11L, MediaLibrary.getProgress(key1)?.value)
        assertEquals("第二份进度值不应被串扰", 99L, MediaLibrary.getProgress(key2)?.value)

        MediaLibrary.setProgress(key2, MediaLibrary.TYPE_NOVEL, secondNodeName, 55L, null, 100L)
        assertEquals("单独改第二份进度后第二份应更新", 55L, MediaLibrary.getProgress(key2)?.value)
        assertEquals("单独改第二份进度不牵连第一份", 11L, MediaLibrary.getProgress(key1)?.value)

        assertTrue("第一份设封面应成功", MediaLibrary.setCustomCover(key1, pngBytes()))
        assertNotNull("第一份封面应存在", MediaLibrary.customCoverFile(key1))
        assertNull("第二份不应有第一份的封面", MediaLibrary.customCoverFile(key2))
        assertNull("第二份条目封面字段应为空", itemOf(MediaLibrary.TYPE_NOVEL, key2)?.customCover)

        val outDir = newTempDir("batch479dup")
        try {
            assertExportSha("first", firstId, bytes1, outDir)
            assertExportSha("second", secondId, bytes2, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun renameSyncGuardsUnregisteredAndConflictNumbering() {
        createVault()
        val xBytes = sampleBytes("X479", 700)
        val yBytes = sampleBytes("Y479", 700)
        val xId = importRootFile("guardx479.txt", xBytes)
        val yId = importRootFile("guardy479.txt", yBytes)
        val zBytes = sampleBytes("Z479", 700)
        val zId = importRootFile("guardz479.txt", zBytes)

        val renZ = VaultManager.rename(zId, "guardz-renamed479.txt")
        assertEquals("未登记节点改名应成功", VaultRenameStatus.RENAMED, renZ.status)
        assertEquals("未登记节点改名不应新建媒体库条目", 0, MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).size)

        val keyX = "v:" + xId
        val keyY = "v:" + yId
        assertTrue("X 登记应成功", MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, keyX, "guardx479.txt"))
        assertTrue("Y 登记应成功", MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, keyY, "guardy479.txt"))
        val conflict = VaultManager.rename(yId, "guardx479.txt")
        assertEquals("冲突改名应自动编号重命名", VaultRenameStatus.RENAMED, conflict.status)
        assertFalse("自动编号最终名应不同于请求名", conflict.finalName == "guardx479.txt")
        assertEquals("节点名应为自动编号名", conflict.finalName, VaultManager.findNode(yId)?.name)
        assertEquals("媒体库标题应跟随自动编号最终名", conflict.finalName, itemOf(MediaLibrary.TYPE_NOVEL, keyY)?.title)
        assertEquals("被撞名 X 标题不应受影响", "guardx479.txt", itemOf(MediaLibrary.TYPE_NOVEL, keyX)?.title)

        val outDir = newTempDir("batch479guard")
        try {
            assertExportSha("x", xId, xBytes, outDir)
            assertExportSha("y", yId, yBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }
}