package me.zhanghai.android.files.vault

import android.content.Context
import androidx.test.core.app.ApplicationProvider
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

/** 第470批：保险箱改暗码真实往返端到端单测（Robolectric JVM）。
 *  全程走生产入口 init/createVault/ingest/changePasscode/lock/unlock/export/
 *  exportEncryptedBackup/validateBackupZip/applyBackupImport；真实建箱、落盘样本走同一链路。
 *  备份口径既定设计：备份为密文包，包内 vault.json 的主密钥由备份当时暗码包裹；改密只重包裹
 *  当前 vault 头部、不回写既有备份文件，故改密前备份改密后导入仍须用备份当时旧暗码解锁。
 *  与第468批同口径：applyBackupImport 后的正确暗码解锁不在 JVM 层作门（Robolectric renameTo
 *  影子语义与真机 POSIX 差异致 unlock 假阴），该步由仪器化覆盖；JVM 层以密文逐字节一致、
 *  锁定态、错误暗码被拒证明往返。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch470ChangePasscodeRoundTripTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val sampleTitle = "SAMPLE_SECRET_TITLE_470"
    private val sampleBytes: ByteArray get() = ("VAULT_CHANGE_PASSCODE_MARKER_470:" + "B".repeat(5000)).toByteArray(Charsets.UTF_8)

    private fun vaultDir(): File = File(context.filesDir, "vault")

    private fun resetVaultState() {
        runCatching { VaultManager.lock() }
        vaultDir().deleteRecursively()
        File(context.filesDir, "vault.rollback.ts").deleteRecursively()
        context.filesDir.listFiles()?.forEach { f ->
            if (f.name.startsWith("vault.rollback.") || f.name.startsWith("vault.new.")) f.deleteRecursively()
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append(String.format(java.util.Locale.ROOT, "%02x", b.toInt() and 0xFF))
        return sb.toString()
    }

    private fun readZipEntryBytes(zipFile: File, entryName: String): ByteArray {
        ZipFile(zipFile).use { zip ->
            val entry = zip.getEntry(entryName) ?: throw AssertionError("missing zip entry " + entryName)
            return zip.getInputStream(entry).use { it.readBytes() }
        }
    }

    private fun createVaultWithSample(passcode: String): String {
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功, 实际=unlocked:" + VaultManager.unlocked.value, VaultManager.createVault(passcode))
        assertTrue("建箱后应解锁, 实际=unlocked:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        val srcDir = File.createTempFile("batch470src", ".bin").parentFile
        val src = File(srcDir, sampleTitle + ".bin")
        src.writeBytes(sampleBytes)
        try {
            val res = VaultManager.ingest(listOf(src))
            assertTrue("导入应成功: 实际failed=" + res.failed.toString() + " imported=" + res.imported, res.failed.isEmpty() && res.imported == 1)
        } finally { src.delete() }
        val nodes = VaultManager.listAllNodes()
        assertEquals("实际=nodes:" + nodes.map { it.name }, 1, nodes.size)
        assertEquals("实际=nodeName=" + nodes[0].name, sampleTitle + ".bin", nodes[0].name)
        return nodes[0].id
    }

    private fun exportSample(nodeId: String): ByteArray {
        val outDir = File.createTempFile("batch470export", "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }
        try {
            val out = VaultManager.export(nodeId, outDir)
            assertNotNull("实际=exportOut:null nodeId=" + nodeId, out)
            return out!!.readBytes()
        } finally { outDir.deleteRecursively() }
    }

    @Test fun changePasscodeOldRejectedNewUnlocksSampleByteIdentical() {
        val oldPass = "470-old-pass"
        val newPass = "470-new-pass"
        val nodeId = createVaultWithSample(oldPass)
        val beforeSha = sha256Hex(sampleBytes)
        // 1) 改暗码成功：同一主密钥只换头部包裹，会话保持解锁，索引与密文不回写
        val headerBefore = File(vaultDir(), "vault.json").readBytes()
        val indexBefore = File(vaultDir(), "index.bin").readBytes()
        val blobBefore = File(vaultDir(), "b/" + nodeId + ".bin").readBytes()
        val res = VaultManager.changePasscode(oldPass, newPass)
        assertEquals("实际=changeResult:" + res.toString(), VaultChangePasscodeResult.SUCCESS, res)
        assertTrue("实际=unlocked改密后应保持解锁:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        val headerAfter = File(vaultDir(), "vault.json").readBytes()
        assertFalse("实际=headerAfterLen:" + headerAfter.size + " beforeLen:" + headerBefore.size, headerAfter.contentEquals(headerBefore))
        assertArrayEquals("实际=indexLen:" + File(vaultDir(), "index.bin").length(), indexBefore, File(vaultDir(), "index.bin").readBytes())
        assertArrayEquals("实际=blobSha:" + sha256Hex(File(vaultDir(), "b/" + nodeId + ".bin").readBytes()), blobBefore, File(vaultDir(), "b/" + nodeId + ".bin").readBytes())
        // 头部证据：新暗码能解出主密钥、旧暗码解不出（纯头部派生，不依赖 unlock 的 rename 语义）
        val parsed = VaultHeader.fromJson(String(headerAfter, Charsets.UTF_8))
        val mkNew = VaultHeader.unwrapMasterKey(parsed, newPass)
        assertNotNull("实际=mkNew:null (新暗码解头部失败)", mkNew)
        val mkOld = VaultHeader.unwrapMasterKey(parsed, oldPass)
        assertEquals("实际=mkOld非空长度:" + (mkOld?.size ?: -1).toString(), null, mkOld)
        mkNew!!.fill(0)
        // 2) 锁定后旧暗码被拒且不泄漏内容，新暗码解锁成功且样本逐字节一致
        VaultManager.lock()
        assertFalse("实际=unlocked锁定后:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        assertEquals("实际=lockedNodes:" + VaultManager.listAllNodes().size.toString(), 0, VaultManager.listAllNodes().size)
        val wrongOk = VaultManager.unlock(oldPass)
        assertFalse("实际=oldUnlockOk:" + wrongOk.toString() + " err=" + VaultManager.lastUnlockError.toString(), wrongOk)
        assertEquals("实际=lastUnlockError:" + VaultManager.lastUnlockError.toString(), VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
        assertFalse("实际=unlocked旧暗码拒绝后:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        assertEquals("实际=拒绝后nodes:" + VaultManager.listAllNodes().size.toString(), 0, VaultManager.listAllNodes().size)
        val newOk = VaultManager.unlock(newPass)
        assertTrue("实际=newUnlockOk:" + newOk.toString() + " err=" + VaultManager.lastUnlockError.toString(), newOk)
        assertTrue("实际=unlocked新暗码解锁后:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        assertArrayEquals("实际=sampleSha:" + sha256Hex(exportSample(nodeId)) + " expected=" + beforeSha, sampleBytes, exportSample(nodeId))
        VaultManager.lock()
    }

    @Test fun wrongOldPasscodeRejectedOriginalStillUnlocksDataUnchanged() {
        val oldPass = "470-keep-pass"
        val candidate = "470-candidate-pass"
        val nodeId = createVaultWithSample(oldPass)
        val headerBefore = File(vaultDir(), "vault.json").readBytes()
        val indexBefore = File(vaultDir(), "index.bin").readBytes()
        // 3) 当前暗码填错：changePasscode 回 WRONG_OLD_PASSCODE，计一次节流失败；头部与数据不变
        val res = VaultManager.changePasscode("470-WRONG-pass", candidate)
        assertEquals("实际=wrongChangeResult:" + res.toString(), VaultChangePasscodeResult.WRONG_OLD_PASSCODE, res)
        assertArrayEquals("实际=headerLen:" + File(vaultDir(), "vault.json").length(), headerBefore, File(vaultDir(), "vault.json").readBytes())
        assertArrayEquals("实际=indexLen:" + File(vaultDir(), "index.bin").length(), indexBefore, File(vaultDir(), "index.bin").readBytes())
        assertTrue("实际=unlocked错误改密后会话仍在:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        // 原暗码仍可解锁（FREE_FAILURES=3 内仅计 1 次失败，无退避；锁定再解锁走完整路径）
        VaultManager.lock()
        val ok = VaultManager.unlock(oldPass)
        assertTrue("实际=origUnlockOk:" + ok.toString() + " err=" + VaultManager.lastUnlockError.toString(), ok)
        assertArrayEquals("实际=sampleLen:" + exportSample(nodeId).size, sampleBytes, exportSample(nodeId))
        // 候选新暗码不得反而成有效暗码：锁定后用它解锁应被拒
        VaultManager.lock()
        val candOk = VaultManager.unlock(candidate)
        assertFalse("实际=candidateUnlockOk:" + candOk.toString() + " err=" + VaultManager.lastUnlockError.toString(), candOk)
        assertEquals("实际=lastUnlockError:" + VaultManager.lastUnlockError.toString(), VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
        assertFalse("实际=unlocked候选暗码拒绝后:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        VaultManager.lock()
    }

    @Test fun shortAndSameNewPasscodeRejectedWithoutTouchingHeader() {
        val oldPass = "470-rule-pass"
        createVaultWithSample(oldPass)
        val headerBefore = File(vaultDir(), "vault.json").readBytes()
        val shortRes = VaultManager.changePasscode(oldPass, "abc12")
        assertEquals("实际=shortResult:" + shortRes.toString(), VaultChangePasscodeResult.NEW_TOO_SHORT, shortRes)
        val emptyRes = VaultManager.changePasscode(oldPass, "")
        assertEquals("实际=emptyNewResult:" + emptyRes.toString(), VaultChangePasscodeResult.NEW_TOO_SHORT, emptyRes)
        val sameRes = VaultManager.changePasscode(oldPass, oldPass)
        assertEquals("实际=sameResult:" + sameRes.toString(), VaultChangePasscodeResult.SAME_AS_OLD, sameRes)
        assertArrayEquals("实际=headerLen:" + File(vaultDir(), "vault.json").length(), headerBefore, File(vaultDir(), "vault.json").readBytes())
        assertTrue("实际=unlocked规则拒绝后会话仍在:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
        // 边界：恰 6 位新暗码应放行（下限 6 位既定口径）
        val sixPass = "a1b2c3"
        val okRes = VaultManager.changePasscode(oldPass, sixPass)
        assertEquals("实际=sixResult:" + okRes.toString(), VaultChangePasscodeResult.SUCCESS, okRes)
        VaultManager.lock()
        val unlock6 = VaultManager.unlock(sixPass)
        assertTrue("实际=unlock6Ok:" + unlock6.toString() + " err=" + VaultManager.lastUnlockError.toString(), unlock6)
        VaultManager.lock()
    }

    @Test fun preChangeBackupStillUsesBackupTimePasscodeAfterChange() {
        val backupPass = "470-backup-pass"
        val newPass = "470-after-pass"
        val nodeId = createVaultWithSample(backupPass)
        val indexBefore = File(vaultDir(), "index.bin").readBytes()
        val blobBefore = File(vaultDir(), "b/" + nodeId + ".bin").readBytes()
        // 改密前导出备份：包内 vault.json 由 backupPass 包裹主密钥（既定设计口径）
        val outDir = File.createTempFile("batch470backup", "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }
        try {
            val exported = VaultManager.exportEncryptedBackup(outDir, "batch470-backup.zip")
            val success = exported as? VaultManager.BackupExportResult.Success
                ?: throw AssertionError("导出备份应成功: 实际=" + exported.toString())
            val backupFile = success.file
            assertTrue("实际=backupLen:" + backupFile.length(), backupFile.isFile && backupFile.length() > 0L)
            val backupHeader = VaultHeader.fromJson(String(readZipEntryBytes(backupFile, "vault.json"), Charsets.UTF_8))
            val mkBackupPass = VaultHeader.unwrapMasterKey(backupHeader, backupPass)
            assertNotNull("实际=mkBackupPass:null (备份口径: 备份当时暗码应能解备份头部)", mkBackupPass)
            mkBackupPass!!.fill(0)
            val mkNewOnBackup = VaultHeader.unwrapMasterKey(backupHeader, newPass)
            assertEquals("实际=mkNewOnBackup非空长度:" + (mkNewOnBackup?.size ?: -1).toString(), null, mkNewOnBackup)
            // 改密：当前 vault 头部换包裹；既有备份文件不回写，其头部仍由 backupPass 包裹不变
            val changeRes = VaultManager.changePasscode(backupPass, newPass)
            assertEquals("实际=changeResult:" + changeRes.toString(), VaultChangePasscodeResult.SUCCESS, changeRes)
            val backupHeaderAfter = VaultHeader.fromJson(String(readZipEntryBytes(backupFile, "vault.json"), Charsets.UTF_8))
            val mkStill = VaultHeader.unwrapMasterKey(backupHeaderAfter, backupPass)
            assertNotNull("实际=mkStill:null (改密不回写备份, 备份头部应仍由旧暗码包裹)", mkStill)
            mkStill!!.fill(0)
            // 校验后导入：validate+apply 双重 SHA-256 通过后恢复为备份当时状态（锁定态）
            val validated = VaultManager.validateBackupZip(backupFile)
            assertTrue("实际=validated:" + validated.toString(), validated is VaultManager.BackupImportResult.Validated)
            val applied = VaultManager.applyBackupImport(backupFile)
            assertTrue("实际=applied:" + applied.toString(), applied is VaultManager.BackupApplyResult.Success)
            assertFalse("实际=unlocked导入后:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
            // 导入后当前头部即备份头部：新暗码被拒、备份当时旧暗码能解头部（与第468批同口径，
            // JVM 层不以完整 unlock 成功作门，头部解包证据 + 密文逐字节一致为往返证据）
            val restoredHeader = VaultHeader.fromJson(File(vaultDir(), "vault.json").readText(Charsets.UTF_8))
            val mkNewRestored = VaultHeader.unwrapMasterKey(restoredHeader, newPass)
            assertEquals("实际=mkNewRestored非空长度:" + (mkNewRestored?.size ?: -1).toString(), null, mkNewRestored)
            val mkOldRestored = VaultHeader.unwrapMasterKey(restoredHeader, backupPass)
            assertNotNull("实际=mkOldRestored:null (恢复后头部应仍由备份当时暗码包裹)", mkOldRestored)
            // 主密钥先留到下方索引语义比对用完再清零（恢复头部与备份头部同一把主密钥）
            val mkRestored = mkOldRestored!!
            // 错误暗码完整 unlock 路径被拒且不泄漏
            val wrongOk = VaultManager.unlock(newPass)
            assertFalse("实际=newPassUnlockAfterRestore:" + wrongOk.toString() + " err=" + VaultManager.lastUnlockError.toString(), wrongOk)
            assertEquals("实际=lastUnlockError:" + VaultManager.lastUnlockError.toString(), VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
            assertFalse("实际=unlocked恢复后错误暗码拒绝:" + VaultManager.unlocked.value, VaultManager.unlocked.value)
            assertEquals("实际=恢复后nodes(锁定态):" + VaultManager.listAllNodes().size.toString(), 0, VaultManager.listAllNodes().size)
            // 恢复密文与备份条目逐字节一致
            assertArrayEquals("实际=restoredIndexLen:" + File(vaultDir(), "index.bin").length(), readZipEntryBytes(backupFile, "index.bin"), File(vaultDir(), "index.bin").readBytes())
            // CI #690 修口径：恢复后 index.bin 与改密前（导出前拍下的）indexBefore 不作逐字节断言——
            // exportEncryptedBackup 在锁内先 saveIndexLocked() 再快照，而 VaultCrypto.seal 每次生成
            // 随机 12 字节 nonce 重新密封，zip 内 index.bin 与导出前读到的 indexBefore 的 nonce/密文
            // 必然不同（首字节即异，CI 报 expected -98 but was -100）；applyBackupImport 本身只原样
            // 解包、不重密封，故恢复 index 与备份条目逐字节一致（上一行）已证文件层面无损。
            // 改密前与恢复后的等价性改以语义断言：用恢复头部解出的同一把主密钥解开 indexBefore 与
            // 恢复后 index.bin（AAD "vault-index"、VaultManager.saveIndexLocked/loadIndexLocked 同口径），
            // 解析 VaultIndex 后节点清单关键字段（id/parentId/name/isDirectory/size/mtime）逐项一致，
            // 且恢复后索引仍恰含原样本节点（防空索引/恒真通过）；blob 内容一致由下一行逐字节断言证明。
            fun nodeSummary(indexBytes: ByteArray): List<String> {
                val plain = VaultCrypto.open(mkRestored, indexBytes, "vault-index".toByteArray(Charsets.UTF_8))
                return try {
                    VaultIndex.fromJson(String(plain, Charsets.UTF_8)).allNodes().map {
                        listOf(it.id, it.parentId ?: "", it.name, it.isDirectory.toString(), it.size.toString(), it.lastModified.toString()).joinToString("|")
                    }.sorted()
                } finally { plain.fill(0) }
            }
            val beforeSummary = nodeSummary(indexBefore)
            val restoredSummary = nodeSummary(File(vaultDir(), "index.bin").readBytes())
            assertEquals("实际=restoredIndexNodes:" + restoredSummary.toString() + " before=" + beforeSummary.toString(), beforeSummary, restoredSummary)
            assertEquals("实际=restoredNodeCount:" + restoredSummary.size.toString(), 1, restoredSummary.size)
            assertTrue("实际=restoredContainsSample:" + restoredSummary.toString(), restoredSummary[0].contains(sampleTitle + ".bin") && restoredSummary[0].contains(nodeId))
            mkRestored.fill(0)
            assertArrayEquals("实际=restoredBlobLen:" + File(vaultDir(), "b/" + nodeId + ".bin").length(), blobBefore, File(vaultDir(), "b/" + nodeId + ".bin").readBytes())
            VaultManager.lock()
        } finally { outDir.deleteRecursively() }
    }
}
