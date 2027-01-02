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

/** 第477批：保险箱导出文件夹子树到外部目录真实文件往返单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/createDirectory/ingest/export/exportMany/
 *  delete/restoreFromTrash/lock/unlock，导出目标在临时目录真实落盘、逐文件
 *  SHA-256 对账字节基线（导入前留存内存，因 ingest 移动语义会删源文件）。
 *  通读确认的既有语义（本批另见下方真 bug 修复）：
 *  - export 文件夹递归 idx.children（活动节点）建同名目录树并逐文件解密写盘，空文件夹
 *    恒建空目录；单文件与文件夹目标经 uniqueFile 自动编号，永不覆盖目标已有文件；
 *    界面批量导出前有 VaultExportCheck 预检加确认文案明确写同名自动编号不覆盖；
 *  - 导出名经 VaultBatchOps.sanitizeExportName：分隔符与控制字符替换为下划线、
 *    空名/点/点点回退 exported，File(dir, name) 拼接无穿越面；
 *  - 回收站节点 export 恒 null；锁定态 index 为 null 恒 null、exportMany 逐项记跳过；
 *    写盘失败删半成品、文件夹失败删整棵本次新建树并记 lastExportFailure，界面明确上报。
 *  本批发现并修复的真 bug：export 对目标目录无任何限制，目标在保险箱存储区内时
 *  明文会写进密文存储目录，且节点名与头部/索引同名时可能覆盖保险箱头部与索引。
 *  已加 canonical 路径守卫：目标落在 vault/ 内一律拒绝并记明确失败原因。
 *  组合根三项注入与 476 批同口径；定位新导入节点只用导入前后 id 差集。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch477VaultSubtreeExportTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val pass = "477-subtree-pass"
    private val wrongPass = "477-subtree-WRONG"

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

    private fun srcRoot(): File = File.createTempFile("batch477src", ".tmp").parentFile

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

    private fun assertFileSha(label: String, file: File, expected: ByteArray) {
        assertTrue("导出文件应存在 label=" + label + " path=" + file.path, file.isFile)
        assertEquals("实际=" + label + "Sha:" + sha256Hex(expected), sha256Hex(expected), sha256Hex(file.readBytes()))
        assertArrayEquals("实际=" + label + "Sha:" + sha256Hex(expected), expected, file.readBytes())
    }

    private fun relativePaths(root: File): Set<String> {
        val out = mutableSetOf<String>()
        root.walkTopDown().forEach { f ->
            if (f != root) out.add(f.relativeTo(root).path)
        }
        return out
    }

    private data class Tree477(
        val rootId: String,
        val baselines: Map<String, ByteArray>
    )

    private fun importTree477(): Tree477 {
        val bytesA = sampleBytes("TREE477-A", 900)
        val bytesB = sampleBytes("TREE477-B", 2600)
        val bytesC = sampleBytes("TREE477-C", 1400)
        val base = newTempDir("batch477tree")
        val rootDir = File(base, "tree477")
        val emptyDir = File(rootDir, "empty477")
        val subDir = File(rootDir, "sub477")
        val deepDir = File(subDir, "deep477")
        deepDir.mkdirs()
        emptyDir.mkdirs()
        File(rootDir, "alpha477.txt").writeBytes(bytesA)
        File(subDir, "beta477.txt").writeBytes(bytesB)
        File(deepDir, "gamma477.txt").writeBytes(bytesC)
        assertArrayEquals("导入前基线-a477", bytesA, File(rootDir, "alpha477.txt").readBytes())
        assertArrayEquals("导入前基线-b477", bytesB, File(subDir, "beta477.txt").readBytes())
        assertArrayEquals("导入前基线-c477", bytesC, File(deepDir, "gamma477.txt").readBytes())
        val beforeIds = VaultManager.listAllNodes().map { it.id }.toSet()
        try {
            val res = VaultManager.ingest(listOf(rootDir))
            assertTrue("目录树导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported >= 1)
        } finally { base.deleteRecursively() }
        val diff = VaultManager.listAllNodes().filter { it.id !in beforeIds }
        val roots = diff.filter { it.parentId == null }
        assertEquals("差集根节点应恰一个 实际=" + roots.map { it.name }.toString(), 1, roots.size)
        val baselines = mapOf(
            "alpha477.txt" to bytesA,
            "sub477/beta477.txt" to bytesB,
            "sub477/deep477/gamma477.txt" to bytesC
        )
        return Tree477(roots[0].id, baselines)
    }

    @Test fun subtreeExportPreservesStructureBytesAndEmptyFolders() {
        createVault()
        val tree = importTree477()
        val outDir = newTempDir("batch477out")
        try {
            val exported = VaultManager.export(tree.rootId, outDir)
            assertNotNull("子树导出应成功 failure=" + VaultManager.consumeLastExportFailure(), exported)
            val rootOut = exported!!
            assertTrue("导出根应为目录 name=" + rootOut.name, rootOut.isDirectory)
            assertEquals("导出根名应为 tree477", "tree477", rootOut.name)
            assertEquals("导出根应直落目标目录", outDir.canonicalFile, rootOut.canonicalFile.parentFile)
            val expectedPaths = setOf(
                "alpha477.txt",
                "empty477",
                "sub477",
                "sub477/beta477.txt",
                "sub477/deep477",
                "sub477/deep477/gamma477.txt"
            )
            assertEquals("导出子树相对路径集合应与源树逐项一致 实际=" + relativePaths(rootOut).toString(), expectedPaths, relativePaths(rootOut))
            for ((rel, bytes) in tree.baselines) {
                assertFileSha("tree-" + rel, File(rootOut, rel), bytes)
            }
            val emptyOut = File(rootOut, "empty477")
            assertTrue("空文件夹应保留为空目录", emptyOut.isDirectory)
            assertEquals("空文件夹应无任何子项", emptyList<File>(), emptyOut.listFiles()?.toList() ?: emptyList<File>())
        } finally { outDir.deleteRecursively() }
    }

    @Test fun sameNameTargetsAutoNumberNeverOverwrite() {
        createVault()
        val bytes1 = sampleBytes("DUP477-ONE", 700)
        val bytes2 = sampleBytes("DUP477-TWO", 1100)
        val id1 = importRootFile("dup477.txt", bytes1)
        val id2 = importRootFile("dup477.txt", bytes2)
        assertFalse("两次同名导入节点 id 应彼此独立", id1 == id2)
        assertEquals("第二份导入名应自动编号", "dup477 (1).txt", findActive(id2).name)
        val outDir = newTempDir("batch477dup")
        try {
            val sentinel = sampleBytes("PREEXISTING477", 300)
            File(outDir, "dup477.txt").writeBytes(sentinel)
            val clashDir = File(outDir, "clash477")
            clashDir.mkdirs()
            val clashInner = sampleBytes("CLASHINNER477", 200)
            File(clashDir, "inner477.txt").writeBytes(clashInner)
            val folderId = createFolder(null, "clash477")
            val out1 = VaultManager.export(id1, outDir)
            assertNotNull("同名单文件导出应成功（编号）failure=" + VaultManager.consumeLastExportFailure(), out1)
            assertEquals("已有同名文件时应编号导出", "dup477 (1).txt", out1!!.name)
            assertFileSha("preexisting-sentinel", File(outDir, "dup477.txt"), sentinel)
            assertFileSha("dup477-first", out1, bytes1)
            val out2 = VaultManager.export(id2, outDir)
            assertNotNull("第二份同名导出应成功（编号）failure=" + VaultManager.consumeLastExportFailure(), out2)
            assertEquals("源名带 (1) 时应再编号为 (1) (1)", "dup477 (1) (1).txt", out2!!.name)
            assertFileSha("dup477-second", out2, bytes2)
            assertFileSha("preexisting-sentinel2", File(outDir, "dup477.txt"), sentinel)
            val outFolder = VaultManager.export(folderId, outDir)
            assertNotNull("同名文件夹导出应成功（编号）failure=" + VaultManager.consumeLastExportFailure(), outFolder)
            assertEquals("已有同名文件夹时应编号导出", "clash477 (1)", outFolder!!.name)
            assertTrue("编号文件夹应为空目录（源为空文件夹）", outFolder.isDirectory && (outFolder.listFiles()?.isEmpty() ?: true))
            assertFileSha("clash-inner-sentinel", File(clashDir, "inner477.txt"), clashInner)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun specialCharNamesExportCorrectlyNoTraversal() {
        createVault()
        val spaceBytes = sampleBytes("SPACE477", 500)
        val chineseBytes = sampleBytes("CHINESE477", 800)
        val parenBytes = sampleBytes("PAREN477", 600)
        val spaceId = importRootFile("with space477.txt", spaceBytes)
        val chineseId = importRootFile("中文文件477.txt", chineseBytes)
        val parenId = importRootFile("report (9)477.txt", parenBytes)
        val outDir = newTempDir("batch477special")
        try {
            val cases = listOf(
                Triple(spaceId, "with space477.txt", spaceBytes),
                Triple(chineseId, "中文文件477.txt", chineseBytes),
                Triple(parenId, "report (9)477.txt", parenBytes)
            )
            for ((id, name, bytes) in cases) {
                val out = VaultManager.export(id, outDir)
                assertNotNull("特殊字符导出应成功 name=" + name + " failure=" + VaultManager.consumeLastExportFailure(), out)
                assertEquals("导出落盘名应与节点名逐字一致", name, out!!.name)
                assertEquals("导出文件 canonical 父应恰为目标目录 name=" + name, outDir.canonicalFile, out.canonicalFile.parentFile)
                assertFileSha("special-" + name, out, bytes)
            }
            val folderId = createFolder(null, "中文 文件夹477")
            val folderOut = VaultManager.export(folderId, outDir)
            assertNotNull("中文空格文件夹导出应成功 failure=" + VaultManager.consumeLastExportFailure(), folderOut)
            assertEquals("文件夹导出名应逐字一致", "中文 文件夹477", folderOut!!.name)
            assertTrue("文件夹导出应为目录", folderOut.isDirectory)
            assertEquals("点点名应回退默认名", "exported", VaultBatchOps.sanitizeExportName(".."))
            assertEquals("单点名应回退默认名", "exported", VaultBatchOps.sanitizeExportName("."))
            assertEquals("斜杠应替换为下划线", ".._evil477.txt", VaultBatchOps.sanitizeExportName("../evil477.txt"))
            assertEquals("反斜杠应替换为下划线", "a_b477.txt", VaultBatchOps.sanitizeExportName("a" + 92.toChar() + "b477.txt"))
            val escaped = File(outDir, VaultBatchOps.sanitizeExportName("../evil477.txt"))
            assertEquals("净化后拼接 canonical 父应为目标目录", outDir.canonicalFile, escaped.canonicalFile.parentFile)
            assertFalse("目标目录外不应存在穿越落点", File(outDir.parentFile, "evil477.txt").exists())
        } finally { outDir.deleteRecursively() }
    }

    @Test fun trashNodesRejectedAndFolderExportExcludesTrashedChildren() {
        createVault()
        val tree = importTree477()
        assertEquals("源树根名应为 tree477", "tree477", findActive(tree.rootId).name)
        val keeperBytes = sampleBytes("KEEPER477", 650)
        val keeperId = importRootFile("keeper477.txt", keeperBytes)
        val outDir = newTempDir("batch477trash")
        try {
            assertTrue("keeper 入回收站应成功", VaultManager.delete(keeperId))
            VaultManager.consumeLastExportFailure()
            assertNull("回收站单文件导出应被拒", VaultManager.export(keeperId, outDir))
            assertEquals("被拒导出不应在目标目录留下任何文件", emptyList<String>(), outDir.list()?.toList() ?: emptyList<String>())
            val summary = VaultManager.exportMany(listOf(keeperId), outDir)
            assertEquals("批量导出回收站节点应记失败 实际=" + summary.toString(), 0, summary.success)
            assertEquals("批量导出回收站节点 failedCount 应为 1 实际=" + summary.toString(), 1, summary.failedCount)
            assertEquals("批量导出回收站节点不应记跳过 实际=" + summary.toString(), 0, summary.skippedCount)
            assertEquals("失败明细应保留节点名", "keeper477.txt", summary.failed[0].name)
            assertEquals("被拒批量导出不应留下任何文件", emptyList<String>(), outDir.list()?.toList() ?: emptyList<String>())
            val rootChildren = VaultManager.listAllNodes().filter { it.parentId == tree.rootId }
            assertTrue("源树根应有活动子项 实际=" + rootChildren.map { it.name }.toString(), rootChildren.isNotEmpty())
            val victim = rootChildren.first { !it.isDirectory }
            val victimRel = tree.baselines.keys.first { it.substringAfterLast("/") == victim.name }
            assertTrue("子项单独入回收站应成功 name=" + victim.name, VaultManager.delete(victim.id))
            val folderOut = VaultManager.export(tree.rootId, outDir)
            assertNotNull("活动文件夹导出应成功 failure=" + VaultManager.consumeLastExportFailure(), folderOut)
            assertFalse("导出文件夹不应含已入回收站子项 name=" + victim.name + " 实际=" + relativePaths(folderOut!!).toString(), relativePaths(folderOut).contains(victimRel))
            for ((rel, bytes) in tree.baselines) {
                if (rel != victimRel) assertFileSha("active-tree-" + rel, File(folderOut, rel), bytes)
            }
            folderOut!!.deleteRecursively()
            assertTrue("整文件夹入回收站应成功", VaultManager.delete(tree.rootId))
            assertNull("回收站文件夹导出应被拒", VaultManager.export(tree.rootId, outDir))
            assertTrue("恢复文件夹应成功", VaultManager.restoreFromTrash(tree.rootId))
            assertTrue("恢复子项应成功", VaultManager.restoreFromTrash(victim.id))
            val restoredOut = VaultManager.export(tree.rootId, outDir)
            assertNotNull("恢复后文件夹导出应成功 failure=" + VaultManager.consumeLastExportFailure(), restoredOut)
            for ((rel, bytes) in tree.baselines) {
                assertFileSha("restored-tree-" + rel, File(restoredOut!!, rel), bytes)
            }
            restoredOut!!.deleteRecursively()
            assertTrue("keeper 恢复应成功", VaultManager.restoreFromTrash(keeperId))
            val keeperDir = newTempDir("batch477trashkeep")
            try {
                val keeperOut = VaultManager.export(keeperId, keeperDir)
                assertNotNull("恢复后 keeper 导出应成功 failure=" + VaultManager.consumeLastExportFailure(), keeperOut)
                assertFileSha("keeper-restored", keeperOut!!, keeperBytes)
            } finally { keeperDir.deleteRecursively() }
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedAndWrongPasscodeExportRejectedNoPlaintextFiles() {
        createVault()
        val tree = importTree477()
        val fileBytes = sampleBytes("LOCKED477", 900)
        val fileId = importRootFile("locked477.txt", fileBytes)
        val outDir = newTempDir("batch477locked")
        try {
            VaultManager.lock()
            assertFalse("lock 后应为上锁态", VaultManager.unlocked.value)
            assertNull("锁定态单文件导出应被拒", VaultManager.export(fileId, outDir))
            assertNull("锁定态文件夹导出应被拒", VaultManager.export(tree.rootId, outDir))
            val summary = VaultManager.exportMany(listOf(fileId, tree.rootId), outDir)
            assertEquals("锁定态批量导出成功数应为 0 实际=" + summary.toString(), 0, summary.success)
            assertEquals("锁定态批量导出失败数应为 0 实际=" + summary.toString(), 0, summary.failedCount)
            assertEquals("锁定态批量导出应逐项记跳过 实际=" + summary.toString(), 2, summary.skippedCount)
            assertTrue("锁定态批量导出应置 lockedStopped 实际=" + summary.toString(), summary.lockedStopped)
            assertEquals("锁定态拒绝不应产生任何明文文件", emptyList<String>(), outDir.list()?.toList() ?: emptyList<String>())
            assertFalse("错误暗码解锁应被拒", VaultManager.unlock(wrongPass))
            assertEquals("解锁失败原因应为 WRONG_PASSCODE", VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
            assertNull("错误暗码后单文件导出仍应被拒", VaultManager.export(fileId, outDir))
            assertNull("错误暗码后文件夹导出仍应被拒", VaultManager.export(tree.rootId, outDir))
            val summary2 = VaultManager.exportMany(listOf(fileId), outDir)
            assertEquals("错误暗码后批量导出成功数应为 0 实际=" + summary2.toString(), 0, summary2.success)
            assertEquals("错误暗码后拒绝不应产生任何明文文件", emptyList<String>(), outDir.list()?.toList() ?: emptyList<String>())
            assertTrue("正确暗码解锁应成功", VaultManager.unlock(pass))
            val out = VaultManager.export(fileId, outDir)
            assertNotNull("解锁恢复后单文件导出应成功 failure=" + VaultManager.consumeLastExportFailure(), out)
            assertFileSha("unlocked-again", out!!, fileBytes)
            val treeOut = VaultManager.export(tree.rootId, outDir)
            assertNotNull("解锁恢复后文件夹导出应成功 failure=" + VaultManager.consumeLastExportFailure(), treeOut)
            for ((rel, bytes) in tree.baselines) {
                assertFileSha("unlocked-tree-" + rel, File(treeOut!!, rel), bytes)
            }
        } finally { outDir.deleteRecursively() }
    }

    @Test fun vaultStorageTargetRejectedAndUnwritableFolderExportCleansUp() {
        createVault()
        val tree = importTree477()
        val fileBytes = sampleBytes("GUARD477", 800)
        val fileId = importRootFile("vaultguard477.txt", fileBytes)
        val headerBefore = sha256Hex(File(vaultDir(), "vault.json").readBytes())
        val indexBefore = sha256Hex(File(vaultDir(), "index.bin").readBytes())
        val vaultNamesBefore: Set<String> = vaultDir().list()?.toSet() ?: emptySet<String>()
        val blobNamesBefore: Set<String> = blobsDir().list()?.toSet() ?: emptySet<String>()
        VaultManager.consumeLastExportFailure()
        assertNull("导出目标为保险箱目录应被拒", VaultManager.export(fileId, vaultDir()))
        val reasonVault = VaultManager.consumeLastExportFailure()
        assertTrue("保险箱目录导出拒绝应有明确原因 实际=" + reasonVault.toString(), !reasonVault.isNullOrBlank() && reasonVault.contains("保险箱存储"))
        assertNull("导出目标为 blob 子目录应被拒", VaultManager.export(fileId, blobsDir()))
        assertNull("导出目标经点点段绕进保险箱目录应被拒", VaultManager.export(fileId, File(vaultDir(), ".." + File.separator + "vault")))
        assertNull("文件夹导出到保险箱目录应被拒", VaultManager.export(tree.rootId, vaultDir()))
        val manySummary = VaultManager.exportMany(listOf(fileId), vaultDir())
        assertEquals("批量导出到保险箱目录应记失败 实际=" + manySummary.toString(), 1, manySummary.failedCount)
        assertEquals("守卫拒绝后 vault.json 应逐字节不变", headerBefore, sha256Hex(File(vaultDir(), "vault.json").readBytes()))
        assertEquals("守卫拒绝后 index.bin 应逐字节不变", indexBefore, sha256Hex(File(vaultDir(), "index.bin").readBytes()))
        assertEquals("守卫拒绝后 vault 目录名录不应新增明文", vaultNamesBefore, vaultDir().list()?.toSet() ?: emptySet<String>())
        assertEquals("守卫拒绝后 blob 名录不应新增明文", blobNamesBefore, blobsDir().list()?.toSet() ?: emptySet<String>())
        val blocker = File.createTempFile("batch477block", ".file")
        val goodDir = newTempDir("batch477good")
        try {
            VaultManager.consumeLastExportFailure()
            assertNull("不可写目标文件夹导出应失败", VaultManager.export(tree.rootId, blocker))
            val reasonBlock = VaultManager.consumeLastExportFailure()
            assertTrue("不可写目标失败原因应明确非空 实际=" + reasonBlock.toString(), !reasonBlock.isNullOrBlank())
            assertTrue("blocker 本身应仍是原普通文件", blocker.isFile)
            assertFalse("blocker 下不应冒充出导出目录", File(blocker, "tree477").exists())
            val many2 = VaultManager.exportMany(listOf(fileId), blocker)
            assertEquals("不可写目标批量导出应记失败 实际=" + many2.toString(), 1, many2.failedCount)
            assertTrue("失败后会话应仍在解锁态", VaultManager.unlocked.value)
            val okOut = VaultManager.export(tree.rootId, goodDir)
            assertNotNull("失败后正常目标文件夹导出应成功 failure=" + VaultManager.consumeLastExportFailure(), okOut)
            for ((rel, bytes) in tree.baselines) {
                assertFileSha("after-block-" + rel, File(okOut!!, rel), bytes)
            }
            assertTrue("失败后空文件夹仍应保留", File(okOut, "empty477").isDirectory)
        } finally {
            blocker.delete()
            goodDir.deleteRecursively()
        }
    }
}