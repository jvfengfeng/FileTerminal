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
import java.util.zip.ZipInputStream

/** 第468批：保险箱加密备份真实文件往返端到端单测（Robolectric JVM）。
 *  全程走生产入口 VaultManager.init / createVault / ingest / exportEncryptedBackup /
 *  validateBackupZip / applyBackupImport / unlock / export，不手造备份包。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch468VaultBackupRoundTripTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val sampleTitle = "SAMPLE_SECRET_TITLE_467468"
    private val sampleBytes: ByteArray get() = ("VAULT_ROUNDTRIP_MARKER_468:" + "A".repeat(5000)).toByteArray(Charsets.UTF_8)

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

    private fun containsBytes(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return true
        }
        return false
    }

    private fun readZipEntryBytes(zipFile: File, entryName: String): ByteArray {
        ZipFile(zipFile).use { zip ->
            val entry = zip.getEntry(entryName) ?: throw AssertionError("missing zip entry " + entryName)
            return zip.getInputStream(entry).use { it.readBytes() }
        }
    }

    private fun createVaultWithSample(passcode: String): File {
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功", VaultManager.createVault(passcode))
        assertTrue("建箱后应解锁", VaultManager.unlocked.value)
        val srcDir = File.createTempFile("batch468src", ".bin").parentFile
        val src = File(srcDir, sampleTitle + ".bin")
        src.writeBytes(sampleBytes)
        try {
            val res = VaultManager.ingest(listOf(src))
            assertTrue("导入应成功: " + res.failed, res.failed.isEmpty() && res.imported == 1)
            return src
        } finally { src.delete() }
    }

    @Test fun backupRoundTripBytesAndNoPlainTitleLeak() {
        val passcode = "468-pass-abc"
        createVaultWithSample(passcode)
        val outDir = File.createTempFile("batch468out", "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }
        try {
            val exported = VaultManager.exportEncryptedBackup(outDir, "batch468-backup.zip")
            val success = exported as? VaultManager.BackupExportResult.Success
                ?: throw AssertionError("导出备份应成功: " + exported.toString())
            val backupFile = success.file
            assertTrue(backupFile.isFile && backupFile.length() > 0L)
            // 备份密文不含样本标题明文（标题只在加密 index.bin 内）
            val backupBytes = backupFile.readBytes()
            assertFalse("备份文件不得含标题明文", containsBytes(backupBytes, sampleTitle.toByteArray(Charsets.UTF_8)))
            // 解包后逐条目与当前 vault 明文源一致：manifest 校验先行，再走 apply 导入到新位置
            val validated = VaultManager.validateBackupZip(backupFile)
            assertTrue("校验备份应通过: " + validated.toString(), validated is VaultManager.BackupImportResult.Validated)
            val applied = VaultManager.applyBackupImport(backupFile)
            assertTrue("应用备份导入应成功: " + applied.toString(), applied is VaultManager.BackupApplyResult.Success)
            assertFalse("导入后保持锁定", VaultManager.unlocked.value)
            // 错误暗码被拒且不产生半成品登记（节点数不变、无解锁态）
            val nodesBefore = (vaultDir().listFiles { f -> f.isFile && f.name.endsWith(".bin") }?.size ?: 0)
            assertFalse("错误暗码不得解锁", VaultManager.unlock("468-pass-WRONG"))
            assertEquals(VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
            assertFalse(VaultManager.unlocked.value)
            assertEquals(nodesBefore, vaultDir().listFiles { f -> f.isFile && f.name.endsWith(".bin") }?.size ?: 0)
            // 正确暗码恢复并导出原文件逐字节一致
            VaultManager.lock()
            assertTrue("正确暗码应解锁", VaultManager.unlock(passcode))
            val nodes = VaultManager.listAllNodes()
            assertEquals(1, nodes.size)
            val node = nodes[0]
            assertEquals(sampleTitle + ".bin", node.name)
            val restoreDir = File.createTempFile("batch468restore", "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }
            try {
                val outFile = VaultManager.export(node.id, restoreDir)
                assertNotNull("导出节点应成功", outFile)
                assertArrayEquals(sampleBytes, outFile!!.readBytes())
            } finally { restoreDir.deleteRecursively() }
            // 解包出的 index.bin 与 vault.json 亦不得含标题明文（双保险断言）
            val indexBytes = readZipEntryBytes(backupFile, "index.bin")
            assertFalse(containsBytes(indexBytes, sampleTitle.toByteArray(Charsets.UTF_8)))
            val headerBytes = readZipEntryBytes(backupFile, "vault.json")
            assertFalse(containsBytes(headerBytes, sampleTitle.toByteArray(Charsets.UTF_8)))
            VaultManager.lock()
        } finally { outDir.deleteRecursively() }
    }

    @Test fun truncatedAndCorruptBackupRejectedWithCategory() {
        // 非 zip 文件：validate 应回 Failed 并透出类别文案，不抛异常崩溃
        val bad = File.createTempFile("batch468bad", ".zip")
        bad.writeBytes(byteArrayOf(80, 75, 3, 4, 1, 2, 3))
        try {
            val res = VaultManager.validateBackupZip(bad)
            val failed = res as? VaultManager.BackupImportResult.Failed ?: throw AssertionError("坏备份应被拒: " + res.toString())
            assertTrue("错误文案应透出类别: " + failed.message, failed.message.contains("无法读取") || failed.message.contains("清单") || failed.message.contains("损坏") || failed.message.contains("zip"))
            val applied = VaultManager.applyBackupImport(bad)
            val applyFailed = applied as? VaultManager.BackupApplyResult.Failed ?: throw AssertionError("坏备份导入应失败: " + applied.toString())
            assertTrue(applyFailed.message.isNotBlank())
            assertTrue("坏备份不得留下半成品登记", !vaultDir().exists() || File(vaultDir(), "vault.new.marker").exists() || (vaultDir().listFiles()?.toList() ?: emptyList()).all { it.name in setOf("throttle.json", "unlock_log.json") || !it.name.endsWith(".new") })
        } finally { bad.delete() }
        // 截断的合法 zip：删去末尾破坏中央目录，校验仍应 Failed 不崩溃
        val good = File.createTempFile("batch468trunc", ".zip")
        java.util.zip.ZipOutputStream(good.outputStream()).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("vault.json")); zos.write(byteArrayOf(1, 2, 3)); zos.closeEntry()
            zos.putNextEntry(java.util.zip.ZipEntry("manifest.json")); zos.write(VaultBackupRules.manifestToJson(VaultBackupRules.Manifest(1, 1L, 1, 3L, listOf(VaultBackupRules.EntryInfo("vault.json", 3L, sha256Hex(byteArrayOf(1, 2, 3)))))).toByteArray(Charsets.UTF_8)); zos.closeEntry()
        }
        val truncated = File.createTempFile("batch468trunc2", ".zip")
        try {
            val bytes = good.readBytes()
            truncated.writeBytes(bytes.copyOf((bytes.size * 2) / 3))
            val res2 = VaultManager.validateBackupZip(truncated)
            val failed2 = res2 as? VaultManager.BackupImportResult.Failed ?: throw AssertionError("截断备份应被拒: " + res2.toString())
            assertTrue("截断错误应透出类别: " + failed2.message, failed2.message.isNotBlank())
        } finally { good.delete(); truncated.delete() }
    }

    @Test fun zipEntryStreamReadableAfterExport() {
        // 流式再读一遍导出 zip：条目集恰为 manifest 自身加 header/index 与单 blob，无多余明文条目
        val passcode = "468-pass-xyz"
        createVaultWithSample(passcode)
        val outDir = File.createTempFile("batch468out2", "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }
        try {
            val exported = VaultManager.exportEncryptedBackup(outDir, "batch468-backup2.zip")
            val success = exported as? VaultManager.BackupExportResult.Success ?: throw AssertionError("导出应成功")
            val names = ArrayList<String>()
            ZipInputStream(success.file.inputStream()).use { zis ->
                var e = zis.nextEntry
                while (e != null) { names.add(e.name); zis.readBytes(); e = zis.nextEntry }
            }
            assertTrue(names.contains("manifest.json"))
            assertTrue(names.contains("vault.json"))
            assertTrue(names.contains("index.bin"))
            assertEquals(1, names.count { it.startsWith("b/") })
            assertEquals(4, names.size)
            assertFalse(names.any { it.contains(sampleTitle) })
            VaultManager.lock()
        } finally { outDir.deleteRecursively() }
    }
}
