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

/** 第474批：保险箱文件夹子树删除、恢复、彻底删除与清空回收站真实往返单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/createDirectory/ingest/move/delete/restoreFromTrash/
 *  purgeTrashItem/emptyTrash/emptyTrashOutcome/lock/unlock/export，样本在临时目录真实落盘。
 *  通读的既有语义：
 *  - delete 只把被删顶层节点（文件夹自身）的 parentId 改到回收站根并记 trashedAt，
 *    子孙 parentId 与 blob 均不改；trashItems/trashCount 只列顶层项，
 *    findNode/listAllNodes/children/MediaScanner 均按祖先链排除回收站子树。
 *  - restoreFromTrash 只接受回收站顶层项：子节点随父自动回来（parentId 从未变过）；
 *    原父目录缺失或在回收站时落根目录；同名按自动编号避让活动同级节点，不覆盖已有节点。
 *  - purgeTrashItem 只接受回收站顶层项，删整棵子树索引并逐个删非目录 blob；
 *    界面随后以 subtreeIds 名单调 MediaLibrary.purgeVaultKeys 清媒体库条目。
 *  - emptyTrashOutcome 只把成功项子树 id（按原始父子关系遍历收集）进清理名单。
 *  本批发现并修复的真 bug：subtreeIds 原走 children()（排除回收站节点），
 *  对回收站内文件夹只返回自身，界面彻底删除后按该名单清理会漏掉子文件媒体条目；
 *  已改按原始父子关系遍历（与 emptyTrashOutcome 同口径）。
 *  组合根三项注入与第472批同口径；ingest 为移动语义删源，字节导入前留存内存。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch474VaultFolderTrashRoundTripTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val pass = "474-folder-pass"
    private val wrongPass = "474-folder-WRONG"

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

    /** 导入单个根级文件并返回节点 id；字节先在内存留存，源被移动删除后以内存基线对账。 */
    private fun importRootFile(name: String, bytes: ByteArray): String {
        val srcDir = File.createTempFile("batch474src", ".tmp").parentFile
        val src = File(srcDir, name)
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

    private data class TreeIds(
        val root: String, val a: String, val inner: String, val b: String, val deep: String, val c: String
    ) {
        fun files(): List<String> = listOf(a, b, c)
        fun all(): List<String> = listOf(root, a, inner, b, deep, c)
    }

    /** 本地建真实目录树后整棵 ingest：F474(+a.txt, inner474(b.txt, deep474/c.txt))，字节导入前已留存。 */
    private fun importTree(bytesA: ByteArray, bytesB: ByteArray, bytesC: ByteArray): TreeIds {
        val base = newTempDir("batch474tree")
        val rootDir = File(base, "F474")
        val innerDir = File(rootDir, "inner474")
        val deepDir = File(innerDir, "deep474")
        deepDir.mkdirs()
        File(rootDir, "a474.txt").writeBytes(bytesA)
        File(innerDir, "b474.txt").writeBytes(bytesB)
        File(deepDir, "c474.txt").writeBytes(bytesC)
        assertArrayEquals("导入前基线-a", bytesA, File(rootDir, "a474.txt").readBytes())
        assertArrayEquals("导入前基线-b", bytesB, File(innerDir, "b474.txt").readBytes())
        assertArrayEquals("导入前基线-c", bytesC, File(deepDir, "c474.txt").readBytes())
        try {
            val res = VaultManager.ingest(listOf(rootDir))
            assertTrue("目录树导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported >= 1)
        } finally { base.deleteRecursively() }
        val active = VaultManager.listAllNodes()
        fun byName(name: String): VaultNode = active.single { it.name == name }
        val root = byName("F474")
        val a = byName("a474.txt")
        val inner = byName("inner474")
        val b = byName("b474.txt")
        val deep = byName("deep474")
        val c = byName("c474.txt")
        assertEquals("a 父应为整棵根文件夹", root.id, a.parentId)
        assertEquals("inner 父应为整棵根文件夹", root.id, inner.parentId)
        assertEquals("b 父应为 inner", inner.id, b.parentId)
        assertEquals("deep 父应为 inner", inner.id, deep.parentId)
        assertEquals("c 父应为 deep", deep.id, c.parentId)
        return TreeIds(root.id, a.id, inner.id, b.id, deep.id, c.id)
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

    private fun vaultNovelKeys(): List<String> =
        MediaScanner.scan(MediaLibrary.SCOPE_VAULT, MediaLibrary.TYPE_NOVEL).map { it.key }

    private fun addVaultNovel(ids: List<String>) {
        val pairs = ids.map { id -> ("v:" + id) to findActive(id).name }
        val added = MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, pairs)
        assertEquals("实际=added:" + added.toString(), ids.size, added.added)
    }

    @Test fun folderDeleteToTrashHidesSubtreeAndRestoreBringsChildrenBack() {
        createVault()
        val outDir = newTempDir("batch474out")
        try {
            val bytesA = sampleBytes("A474_MARKER", 4000)
            val bytesB = sampleBytes("B474_MARKER", 5000)
            val bytesC = sampleBytes("C474_MARKER", 6000)
            val keepBytes = sampleBytes("KEEP474_MARKER", 3000)
            val keepId = importRootFile("keep474.txt", keepBytes)
            val tree = importTree(bytesA, bytesB, bytesC)
            addVaultNovel(tree.files() + keepId)
            val scanBefore = vaultNovelKeys()
            for (id in tree.files() + keepId) assertTrue("删除前扫描应含 v:" + id + ", 实际=" + scanBefore.toString(), scanBefore.contains("v:" + id))

            assertTrue("删除文件夹应成功", VaultManager.delete(tree.root))

            // 核心语义：trashItems/trashCount 只列顶层（仅文件夹自身），子项不在列表但祖先链判在回收站
            assertEquals("回收站只应列文件夹顶层项, 实际=" + VaultManager.trashItems().map { it.id }.toString(), listOf(tree.root), VaultManager.trashItems().map { it.id })
            assertEquals("回收站计数只计顶层", 1, VaultManager.trashCount())
            for (id in tree.all()) {
                assertTrue("子树节点应判在回收站, id=" + id, VaultManager.isInTrash(id))
                assertEquals("子树节点 findNode 应为 null, id=" + id, null, VaultManager.findNode(id))
            }
            assertEquals("活动列表只剩保留文件", listOf(keepId), VaultManager.listAllNodes().map { it.id })
            assertTrue("文件夹子列表应为空（children 排除回收站）, 实际=" + VaultManager.listChildren(tree.root).map { it.name }.toString(), VaultManager.listChildren(tree.root).isEmpty())
            // subtreeIds 是界面彻底删除后清媒体库所用名单：回收站内文件夹必须返回整棵（含子项）
            assertEquals("回收站内文件夹 subtreeIds 应为整棵子树", tree.all().toSet(), VaultManager.subtreeIds(tree.root))
            for (id in tree.files()) assertTrue("进回收站后 blob 应保留, id=" + id, File(blobsDir(), id + ".bin").isFile)
            val scanAfter = vaultNovelKeys()
            for (id in tree.files()) assertFalse("删除后扫描不应含子树文件, id=" + id + " 实际=" + scanAfter.toString(), scanAfter.contains("v:" + id))
            assertTrue("删除后扫描应仍含保留文件", scanAfter.contains("v:" + keepId))

            // 子节点不能直接恢复（非回收站顶层项），重复删除文件夹也被拒
            assertFalse("子树子文件直接恢复应被拒", VaultManager.restoreFromTrash(tree.b))
            assertFalse("重复删除回收站文件夹应被拒", VaultManager.delete(tree.root))
            assertEquals("被拒后回收站仍只含文件夹", listOf(tree.root), VaultManager.trashItems().map { it.id })

            assertTrue("恢复文件夹应成功", VaultManager.restoreFromTrash(tree.root))
            assertTrue("恢复后回收站应空", VaultManager.trashCount() == 0)
            for (id in tree.all()) assertFalse("恢复后不应在回收站, id=" + id, VaultManager.isInTrash(id))
            // 子结构完整随父回来：名字、父子关系不变
            assertEquals("恢复后文件夹名不变", "F474", findActive(tree.root).name)
            assertEquals("恢复后文件夹回根目录", null, findActive(tree.root).parentId)
            assertEquals("a 仍在文件夹下", tree.root, findActive(tree.a).parentId)
            assertEquals("inner 仍在文件夹下", tree.root, findActive(tree.inner).parentId)
            assertEquals("b 仍在 inner 下", tree.inner, findActive(tree.b).parentId)
            assertEquals("deep 仍在 inner 下", tree.inner, findActive(tree.deep).parentId)
            assertEquals("c 仍在 deep 下", tree.deep, findActive(tree.c).parentId)
            assertEquals("文件夹直属子项应为 a 与 inner", setOf("a474.txt", "inner474"), VaultManager.listChildren(tree.root).map { it.name }.toSet())
            assertExportEquals("root-a", tree.a, bytesA, outDir)
            assertExportEquals("root-b", tree.b, bytesB, outDir)
            assertExportEquals("root-c", tree.c, bytesC, outDir)
            assertExportEquals("root-keep", keepId, keepBytes, outDir)
            val scanRestored = vaultNovelKeys()
            for (id in tree.files()) assertTrue("恢复后扫描应重新含子树文件, id=" + id, scanRestored.contains("v:" + id))
        } finally { outDir.deleteRecursively() }
    }

    @Test fun restoreFallsBackToRootWhenOriginalParentInTrashOrPurged() {
        createVault()
        val outDir = newTempDir("batch474out")
        try {
            val xBytes = sampleBytes("X474_MARKER", 2500)
            val yBytes = sampleBytes("Y474_MARKER", 2500)
            // 场景一：原父在回收站时恢复落根目录
            assertTrue("建文件夹 P474 应成功", VaultManager.createDirectory(null, "P474"))
            val pId = VaultManager.listAllNodes().single { it.name == "P474" }.id
            val xId = importRootFile("x474.txt", xBytes)
            assertTrue("把 x 移入 P474 应成功", VaultManager.move(xId, pId))
            assertEquals("x 父应为 P474", pId, findActive(xId).parentId)
            assertTrue("删除 x 应成功", VaultManager.delete(xId))
            assertTrue("删除父文件夹 P474 应成功", VaultManager.delete(pId))
            assertTrue("原父在回收站时恢复 x 应成功", VaultManager.restoreFromTrash(xId))
            assertEquals("x 应落根目录", null, findActive(xId).parentId)
            assertEquals("x 名不变", "x474.txt", findActive(xId).name)
            assertExportEquals("fallback-x", xId, xBytes, outDir)
            assertTrue("恢复父文件夹 P474 应成功", VaultManager.restoreFromTrash(pId))
            assertEquals("P474 回根目录", null, findActive(pId).parentId)
            assertTrue("x 已先恢复到根，不应被 P474 恢复带走", VaultManager.listChildren(pId).isEmpty())

            // 场景二：原父已被彻底删除（不存在）时恢复同样落根目录
            assertTrue("建文件夹 Q474 应成功", VaultManager.createDirectory(null, "Q474"))
            val qId = VaultManager.listAllNodes().single { it.name == "Q474" }.id
            val yId = importRootFile("y474.txt", yBytes)
            assertTrue("把 y 移入 Q474 应成功", VaultManager.move(yId, qId))
            assertTrue("删除 y 应成功", VaultManager.delete(yId))
            assertTrue("删除父文件夹 Q474 应成功", VaultManager.delete(qId))
            assertTrue("彻底删除 Q474 应成功", VaultManager.purgeTrashItem(qId))
            assertTrue("y 仍应在回收站（其 parentId 已是回收站根，不随父删除）", VaultManager.isInTrash(yId))
            assertTrue("原父已删除时恢复 y 应成功", VaultManager.restoreFromTrash(yId))
            assertEquals("y 应落根目录", null, findActive(yId).parentId)
            assertEquals("y 名不变", "y474.txt", findActive(yId).name)
            assertExportEquals("fallback-y", yId, yBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun restoreNumberingAvoidsExistingFolderAndFileWithoutOverwrite() {
        createVault()
        val outDir = newTempDir("batch474out")
        try {
            val innerBytes = sampleBytes("INNER474_MARKER", 3500)
            // 文件夹同名冲突：先删文件夹，再在根新建同名空文件夹，恢复旧文件夹应自动编号且不覆盖新文件夹
            assertTrue("建文件夹 F474conf 应成功", VaultManager.createDirectory(null, "F474conf"))
            val oldFolderId = VaultManager.listAllNodes().single { it.name == "F474conf" }.id
            val innerId = importRootFile("inner474c.txt", innerBytes)
            assertTrue("把子文件移入旧文件夹应成功", VaultManager.move(innerId, oldFolderId))
            assertTrue("删除旧文件夹应成功", VaultManager.delete(oldFolderId))
            assertTrue("新建同名文件夹应成功", VaultManager.createDirectory(null, "F474conf"))
            val newFolderId = VaultManager.listAllNodes().single { it.name == "F474conf" && it.id != oldFolderId }.id
            assertTrue("恢复旧文件夹应成功", VaultManager.restoreFromTrash(oldFolderId))
            val restoredFolder = findActive(oldFolderId)
            assertEquals("恢复文件夹应自动编号避让新文件夹", "F474conf (1)", restoredFolder.name)
            assertEquals("新文件夹原名不受影响", "F474conf", findActive(newFolderId).name)
            assertTrue("新文件夹仍为空（旧文件夹子文件不串入）", VaultManager.listChildren(newFolderId).isEmpty())
            assertEquals("旧文件夹子文件应完整随回", listOf("inner474c.txt"), VaultManager.listChildren(oldFolderId).map { it.name })
            assertEquals("子文件父仍为旧文件夹", oldFolderId, findActive(innerId).parentId)
            assertExportEquals("conflict-inner", innerId, innerBytes, outDir)

            // 文件同名冲突：删文件后在根导入同名异内容文件，恢复旧文件应自动编号且内容对账各自独立
            val oldBytes = sampleBytes("OLDFILE474", 2200)
            val newBytes = sampleBytes("NEWFILE474", 2200)
            val oldFileId = importRootFile("same474.txt", oldBytes)
            assertTrue("删除旧同名文件应成功", VaultManager.delete(oldFileId))
            val newFileId = importRootFile("same474.txt", newBytes)
            assertTrue("恢复旧同名文件应成功", VaultManager.restoreFromTrash(oldFileId))
            assertEquals("恢复文件应自动编号", "same474 (1).txt", findActive(oldFileId).name)
            assertEquals("新文件原名不受影响", "same474.txt", findActive(newFileId).name)
            assertExportEquals("conflict-oldfile", oldFileId, oldBytes, outDir)
            assertExportEquals("conflict-newfile", newFileId, newBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun purgeFolderSubtreeDeletesAllBlobsAndMediaKeys() {
        createVault()
        val outDir = newTempDir("batch474out")
        try {
            val bytesA = sampleBytes("PA474_MARKER", 3500)
            val bytesB = sampleBytes("PB474_MARKER", 4500)
            val bytesC = sampleBytes("PC474_MARKER", 5500)
            val keepBytes = sampleBytes("PKEEP474", 3000)
            val keepId = importRootFile("keep474.txt", keepBytes)
            val tree = importTree(bytesA, bytesB, bytesC)
            addVaultNovel(tree.files() + keepId)

            // 活动文件夹与子树子文件都不能直接彻底删除
            assertFalse("活动文件夹彻底删除应被拒", VaultManager.purgeTrashItem(tree.root))
            assertTrue("被拒后文件夹仍在", VaultManager.findNode(tree.root) != null)
            assertTrue("删除文件夹应成功", VaultManager.delete(tree.root))
            assertFalse("回收站内子文件单独彻底删除应被拒（非顶层项）", VaultManager.purgeTrashItem(tree.a))

            // 与 VaultActivity 同口径：先取 subtreeIds 名单，彻底删除成功后再 purgeVaultKeys
            val subIds = VaultManager.subtreeIds(tree.root)
            assertEquals("待删名单应含整棵子树", tree.all().toSet(), subIds)
            assertTrue("彻底删除文件夹应成功", VaultManager.purgeTrashItem(tree.root))
            for (id in tree.files()) assertFalse("彻底删除后 blob 应不存在, id=" + id, File(blobsDir(), id + ".bin").exists())
            assertTrue("保留文件 blob 不受影响", File(blobsDir(), keepId + ".bin").isFile)
            assertEquals("彻底删除后回收站应空", 0, VaultManager.trashCount())
            assertEquals("彻底删除后活动列表只剩保留文件", listOf(keepId), VaultManager.listAllNodes().map { it.id })
            assertEquals("已删除文件夹 subtreeIds 应为空集", emptySet<String>(), VaultManager.subtreeIds(tree.root))
            val purgedKeys = MediaLibrary.purgeVaultKeys(subIds)
            assertEquals("实际=purgedKeys:" + purgedKeys.toString(), 3, purgedKeys)
            assertEquals("媒体库应只剩保留条目", listOf("v:" + keepId), MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).map { it.key })

            VaultManager.lock()
            assertFalse("锁定后应未解锁", VaultManager.unlocked.value)
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            assertEquals("重解锁后子树仍不存在", null, VaultManager.findNode(tree.root))
            for (id in tree.files()) assertEquals("重解锁后子文件仍不存在, id=" + id, null, VaultManager.findNode(id))
            assertFalse("重解锁后子 blob 仍不存在", File(blobsDir(), tree.b + ".bin").exists())
            assertExportEquals("purge-keep", keepId, keepBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun emptyTrashClearsFolderTreeAndSingleFileWithOutcomeList() {
        createVault()
        val outDir = newTempDir("batch474out")
        try {
            val bytesA = sampleBytes("EA474_MARKER", 3200)
            val bytesB = sampleBytes("EB474_MARKER", 4200)
            val bytesC = sampleBytes("EC474_MARKER", 5200)
            val singleBytes = sampleBytes("ESINGLE474", 2800)
            val keepBytes = sampleBytes("EKEEP474", 2600)
            val keepId = importRootFile("keep474.txt", keepBytes)
            val tree = importTree(bytesA, bytesB, bytesC)
            val singleId = importRootFile("single474.txt", singleBytes)
            addVaultNovel(tree.files() + singleId + keepId)
            assertTrue("删除文件夹应成功", VaultManager.delete(tree.root))
            assertTrue("删除单文件应成功", VaultManager.delete(singleId))
            assertEquals("回收站顶层应有文件夹与单文件两项", setOf(tree.root, singleId), VaultManager.trashItems().map { it.id }.toSet())
            assertEquals("回收站计数应为 2", 2, VaultManager.trashCount())
            val expectedCleanIds = (tree.all() + singleId).toSet()

            val outcome = VaultManager.emptyTrashOutcome()
            assertEquals("清空总数应为 2", 2, outcome.first.total)
            assertEquals("清空成功数应为 2", 2, outcome.first.succeeded)
            assertEquals("清空失败数应为 0", 0, outcome.first.failed)
            assertEquals("成功清理名单应含文件夹整棵与单文件", expectedCleanIds, outcome.second.toSet())
            val purgedKeys = MediaLibrary.purgeVaultKeys(outcome.second)
            assertEquals("实际=purgedKeys:" + purgedKeys.toString(), 4, purgedKeys)

            assertEquals("清空后回收站应空", 0, VaultManager.trashCount())
            assertTrue("清空后回收站列表应空", VaultManager.trashItems().isEmpty())
            for (id in tree.files() + singleId) assertFalse("清空后 blob 应不存在, id=" + id, File(blobsDir(), id + ".bin").exists())
            assertTrue("保留文件 blob 不受影响", File(blobsDir(), keepId + ".bin").isFile)
            assertEquals("清空后活动列表只剩保留文件", listOf(keepId), VaultManager.listAllNodes().map { it.id })
            assertEquals("清空后媒体库应只剩保留条目", listOf("v:" + keepId), MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).map { it.key })
            assertExportEquals("empty-keep", keepId, keepBytes, outDir)

            // 空回收站再清空：成功且名单为空，不崩
            assertTrue("空回收站 emptyTrash 应成功", VaultManager.emptyTrash())
            val emptyOutcome = VaultManager.emptyTrashOutcome()
            assertEquals("空清空总数应为 0", 0, emptyOutcome.first.total)
            assertTrue("空清空名单应为空", emptyOutcome.second.isEmpty())
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedAndWrongStateCallsRejectedWithoutDataLoss() {
        createVault()
        val outDir = newTempDir("batch474out")
        try {
            val bytesA = sampleBytes("LA474_MARKER", 3300)
            val bytesB = sampleBytes("LB474_MARKER", 4300)
            val bytesC = sampleBytes("LC474_MARKER", 5300)
            val keepBytes = sampleBytes("LKEEP474", 2700)
            val keepId = importRootFile("keep474.txt", keepBytes)
            val tree = importTree(bytesA, bytesB, bytesC)
            assertTrue("删除文件夹应成功", VaultManager.delete(tree.root))
            val missing = "nonexistent-474-id"

            // 错误状态调用：全部返回 false 且不改变现状
            assertFalse("重复删除回收站文件夹应被拒", VaultManager.delete(tree.root))
            assertFalse("删除回收站内子文件应被拒", VaultManager.delete(tree.a))
            assertFalse("恢复已恢复的活动文件应被拒", VaultManager.restoreFromTrash(keepId))
            assertFalse("恢复子树子文件应被拒", VaultManager.restoreFromTrash(tree.c))
            assertFalse("彻底删除活动文件应被拒", VaultManager.purgeTrashItem(keepId))
            assertFalse("彻底删除子树子文件应被拒", VaultManager.purgeTrashItem(tree.b))
            assertFalse("不存在 id 删除应被拒", VaultManager.delete(missing))
            assertFalse("不存在 id 恢复应被拒", VaultManager.restoreFromTrash(missing))
            assertFalse("不存在 id 彻底删除应被拒", VaultManager.purgeTrashItem(missing))
            assertEquals("错误调用后活动列表只应剩保留文件", listOf(keepId), VaultManager.listAllNodes().map { it.id })
            assertEquals("错误调用后回收站仍只含文件夹", listOf(tree.root), VaultManager.trashItems().map { it.id })

            // 锁定态：全部入口被拒，盘上 blob 与回收站项原样保留
            for (id in tree.files()) assertTrue("锁定前子树 blob 应存在, id=" + id, File(blobsDir(), id + ".bin").isFile)
            VaultManager.lock()
            assertFalse("锁定后应未解锁", VaultManager.unlocked.value)
            assertFalse("锁定态删除应被拒", VaultManager.delete(keepId))
            assertFalse("锁定态恢复应被拒", VaultManager.restoreFromTrash(tree.root))
            assertFalse("锁定态彻底删除应被拒", VaultManager.purgeTrashItem(tree.root))
            assertFalse("锁定态 emptyTrash 应被拒", VaultManager.emptyTrash())
            val lockedOutcome = VaultManager.emptyTrashOutcome()
            assertEquals("锁定态清空总数应为 0", 0, lockedOutcome.first.total)
            assertEquals("锁定态清空成功数应为 0", 0, lockedOutcome.first.succeeded)
            assertTrue("锁定态清理名单应为空", lockedOutcome.second.isEmpty())
            assertTrue("锁定态回收站列表应为空（无索引）", VaultManager.trashItems().isEmpty())
            assertEquals("锁定态活动列表应为空（无索引）", 0, VaultManager.listAllNodes().size)
            for (id in tree.files()) assertTrue("锁定被拒后子树 blob 仍在盘, id=" + id, File(blobsDir(), id + ".bin").isFile)

            // 错误暗码后仍锁定、入口仍被拒；正确解锁后数据完好
            assertFalse("错误暗码不得解锁", VaultManager.unlock(wrongPass))
            assertEquals("实际=lastUnlockError:" + VaultManager.lastUnlockError.toString(), VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
            assertFalse("错误暗码后恢复仍应被拒", VaultManager.restoreFromTrash(tree.root))
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            assertEquals("重解锁后回收站仍只含文件夹", listOf(tree.root), VaultManager.trashItems().map { it.id })
            assertTrue("重解锁后可恢复文件夹", VaultManager.restoreFromTrash(tree.root))
            assertExportEquals("locked-a", tree.a, bytesA, outDir)
            assertExportEquals("locked-b", tree.b, bytesB, outDir)
            assertExportEquals("locked-c", tree.c, bytesC, outDir)
            assertExportEquals("locked-keep", keepId, keepBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }
}
