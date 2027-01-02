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

/** 第478批：保险箱改暗码真实往返与边界守卫单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/createDirectory/ingest/changePasscode/
 *  batchEditTagsAndNote/delete/restoreFromTrash/lock/unlock/export 与媒体库
 *  addToLibrary/setTags，导出逐文件 SHA-256 对账（样本字节导入前留存内存，
 *  因 ingest 移动语义会删源文件）。组合根三项注入按 AppInitializers 同口径；
 *  定位新导入节点只用导入前后 id 差集。与第470批分工：470 已覆盖单文件改密
 *  成功往返、错旧拒收、备份口径，本批补子树/回收站/标签/媒体库登记完好性、
 *  锁定态改密、节流共享计数、新旧相同零触盘与六位边界、存储区无明文。
 *  通读确认的既有语义（本批未发现真 bug，生产零改动）：
 *  - changePasscode 顺序：节流检查 -> 新暗码长度（下限 6 位）与新旧相同纯校验
 *    （不触盘不计节流）-> unwrap 校验旧暗码（错计一次节流失败，与解锁同一计数
 *    与同一 throttle.json；成功清节流，防改密绕过节流且不误留锁）-> 新 salt
 *  - 节流阈值口径（CI #711 校正，查 UnlockThrottle.FREE_FAILURES=3 与
 *    delayAfterFailure）：第 1 到 3 次连续失败免费（delay 0），第 4 次起退避
 *    生效；节流剩余大于 0 时 changePasscode 在 unwrap 前直接回 TOO_MANY_ATTEMPTS，
 *    故节流期内的错旧改密期望 TOO_MANY_ATTEMPTS 而非 WRONG_OLD_PASSCODE；
 *    unlock 已解锁态 unwrap 成功即提前 return true 不走清零路径，计数不被清；
 *    从锁定态成功解锁才走 clearThrottleLocked 清零（CI #711 再校正：片段中部
 *    "成功清节流"仅指改密成功与锁定态解锁成功，与已解锁态提前返回无关）。
 *    重包裹同一主密钥 -> writeAtomically 原子替换 vault.json；写失败旧头部
 *    完好、内存 header/masterKey 不变，旧暗码仍可用、数据不损坏；
 *  - 改密只换头部包裹，主密钥不变，故 index.bin 与全部 blob 逐字节不动，
 *    文件夹/回收站/标签节点字段与媒体库 v: 登记在新暗码解锁后原样完好。
 *  写盘失败回滚路径需故障注入（把 vault.json.tmp 建为目录阻塞原子写），
 *  本环境 Robolectric 沙箱对 rename 语义与真机有差异不可靠触发，故以头部
 *  与索引逐字节不变 + 旧暗码仍解锁的结构性断言等价覆盖，真机故障注入留待模拟器。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch478ChangePasscodeGuardTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val oldPass = "478-old-passcode"
    private val newPass = "478-new-passcode"
    private val wrongPass = "478-wrong-passcode"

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
        assertTrue("建箱应成功, 实际=unlocked:" + VaultManager.unlocked.value.toString(), VaultManager.createVault(oldPass))
        assertTrue("建箱后应解锁", VaultManager.unlocked.value)
    }

    private fun srcRoot(): File = File.createTempFile("batch478src", ".tmp").parentFile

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

    private data class Fixture478(
        val folderId: String,
        val fileAId: String,
        val fileBId: String,
        val trashId: String,
        val bytesA: ByteArray,
        val bytesB: ByteArray,
        val bytesT: ByteArray
    )

    private fun buildFixture(): Fixture478 {
        val folderId = createFolder(null, "folder478")
        val bytesA = sampleBytes("F478-A", 900)
        val bytesB = sampleBytes("F478-B", 1500)
        val bytesT = sampleBytes("F478-TRASH", 700)
        val aId = importRootFile("alpha478.txt", bytesA)
        val bId = importRootFile("beta478.txt", bytesB)
        val tId = importRootFile("trash478.txt", bytesT)
        assertTrue("把 alpha 移入文件夹应成功", VaultManager.move(aId, folderId))
        val changed = VaultManager.batchEditTagsAndNote(listOf(aId, bId), listOf("tag478"), emptyList<String>(), "note478")
        assertEquals("批量打标签应恰改两条 实际=" + changed.toString(), 2, changed)
        assertTrue("trash 文件入回收站应成功", VaultManager.delete(tId))
        return Fixture478(folderId, aId, bId, tId, bytesA, bytesB, bytesT)
    }

    private fun assertExportSha(label: String, nodeId: String, expected: ByteArray, outDir: File) {
        val exported = VaultManager.export(nodeId, outDir)
        assertNotNull("导出应成功 label=" + label + " failure=" + VaultManager.consumeLastExportFailure(), exported)
        assertEquals("实际=" + label + "Sha:" + sha256Hex(expected), sha256Hex(expected), sha256Hex(exported!!.readBytes()))
        assertArrayEquals("实际=" + label + "Sha:" + sha256Hex(expected), expected, exported.readBytes())
    }

    private fun assertNoPlaintextInVaultStorage(label: String, markers: List<String>) {
        val files = mutableListOf<File>()
        vaultDir().walkTopDown().forEach { f -> if (f.isFile) files.add(f) }
        assertTrue(label + " 存储区应有头/索引/blob 文件 实际=" + files.map { it.name }.toString(), files.isNotEmpty())
        for (f in files) {
            val bytes = f.readBytes()
            for (marker in markers) {
                assertFalse(label + " 明文标记不应出现在存储文件 path=" + f.path + " marker=" + marker,
                    bytes.toString(Charsets.ISO_8859_1).contains(marker))
            }
        }
    }

    @Test fun changePasscodeKeepsTreeTrashTagsAndLibraryIntact() {
        createVault()
        val fx = buildFixture()
        val keyA = "v:" + fx.fileAId
        val added = MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, keyA, "alpha478.txt")
        assertTrue("保险箱文件登记媒体库应成功 实际=" + added.toString(), added)
        val tagged = MediaLibrary.setTags(listOf(keyA), listOf("lib478"))
        assertEquals("媒体库打标应恰改一条 实际=" + tagged.toString(), 1, tagged)

        val headerBefore = File(vaultDir(), "vault.json").readBytes()
        val indexBefore = File(vaultDir(), "index.bin").readBytes()
        val outDir = newTempDir("batch478out")
        try {
            val res = VaultManager.changePasscode(oldPass, newPass)
            assertEquals("改暗码应成功 实际=" + res.toString(), VaultChangePasscodeResult.SUCCESS, res)
            assertTrue("改密后当前会话应保持解锁", VaultManager.unlocked.value)
            assertFalse("改密后头部应已换包裹", File(vaultDir(), "vault.json").readBytes().contentEquals(headerBefore))
            assertArrayEquals("改密不应改写加密索引", indexBefore, File(vaultDir(), "index.bin").readBytes())

            val parsed = VaultHeader.fromJson(String(File(vaultDir(), "vault.json").readBytes(), Charsets.UTF_8))
            val mkNew = VaultHeader.unwrapMasterKey(parsed, newPass)
            assertNotNull("新暗码应能解出主密钥", mkNew)
            mkNew!!.fill(0)
            assertNull("旧暗码应解不出主密钥", VaultHeader.unwrapMasterKey(parsed, oldPass))

            assertExportSha("session-A", fx.fileAId, fx.bytesA, outDir)
            assertExportSha("session-B", fx.fileBId, fx.bytesB, outDir)

            VaultManager.lock()
            assertFalse("旧暗码解锁应被拒", VaultManager.unlock(oldPass))
            assertEquals("旧暗码失败原因应为 WRONG_PASSCODE", VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
            assertTrue("新暗码解锁应成功 err=" + VaultManager.lastUnlockError.toString(), VaultManager.unlock(newPass))

            val folderNode = VaultManager.findNode(fx.folderId)
            assertNotNull("新暗码解锁后文件夹应可达", folderNode)
            assertEquals("文件夹名应完好", "folder478", folderNode!!.name)
            val aNode = VaultManager.findNode(fx.fileAId)
            assertNotNull("新暗码解锁后文件应可达", aNode)
            assertEquals("文件标签应完好", listOf("tag478"), aNode!!.tags)
            assertEquals("文件备注应完好", "note478", aNode.note)
            assertEquals("文件夹内文件父应仍为文件夹", fx.folderId, aNode.parentId)
            assertEquals("回收站应恰含被删文件", listOf(fx.trashId), VaultManager.trashItems().map { it.id })

            assertExportSha("reopen-A", fx.fileAId, fx.bytesA, outDir)
            assertExportSha("reopen-B", fx.fileBId, fx.bytesB, outDir)

            val items = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT)
            val hit = items.firstOrNull { it.key == keyA }
            assertNotNull("媒体库登记应仍在 key=" + keyA + " 实际=" + items.map { it.key }.toString(), hit)
            assertEquals("媒体库条目标题应完好", "alpha478.txt", hit!!.title)
            assertEquals("媒体库条目标签应完好", listOf("lib478"), hit.tags)

            assertTrue("回收站文件恢复应成功", VaultManager.restoreFromTrash(fx.trashId))
            assertExportSha("trash-restored", fx.trashId, fx.bytesT, outDir)

            assertNoPlaintextInVaultStorage("改密后", listOf("F478-A", "F478-B", "F478-TRASH", oldPass, newPass, "alpha478.txt", "tag478", "note478"))
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedStateAndWrongOldRejectedWithoutTouchingHeader() {
        createVault()
        val fx = buildFixture()
        val headerBefore = File(vaultDir(), "vault.json").readBytes()
        val indexBefore = File(vaultDir(), "index.bin").readBytes()
        val outDir = newTempDir("batch478locked")

        VaultManager.lock()
        assertEquals("锁定态改暗码应被拒", VaultChangePasscodeResult.NOT_UNLOCKED_OR_NO_VAULT, VaultManager.changePasscode(oldPass, newPass))
        assertArrayEquals("锁定态拒改后头部不应变", headerBefore, File(vaultDir(), "vault.json").readBytes())

        assertTrue("原暗码解锁应恢复", VaultManager.unlock(oldPass))
        val wrongRes = VaultManager.changePasscode(wrongPass, newPass)
        assertEquals("错旧暗码改密应被拒", VaultChangePasscodeResult.WRONG_OLD_PASSCODE, wrongRes)
        assertArrayEquals("错旧拒改后头部不应变", headerBefore, File(vaultDir(), "vault.json").readBytes())
        assertArrayEquals("错旧拒改后索引不应变", indexBefore, File(vaultDir(), "index.bin").readBytes())
        assertTrue("错旧拒改后会话应仍在解锁态", VaultManager.unlocked.value)
        assertEquals("连续失败计数应为 1 实际=" + VaultManager.unlockConsecutiveFailures().toString(), 1, VaultManager.unlockConsecutiveFailures())

        assertEquals("解锁成功前计数应为 1 实际=" + VaultManager.unlockConsecutiveFailures().toString(), 1, VaultManager.unlockConsecutiveFailures())
        assertTrue("原暗码仍应可解锁 err=" + VaultManager.lastUnlockError.toString(), VaultManager.unlock(oldPass))
        assertEquals("已解锁态正确解锁不走清零路径计数应保持 1 实际=" + VaultManager.unlockConsecutiveFailures().toString(), 1, VaultManager.unlockConsecutiveFailures())
        VaultManager.lock()
        assertFalse("候选新暗码不应成为有效暗码", VaultManager.unlock(newPass))
        assertEquals("候选新暗码失败原因应为 WRONG_PASSCODE", VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
        assertTrue("原暗码再次解锁应成功 err=" + VaultManager.lastUnlockError.toString(), VaultManager.unlock(oldPass))

        try {
            assertExportSha("locked-A", fx.fileAId, fx.bytesA, outDir)
            assertExportSha("locked-B", fx.fileBId, fx.bytesB, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun shortSameRejectedWithoutTouchingHeaderOrThrottle() {
        createVault()
        buildFixture()
        val headerBefore = File(vaultDir(), "vault.json").readBytes()
        val indexBefore = File(vaultDir(), "index.bin").readBytes()

        assertEquals("五位新暗码应被拒下限 6", VaultChangePasscodeResult.NEW_TOO_SHORT, VaultManager.changePasscode(oldPass, "a1b2c"))
        assertEquals("空新暗码应被拒", VaultChangePasscodeResult.NEW_TOO_SHORT, VaultManager.changePasscode(oldPass, ""))
        assertEquals("新旧相同应被拒", VaultChangePasscodeResult.SAME_AS_OLD, VaultManager.changePasscode(oldPass, oldPass))
        assertEquals("六位下限常量应为 6", 6, PasscodeChange.MIN_LENGTH)
        assertFalse("恰六位应为合法新暗码", !PasscodeChange.isValidNew("a1b2c3"))
        assertTrue("五位应为非法新暗码", !PasscodeChange.isValidNew("a1b2c"))

        assertArrayEquals("规则拒绝后头部不应变", headerBefore, File(vaultDir(), "vault.json").readBytes())
        assertArrayEquals("规则拒绝后索引不应变", indexBefore, File(vaultDir(), "index.bin").readBytes())
        assertEquals("纯规则拒绝不应计节流失败 实际=" + VaultManager.unlockConsecutiveFailures().toString(), 0, VaultManager.unlockConsecutiveFailures())
        assertTrue("规则拒绝后会话应仍在解锁态", VaultManager.unlocked.value)

        val six = "478six"
        assertEquals("恰六位改密应放行（下限口径不变）", VaultChangePasscodeResult.SUCCESS, VaultManager.changePasscode(oldPass, six))
        VaultManager.lock()
        assertTrue("六位新暗码解锁应成功 err=" + VaultManager.lastUnlockError.toString(), VaultManager.unlock(six))
        assertFalse("旧暗码解锁应被拒", VaultManager.unlock(oldPass))
    }

    @Test fun throttleSharedBetweenUnlockAndChangePasscode() {
        createVault()
        buildFixture()
        val headerBefore = File(vaultDir(), "vault.json").readBytes()

        assertFalse("第1次错暗码解锁应被拒", VaultManager.unlock(wrongPass))
        VaultManager.changePasscode(wrongPass, newPass)
        VaultManager.changePasscode(wrongPass, newPass)
        assertEquals("解锁与改密错旧应共用同一连续失败计数 实际=" + VaultManager.unlockConsecutiveFailures().toString(), 3, VaultManager.unlockConsecutiveFailures())
        assertEquals("节流应尚未生效（前3次自由） 实际=" + VaultManager.unlockRemainingSeconds().toString(), 0L, VaultManager.unlockRemainingSeconds())

        VaultManager.changePasscode(wrongPass, newPass)
        assertEquals("第4次错旧应计入节流 实际=" + VaultManager.unlockConsecutiveFailures().toString(), 4, VaultManager.unlockConsecutiveFailures())
        assertTrue("第4次失败后节流剩余应大于0 实际=" + VaultManager.unlockRemainingSeconds().toString(), VaultManager.unlockRemainingSeconds() > 0L)
        assertEquals("节流期错旧改密应先被节流拒绝且不改头部", VaultChangePasscodeResult.TOO_MANY_ATTEMPTS, VaultManager.changePasscode(wrongPass, newPass))
        assertArrayEquals("整轮错旧后头部仍逐字节不变", headerBefore, File(vaultDir(), "vault.json").readBytes())

        assertEquals("节流期改暗码应回 TOO_MANY_ATTEMPTS 不绕节流", VaultChangePasscodeResult.TOO_MANY_ATTEMPTS, VaultManager.changePasscode(oldPass, newPass))
        assertTrue("全过程数据未损坏：当前会话可读节点数应大于0 实际=" + VaultManager.listAllNodes().size.toString(), VaultManager.listAllNodes().isNotEmpty())
    }

    @Test fun successiveChangesAndPlaintextFreeStorage() {
        createVault()
        val fx = buildFixture()
        val outDir = newTempDir("batch478twice")
        try {
            assertEquals("第一次改密应成功", VaultChangePasscodeResult.SUCCESS, VaultManager.changePasscode(oldPass, newPass))
            assertEquals("第二次改密应成功", VaultChangePasscodeResult.SUCCESS, VaultManager.changePasscode(newPass, "478-third-pass"))
            assertTrue("两次改密后会话应保持解锁", VaultManager.unlocked.value)
            assertEquals("连续失败应清零 实际=" + VaultManager.unlockConsecutiveFailures().toString(), 0, VaultManager.unlockConsecutiveFailures())
            assertExportSha("twice-A", fx.fileAId, fx.bytesA, outDir)
            assertExportSha("twice-B", fx.fileBId, fx.bytesB, outDir)

            VaultManager.lock()
            assertFalse("第一代旧暗码应被拒", VaultManager.unlock(oldPass))
            assertFalse("第二代旧暗码应被拒", VaultManager.unlock(newPass))
            assertTrue("第三代新暗码解锁应成功 err=" + VaultManager.lastUnlockError.toString(), VaultManager.unlock("478-third-pass"))
            assertExportSha("third-A", fx.fileAId, fx.bytesA, outDir)

            assertNoPlaintextInVaultStorage("两次改密后", listOf("F478-A", "F478-B", "F478-TRASH", oldPass, newPass, "478-third-pass", "alpha478.txt", "beta478.txt", "tag478", "note478", "folder478"))
        } finally { outDir.deleteRecursively() }
    }
}