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

/** 第475批：保险箱重命名与移动（rename/move）真实文件往返单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/createDirectory/ingest/move/moveMany/rename/
 *  delete/restoreFromTrash/lock/unlock/export 与 MediaScanner/MediaLibrary 口径，
 *  样本在临时目录真实落盘。通读确认的既有语义：
 *  - move 防环：目标为被移节点自身或其子孙（沿目标祖先链查 nodeId）一律拒；
 *    目标非文件夹、目标不存在、已在当前父目录均拒不改动。
 *  - 同名冲突不覆盖：move/moveMany 按 VaultIndex.uniqueName 自动拼编号（如 name (1).txt）；
 *    rename 同级重名同样编号后 RENAMED（界面据 finalName 提示改名），
 *    编号恰等于旧名时返回 CONFLICT 不假报成功。
 *  - rename 非法名 INVALID 不改动：空/纯空白、分隔符、控制字符、超 255 字节、保留名；
 *    未变化返回 UNCHANGED。索引为加密落盘，标题只以明文存在于内存与导出文件名面。
 *  - nodeId 跨移动与改名不变，故媒体库 v: key、进度/标题、导出内容都不受父子关系变化影响。
 *  本批发现并修复的真 bug：rename/move/moveMany 缺回收站守卫——旧实现可把回收站顶层项
 *  移到活动目录（parentId 已改、trashedAt 仍在，成为既不在活动列表也不可恢复的孤儿），
 *  也可把活动节点移进回收站文件夹（文件夹被彻底删除时被连带永久删除），
 *  还可给回收站子树子文件改名；已按 togglePin/batchEditTagsAndNote 既有口径三处补拒收。
 *  组合根三项注入与第474批同口径；ingest 移动语义删源，字节导入前留存内存。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch475VaultRenameMoveTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val pass = "475-rename-pass"
    private val wrongPass = "475-rename-WRONG"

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

    private fun importRootFile(name: String, bytes: ByteArray): String {
        val srcDir = File.createTempFile("batch475src", ".tmp").parentFile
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

    private fun vaultNovelKeys(): List<String> =
        MediaScanner.scan(MediaLibrary.SCOPE_VAULT, MediaLibrary.TYPE_NOVEL).map { it.key }

    @Test fun movePreventsCycleSelfAndSameParent() {
        createVault()
        val outDir = newTempDir("batch475out")
        try {
            val outerId = createFolder(null, "outer475")
            val innerId = createFolder(outerId, "inner475")
            val deepId = createFolder(innerId, "deep475")
            val bytes = sampleBytes("MOVE475A", 3200)
            val fileId = importRootFile("m475.txt", bytes)
            assertTrue("先把文件移入 deep 应成功", VaultManager.move(fileId, deepId))
            assertEquals("文件父应为 deep", deepId, findActive(fileId).parentId)

            // 防环：文件夹移入自身、直属子、深层子孙全部拒绝且树不变
            assertFalse("文件夹移入自身应被拒", VaultManager.move(outerId, outerId))
            assertFalse("文件夹移入直属子文件夹应被拒", VaultManager.move(outerId, innerId))
            assertFalse("文件夹移入深层子孙应被拒", VaultManager.move(outerId, deepId))
            assertFalse("中层文件夹移入其子应被拒", VaultManager.move(innerId, deepId))
            assertEquals("被拒后 outer 仍在根", null, findActive(outerId).parentId)
            assertEquals("被拒后 inner 仍在 outer 下", outerId, findActive(innerId).parentId)
            assertEquals("被拒后 deep 仍在 inner 下", innerId, findActive(deepId).parentId)

            // 已在当前父目录：无害拒绝（false），不编号、不改名、不动内容
            assertFalse("移到当前父目录应被拒（无变化）", VaultManager.move(fileId, deepId))
            assertEquals("仍在 deep 且原名不变", "m475.txt", findActive(fileId).name)
            assertEquals("父仍为 deep", deepId, findActive(fileId).parentId)

            // 合法反方向：把 inner 整棵移到根、再把文件移到根，都应成功且子链完整
            assertTrue("inner 移到根应成功", VaultManager.move(innerId, null))
            assertEquals("inner 已到根", null, findActive(innerId).parentId)
            assertEquals("deep 随 inner 仍在其下", innerId, findActive(deepId).parentId)
            assertEquals("文件仍在 deep 下", deepId, findActive(fileId).parentId)
            assertTrue("文件移到根应成功", VaultManager.move(fileId, null))
            assertExportEquals("cycle-file", fileId, bytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun moveAndRenameSameNameAutoNumberNeverOverwrite() {
        createVault()
        val outDir = newTempDir("batch475out")
        try {
            val targetId = createFolder(null, "dest475")
            val srcBytes = sampleBytes("SRC475", 3000)
            val existBytes = sampleBytes("EXIST475", 3000)
            val existingId = importRootFile("same475.txt", existBytes)
            val movingId = importRootFile("same475.txt", srcBytes)
            assertEquals("先把已有文件移入目标目录", targetId, run { assertTrue(VaultManager.move(existingId, targetId)); findActive(existingId).parentId })

            // move 到已有同名目录：自动编号，两份内容各自完整不覆盖
            assertTrue("同名移动应成功（自动编号）", VaultManager.move(movingId, targetId))
            assertEquals("移动后文件应自动编号", "same475 (1).txt", findActive(movingId).name)
            assertEquals("被移动文件父为目标目录", targetId, findActive(movingId).parentId)
            assertEquals("目标目录内原文件保留原名", "same475.txt", findActive(existingId).name)
            assertExportEquals("move-src", movingId, srcBytes, outDir)
            assertExportEquals("move-exist", existingId, existBytes, outDir)
            assertFalse("同名两节点 id 应彼此独立", movingId == existingId)
            assertEquals("目标目录直属子项应为两份文件", setOf("same475.txt", "same475 (1).txt"), VaultManager.listChildren(targetId).map { it.name }.toSet())

            // rename 到同级已有名：同样编号且 RENAMED，两份并存
            val aBytes = sampleBytes("RENA475", 2400)
            val bBytes = sampleBytes("RENB475", 2400)
            val aId = importRootFile("ren475a.txt", aBytes)
            val bId = importRootFile("ren475b.txt", bBytes)
            val conflict = VaultManager.rename(bId, "ren475a.txt")
            assertEquals("同级重名改名状态应为已重命名", VaultRenameStatus.RENAMED, conflict.status)
            assertEquals("实际=conflictFinal:" + conflict.finalName.toString(), "ren475a (1).txt", conflict.finalName)
            assertEquals("findNode 名应为编号名", "ren475a (1).txt", findActive(bId).name)
            assertEquals("被冲突的原文件不受影响", "ren475a.txt", findActive(aId).name)
            assertExportEquals("rename-conflict-b", bId, bBytes, outDir)
            assertExportEquals("rename-conflict-a", aId, aBytes, outDir)

            // 编号恰等于旧名时：不能假报 RENAMED，回 CONFLICT 且不改动。
            // 构造：同级已有 x.txt 与 x (1).txt，节点当前名为 x (1).txt，再改名为 x.txt 时编号候选恰为其当前名。
            val cId = importRootFile("x475.txt", sampleBytes("C475", 2000))
            val dId = importRootFile("x475 (1).txt", sampleBytes("D475", 2000))
            val conflict2 = VaultManager.rename(dId, "x475.txt")
            assertEquals("编号恰等旧名应回冲突状态", VaultRenameStatus.CONFLICT, conflict2.status)
            assertEquals("冲突时最终名应为旧名", "x475 (1).txt", conflict2.finalName)
            assertEquals("冲突后节点名不应被改动", "x475 (1).txt", findActive(dId).name)
            assertTrue("冲突涉及节点均仍在活动列表", findActive(cId).name == "x475.txt")
        } finally { outDir.deleteRecursively() }
    }

    @Test fun renameInvalidUnchangedAndPlaintextNotOnDisk() {
        createVault()
        val outDir = newTempDir("batch475out")
        try {
            val bytes = sampleBytes("PLAIN475", 2800)
            val fileId = importRootFile("old475.txt", bytes)
            val separator = File.separator
            val slashName = "a" + separator + "b475.txt"
            val backslashName = "a" + 92.toChar() + "b475.txt"
            val controlName = "bad" + 10.toChar() + "name475.txt"
            val tabName = "bad" + 9.toChar() + "name475.txt"
            val trailingDotName = "bad475."
            val longName = "n".repeat(256)
            val invalidNames = listOf("", "   ", slashName, backslashName, controlName, tabName, trailingDotName, ".", "..", longName)
            for (candidate in invalidNames) {
                val result = VaultManager.rename(fileId, candidate)
                assertEquals("实际=invalidStatus nameLen=" + candidate.length.toString(), VaultRenameStatus.INVALID, result.status)
                assertEquals("无效名应回旧名, nameLen=" + candidate.length.toString(), "old475.txt", result.finalName)
                assertEquals("无效改名后节点名不变, nameLen=" + candidate.length.toString(), "old475.txt", findActive(fileId).name)
            }
            val unchanged = VaultManager.rename(fileId, "old475.txt")
            assertEquals("同名改名应为未变化", VaultRenameStatus.UNCHANGED, unchanged.status)
            assertEquals("未变化回旧名", "old475.txt", unchanged.finalName)
            val trimmedUnchanged = VaultManager.rename(fileId, "  old475.txt  ")
            assertEquals("去空白后同名应为未变化", VaultRenameStatus.UNCHANGED, trimmedUnchanged.status)

            val renamed = VaultManager.rename(fileId, "new475.txt")
            assertEquals("正常改名应为已重命名", VaultRenameStatus.RENAMED, renamed.status)
            assertEquals("最终名应为新名", "new475.txt", renamed.finalName)
            assertEquals("findNode 名应更新", "new475.txt", findActive(fileId).name)
            assertExportEquals("renamed-file", fileId, bytes, outDir)

            // 标题明文不落盘：盘上 vault.json/index.bin/b blob 三处密文面均不应含新旧标题标记
            val titleNeedle = "new475.txt".toByteArray(Charsets.UTF_8)
            val oldNeedle = "old475.txt".toByteArray(Charsets.UTF_8)
            val headerFile = File(vaultDir(), "vault.json")
            if (headerFile.isFile) assertFalse("vault.json 不得含标题明文", containsBytes(headerFile.readBytes(), titleNeedle))
            val indexFile = File(vaultDir(), "index.bin")
            assertTrue("index.bin 应存在", indexFile.isFile)
            assertFalse("index.bin 不得含新标题明文", containsBytes(indexFile.readBytes(), titleNeedle))
            assertFalse("index.bin 不得含旧标题明文", containsBytes(indexFile.readBytes(), oldNeedle))
            assertFalse("blob 不得含标题明文", containsBytes(File(blobsDir(), fileId + ".bin").readBytes(), titleNeedle))
        } finally { outDir.deleteRecursively() }
    }

    private fun containsBytes(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return true
        }
        return false
    }

    @Test fun moveKeepsMediaKeyAndExportThenDeleteRestoreWorks() {
        createVault()
        val outDir = newTempDir("batch475out")
        try {
            val folderId = createFolder(null, "box475")
            val bytes = sampleBytes("MED475", 3600)
            val fileId = importRootFile("story475.txt", bytes)
            val added = MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, listOf("v:" + fileId to "story475.txt"))
            assertEquals("实际=added:" + added.toString(), 1, added.added)
            assertTrue("移动前扫描应含该文件", vaultNovelKeys().contains("v:" + fileId))

            assertTrue("把文件移入文件夹应成功", VaultManager.move(fileId, folderId))
            assertEquals("移动后父为文件夹", folderId, findActive(fileId).parentId)
            assertTrue("移动后媒体扫描 key 应不变（仍 v:nodeId）", vaultNovelKeys().contains("v:" + fileId))
            assertEquals("移动后媒体库条目应仍在", listOf("v:" + fileId), MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).map { it.key })
            assertExportEquals("moved-media", fileId, bytes, outDir)

            val renamed = VaultManager.rename(fileId, "story475-renamed.txt")
            assertEquals("改名应成功", VaultRenameStatus.RENAMED, renamed.status)
            assertTrue("改名后扫描 key 仍应不变", vaultNovelKeys().contains("v:" + fileId))
            assertExportEquals("renamed-media", fileId, bytes, outDir)

            // 移动/改名后再删除进回收站、恢复：落点回到当前父（文件夹），导出仍逐字节一致
            assertTrue("移动后删除应成功", VaultManager.delete(fileId))
            assertFalse("删除后扫描不应含该文件", vaultNovelKeys().contains("v:" + fileId))
            assertTrue("恢复应成功", VaultManager.restoreFromTrash(fileId))
            assertEquals("恢复后父应为移动后的文件夹", folderId, findActive(fileId).parentId)
            assertEquals("恢复后名应为改名后名", "story475-renamed.txt", findActive(fileId).name)
            assertExportEquals("restored-media", fileId, bytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun trashNodesCannotBeRenamedOrMovedAndTrashTargetsRejected() {
        createVault()
        val outDir = newTempDir("batch475out")
        try {
            val bytes = sampleBytes("TRASH475", 3000)
            val childBytes = sampleBytes("TCHILD475", 3000)
            val trashFolderId = createFolder(null, "trashbox475")
            val childId = importRootFile("child475.txt", childBytes)
            assertTrue("先把子文件移入文件夹应成功", VaultManager.move(childId, trashFolderId))
            val fileId = importRootFile("gone475.txt", bytes)
            assertTrue("删除文件应成功", VaultManager.delete(fileId))
            assertTrue("删除文件夹应成功", VaultManager.delete(trashFolderId))

            // 回收站顶层项：rename INVALID 且不改动；move 拒（不能移出回收站）
            val topRename = VaultManager.rename(fileId, "renamed-in-trash475.txt")
            assertEquals("回收站顶层项改名应为无效", VaultRenameStatus.INVALID, topRename.status)
            assertEquals("无效回旧名", "gone475.txt", topRename.finalName)
            assertFalse("回收站顶层项移出应被拒", VaultManager.move(fileId, null))
            val folderRename = VaultManager.rename(trashFolderId, "trashbox-renamed475")
            assertEquals("回收站文件夹改名应为无效", VaultRenameStatus.INVALID, folderRename.status)
            // 回收站子树子文件：同样拒改名与移出
            val childRename = VaultManager.rename(childId, "child-renamed475.txt")
            assertEquals("回收站子树子文件改名应为无效", VaultRenameStatus.INVALID, childRename.status)
            assertEquals("子树子文件无效改名回旧名", "child475.txt", childRename.finalName)
            assertFalse("回收站子树子文件移出应被拒", VaultManager.move(childId, null))
            assertTrue("以上被拒后文件仍在回收站", VaultManager.isInTrash(fileId))
            assertEquals("回收站顶层应仍只有文件与文件夹两项", setOf(fileId, trashFolderId), VaultManager.trashItems().map { it.id }.toSet())

            // 目标是回收站内文件夹：活动节点移入被拒，不会被随后彻底删除连带删除
            val activeBytes = sampleBytes("ACTIVE475", 2600)
            val activeId = importRootFile("active475.txt", activeBytes)
            assertFalse("活动文件移入回收站文件夹应被拒", VaultManager.move(activeId, trashFolderId))
            assertEquals("活动文件仍在根目录", null, findActive(activeId).parentId)
            val manyIntoTrash = VaultManager.moveMany(listOf(activeId), trashFolderId)
            assertTrue("批量移入回收站文件夹应失败整批, 实际=" + manyIntoTrash.toString(), manyIntoTrash.failed)
            assertEquals("批量被拒后活动文件仍在根", null, findActive(activeId).parentId)
            val manyFromTrash = VaultManager.moveMany(listOf(fileId), null)
            assertTrue("批量移出回收站项应失败整批, 实际=" + manyFromTrash.toString(), manyFromTrash.failed)
            assertTrue("批量被拒后文件仍在回收站", VaultManager.isInTrash(fileId))

            // 恢复后命名与内容不变（被拒的改名/移动不能留下半边状态）
            assertTrue("恢复文件应成功", VaultManager.restoreFromTrash(fileId))
            assertEquals("恢复后名应为旧名", "gone475.txt", findActive(fileId).name)
            assertEquals("恢复后应在根", null, findActive(fileId).parentId)
            assertExportEquals("trash-restored", fileId, bytes, outDir)
            assertTrue("恢复文件夹应成功", VaultManager.restoreFromTrash(trashFolderId))
            assertExportEquals("trash-child", childId, childBytes, outDir)
            assertExportEquals("trash-active", activeId, activeBytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedAndWrongPasscodeRenameMoveRejectedAndErrorCallsSafe() {
        createVault()
        val outDir = newTempDir("batch475out")
        try {
            val folderId = createFolder(null, "lockbox475")
            val bytes = sampleBytes("LOCK475", 3400)
            val fileId = importRootFile("lock475.txt", bytes)
            val missing = "nonexistent-475-id"

            // 不存在的 id 与不存在的目标父目录：返回拒收不崩、不改动
            assertEquals("不存在 id 改名应无效", VaultRenameStatus.INVALID, VaultManager.rename(missing, "x475.txt").status)
            assertFalse("不存在 id 移动应被拒", VaultManager.move(missing, folderId))
            assertFalse("移到不存在的目标父目录应被拒", VaultManager.move(fileId, missing))
            assertFalse("移到文件节点作目标应被拒", VaultManager.move(folderId, fileId))
            assertEquals("错误调用后文件仍在根且原名", "lock475.txt", findActive(fileId).name)
            assertEquals("错误调用后父仍为根", null, findActive(fileId).parentId)
            val missingMany = VaultManager.moveMany(listOf(fileId), missing)
            assertTrue("批量移到不存在目标应失败, 实际=" + missingMany.toString(), missingMany.failed)

            // 锁定态：rename/move/moveMany 全拒且数据不变
            VaultManager.lock()
            assertFalse("锁定后应未解锁", VaultManager.unlocked.value)
            assertEquals("锁定态改名应无效", VaultRenameStatus.INVALID, VaultManager.rename(fileId, "locked475.txt").status)
            assertFalse("锁定态移动应被拒", VaultManager.move(fileId, folderId))
            val lockedMany = VaultManager.moveMany(listOf(fileId), folderId)
            assertTrue("锁定态批量移动应失败, 实际=" + lockedMany.toString(), lockedMany.failed)
            assertTrue("锁定态活动列表应为空（无索引）", VaultManager.listAllNodes().isEmpty())
            assertTrue("锁定被拒后 blob 仍在盘", File(blobsDir(), fileId + ".bin").isFile)

            // 错误暗码后仍锁定且仍拒
            assertFalse("错误暗码不得解锁", VaultManager.unlock(wrongPass))
            assertEquals("实际=lastUnlockError:" + VaultManager.lastUnlockError.toString(), VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
            assertEquals("错误暗码后改名仍应无效", VaultRenameStatus.INVALID, VaultManager.rename(fileId, "locked475.txt").status)
            assertFalse("错误暗码后移动仍应被拒", VaultManager.move(fileId, folderId))

            // 正确解锁：状态完好，改名与移动恢复可用且导出逐字节一致
            assertTrue("正确暗码应解锁", VaultManager.unlock(pass))
            assertEquals("重解锁后名应为原名", "lock475.txt", findActive(fileId).name)
            assertEquals("重解锁后父应为根", null, findActive(fileId).parentId)
            val renamed = VaultManager.rename(fileId, "lock475-renamed.txt")
            assertEquals("重解锁后改名应成功", VaultRenameStatus.RENAMED, renamed.status)
            assertTrue("重解锁后移动应成功", VaultManager.move(fileId, folderId))
            assertEquals("移动后父应为目标文件夹", folderId, findActive(fileId).parentId)
            assertExportEquals("locked-restored", fileId, bytes, outDir)
        } finally { outDir.deleteRecursively() }
    }
}
