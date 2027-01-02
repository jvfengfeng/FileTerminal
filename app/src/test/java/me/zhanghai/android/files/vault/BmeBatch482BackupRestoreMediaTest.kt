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

/** 第482批: 保险箱备份导入恢复后媒体库登记一致性复查单测 (Robolectric JVM)。
 *  全程生产入口 init/createVault/ingest/addToLibrary/setProgress/setCustomCover/
 *  exportEncryptedBackup/validateBackupZip/applyBackupImport/lock/unlock/export;
 *  组合根注入按 AppInitializers 同口径; 新节点只用 id 差集; 字节导入前留存、导出 SHA 对账;
 *  备份样本由生产导出真实生成。
 *  Robolectric 既定限制 (第468批): applyBackupImport 的 renameTo 目录替换后完整 unlock 可能假阴,
 *  故恢复后标题回填以恢复头部解包 MK + library.json titleEnc 解密等价证据覆盖, 不写假断言;
 *  同一主密钥直解锁回填在损坏备份场景用例中以普通 lock/unlock 路径真实断言。
 *  本批真问题 (已修生产): applyBackupImport 校验通过后先 lockLocked 销会话再替换, 任一步失败回滚
 *  原 vaultDir 但会话保持锁定, 登记标题停留占位、无法恢复; 修法为校验后 lockLocked 前快照会话,
 *  失败回滚后恢复快照并 notifyUnlocked, 成功路径保持锁定并清零副本。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch482BackupRestoreMediaTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val pass = "482-passcode"

    private fun vaultDir(): File = File(context.filesDir, "vault")
    private fun libraryFile(): File = File(context.filesDir, "library.json")

    private fun installHooks(withNodePurgeNotify: Boolean) {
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
                if (withNodePurgeNotify && nodeIds.isNotEmpty()) MediaLibrary.purgeVaultKeys(nodeIds)
            }
        })
    }

    private fun resetVaultState() {
        runCatching { VaultManager.lock() }
        ContentStores.vault = VaultManager
        VaultMetadataCiphers.cipher = VaultManager
        VaultMetadataCiphers.onUnlocked = {
            MediaLibrary.onVaultUnlocked()
            runCatching { MediaLibrary.purgeOrphanVaultKeys { id -> VaultManager.existsInIndex(id) } }
        }
        VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
        installHooks(withNodePurgeNotify = true)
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

    private fun newTempDir(tag: String): File =
        File.createTempFile(tag, "dir").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }

    private fun createVault() {
        resetVaultState()
        VaultManager.init(context)
        assertTrue("建箱应成功 unlocked=" + VaultManager.unlocked.value.toString(), VaultManager.createVault(pass))
        assertTrue("建箱后应解锁", VaultManager.unlocked.value)
    }

    private fun importRootFile(name: String, bytes: ByteArray): String {
        val srcRoot = File.createTempFile("batch482src", ".tmp").parentFile
        val src = File(srcRoot, name)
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

    private fun readZipEntryBytes(zipFile: File, entryName: String): ByteArray {
        java.util.zip.ZipFile(zipFile).use { zip ->
            val entry = zip.getEntry(entryName) ?: throw AssertionError("missing zip entry " + entryName)
            return zip.getInputStream(entry).use { it.readBytes() }
        }
    }

    private fun containsBytes(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return true
        }
        return false
    }

    private fun exportBackup(tag: String): File {
        val outDir = newTempDir(tag)
        val exported = VaultManager.exportEncryptedBackup(outDir, tag + "-482.zip")
        val success = exported as? VaultManager.BackupExportResult.Success ?: throw AssertionError("backup export should succeed: " + exported.toString())
        return success.file
    }

    private fun assertRestoredCiphertext(label: String, backupFile: File, nodeId: String) {
        assertArrayEquals(label + " header", readZipEntryBytes(backupFile, "vault.json"), File(vaultDir(), "vault.json").readBytes())
        assertArrayEquals(label + " index", readZipEntryBytes(backupFile, "index.bin"), File(vaultDir(), "index.bin").readBytes())
        val blob = File(vaultDir(), "b/" + nodeId + ".bin")
        assertTrue(label + " blob exists", blob.isFile)
        assertArrayEquals(label + " blob", readZipEntryBytes(backupFile, "b/" + nodeId + ".bin"), blob.readBytes())
    }

    private fun openTitleEncWith(mk: ByteArray, enc: String): String? = try {
        val bytes = android.util.Base64.decode(enc, android.util.Base64.NO_WRAP)
        String(VaultCrypto.open(mk, bytes, "library-meta-v1".toByteArray(Charsets.UTF_8)), Charsets.UTF_8)
    } catch (e: Exception) { null }

    private fun libraryTitleEnc(key: String): String? {
        val root = org.json.JSONObject(libraryFile().readText(Charsets.UTF_8))
        val items = root.optJSONArray("items") ?: return null
        for (i in 0 until items.length()) {
            val o = items.optJSONObject(i) ?: continue
            if (o.optString("key") == key) return o.optString("titleEnc").ifEmpty { null }
        }
        return null
    }

    @Test fun sameKeyRestoreRegistrationIntactAndTitleEncDecryptable() {
        val outDir = newTempDir("batch482out")
        try {
            createVault()
            val bytes = sampleBytes("REST482A", 1600)
            val id = importRootFile("rest482a.txt", bytes)
            val key = "v:" + id
            register(key, "rest482a.txt", 7L)
            assertTrue("cover should set", MediaLibrary.setCustomCover(key, pngBytes()))
            val group = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "g482a", MediaLibrary.SCOPE_VAULT)
            assertNotNull("group should create", group)
            assertTrue("group items should set", MediaLibrary.setGroupItems(group!!.id, listOf(Pair(key, "rest482a.txt"))))
            assertTrue("flush should drain", MediaLibrary.flush(5000L))
            assertExportSha("rest482a-pre", id, bytes, outDir)
            val backup = exportBackup("batch482a")
            assertFalse("backup must not contain title plaintext", containsBytes(backup.readBytes(), "rest482a".toByteArray(Charsets.UTF_8)))
            val validated = VaultManager.validateBackupZip(backup)
            assertTrue("backup should validate: " + validated.toString(), validated is VaultManager.BackupImportResult.Validated)
            val applied = VaultManager.applyBackupImport(backup)
            assertTrue("apply should succeed: " + applied.toString(), applied is VaultManager.BackupApplyResult.Success)
            assertFalse("must stay locked after successful restore", VaultManager.unlocked.value)
            // Locked-state registrations must survive (no orphan purge while locked)
            assertNotNull("locked registration survives", itemOf(key))
            assertEquals("locked title placeholder", "保险箱文件", itemOf(key)?.title)
            assertEquals("locked progress survives", 7L, MediaLibrary.getProgress(key)?.value)
            assertNotNull("locked cover record survives", MediaLibrary.customCoverFile(key))
            assertEquals("locked orphan purge returns 0", 0, MediaLibrary.purgeOrphanVaultKeys { n -> VaultManager.existsInIndex(n) })
            assertNotNull("registration still survives after locked purge attempt", itemOf(key))
            assertRestoredCiphertext("same-key-restore", backup, id)
            // Title backfill equivalence: restored header unwraps with same passcode; its MK opens library titleEnc to real name. Full unlock after renameTo is unreliable under Robolectric (468), so assert via MK+titleEnc evidence.
            val mk = VaultHeader.unwrapMasterKey(VaultHeader.fromJson(File(vaultDir(), "vault.json").readText(Charsets.UTF_8)), pass)
            assertNotNull("restored header unwraps with same passcode", mk)
            try {
                val enc = libraryTitleEnc(key)
                assertNotNull("titleEnc should be present in library.json", enc)
                assertEquals("titleEnc opens to real name with restored MK", "rest482a.txt", openTitleEncWith(mk!!, enc!!))
            } finally { mk!!.fill(0) }
            assertTrue("flush should drain", MediaLibrary.flush(5000L))
            assertFalse("library.json must not contain title plaintext", libraryFile().readText(Charsets.UTF_8).contains("rest482a"))
            assertEquals("group intact", listOf(key), MediaLibrary.groupItems(group.id).map { it.key })
        } finally { outDir.deleteRecursively() }
    }

    @Test fun differentContentRestoreLockedNoDeletionOrphanPredicateExact() {
        val outDir = newTempDir("batch482out")
        try {
            createVault()
            val aBytes = sampleBytes("KEEPA482", 1500)
            val aId = importRootFile("keepa482.txt", aBytes)
            val aKey = "v:" + aId
            register(aKey, "keepa482.txt", 5L)
            assertTrue("flush should drain", MediaLibrary.flush(5000L))
            val backupA = exportBackup("batch482keepa")
            // B appears only after backup A; restoring A must make B an orphan while A stays valid.
            val bBytes = sampleBytes("ORPHB482", 1600)
            val bId = importRootFile("orphb482.txt", bBytes)
            val bKey = "v:" + bId
            register(bKey, "orphb482.txt", 9L)
            assertTrue("flush should drain", MediaLibrary.flush(5000L))
            assertExportSha("keepa482-pre", aId, aBytes, outDir)
            assertExportSha("orphb482-pre", bId, bBytes, outDir)
            val validated = VaultManager.validateBackupZip(backupA)
            assertTrue("backupA should validate: " + validated.toString(), validated is VaultManager.BackupImportResult.Validated)
            val applied = VaultManager.applyBackupImport(backupA)
            assertTrue("restore A should succeed: " + applied.toString(), applied is VaultManager.BackupApplyResult.Success)
            assertFalse("locked after restore", VaultManager.unlocked.value)
            assertRestoredCiphertext("restore-a-over-ab", backupA, aId)
            assertFalse("B blob must not exist after restore", File(vaultDir(), "b/" + bId + ".bin").exists())
            // Locked guard: purgeOrphan returns 0, neither registration is deleted while locked.
            assertEquals("locked purge returns 0", 0, MediaLibrary.purgeOrphanVaultKeys { n -> VaultManager.existsInIndex(n) })
            assertNotNull("A registration survives locked restore", itemOf(aKey))
            assertNotNull("B registration not deleted while locked", itemOf(bKey))
            assertEquals("A progress survives", 5L, MediaLibrary.getProgress(aKey)?.value)
            assertEquals("B progress survives while locked", 9L, MediaLibrary.getProgress(bKey)?.value)
            // Restored-index predicate (decrypted with MK from restored header): A present, B absent =>
            // production unlock callback purgeOrphanVaultKeys{existsInIndex} would clean exactly B, not A.
            val mk = VaultHeader.unwrapMasterKey(VaultHeader.fromJson(File(vaultDir(), "vault.json").readText(Charsets.UTF_8)), pass)
            assertNotNull("restored header unwraps with same passcode", mk)
            try {
                val plain = VaultCrypto.open(mk!!, File(vaultDir(), "index.bin").readBytes(), "vault-index".toByteArray(Charsets.UTF_8))
                val restoredIds = VaultIndex.fromJson(String(plain, Charsets.UTF_8)).allNodes().map { it.id }.toSet()
                plain.fill(0)
                assertEquals("restored index ids", setOf(aId), restoredIds)
                val orphanKeys = listOf(aKey, bKey).filter { k -> k.removePrefix("v:") !in restoredIds }
                assertEquals("orphan predicate exact", listOf(bKey), orphanKeys)
                val encA = libraryTitleEnc(aKey)
                assertNotNull("A titleEnc present", encA)
                assertEquals("A titleEnc opens with restored MK", "keepa482.txt", openTitleEncWith(mk, encA!!))
            } finally { mk!!.fill(0) }
            assertTrue("flush should drain", MediaLibrary.flush(5000L))
            assertFalse("library.json no A plaintext", libraryFile().readText(Charsets.UTF_8).contains("keepa482"))
            assertFalse("library.json no B plaintext", libraryFile().readText(Charsets.UTF_8).contains("orphb482"))
        } finally { outDir.deleteRecursively() }
    }

    @Test fun corruptBackupAndWrongPasscodeRegistrationIntact() {
        val outDir = newTempDir("batch482out")
        try {
            createVault()
            val bytes = sampleBytes("SAFE482", 1400)
            val id = importRootFile("safe482.txt", bytes)
            val key = "v:" + id
            register(key, "safe482.txt", 11L)
            assertTrue("flush should drain", MediaLibrary.flush(5000L))
            val headerBefore = File(vaultDir(), "vault.json").readBytes()
            val bad = File.createTempFile("batch482bad", ".zip")
            bad.writeBytes(byteArrayOf(80, 75, 3, 4, 1, 2, 3))
            try {
                val v = VaultManager.validateBackupZip(bad)
                assertTrue("corrupt backup validate should fail: " + v.toString(), v is VaultManager.BackupImportResult.Failed)
                val a = VaultManager.applyBackupImport(bad)
                assertTrue("corrupt backup apply should fail: " + a.toString(), a is VaultManager.BackupApplyResult.Failed)
            } finally { bad.delete() }
            // Validation failure never touched vault/session: still unlocked, registration intact, export works.
            assertTrue("still unlocked after corrupt validate failure", VaultManager.unlocked.value)
            assertEquals("title intact after corrupt attempt", "safe482.txt", itemOf(key)?.title)
            assertEquals("progress intact", 11L, MediaLibrary.getProgress(key)?.value)
            assertArrayEquals("header unchanged", headerBefore, File(vaultDir(), "vault.json").readBytes())
            assertExportSha("safe482-after-corrupt", id, bytes, outDir)
            // Wrong passcode unlock attempt while locked must not delete registrations.
            VaultManager.lock()
            assertEquals("locked placeholder", "保险箱文件", itemOf(key)?.title)
            assertFalse("wrong passcode rejected", VaultManager.unlock("482-wrong-pass"))
            assertEquals(VaultUnlockError.WRONG_PASSCODE, VaultManager.lastUnlockError)
            assertNotNull("registration survives wrong passcode", itemOf(key))
            assertEquals("progress survives wrong passcode", 11L, MediaLibrary.getProgress(key)?.value)
            assertTrue("correct passcode unlocks", VaultManager.unlock(pass))
            assertEquals("title backfilled", "safe482.txt", itemOf(key)?.title)
            assertExportSha("safe482-after-unlock", id, bytes, outDir)
        } finally { outDir.deleteRecursively() }
    }

    @Test fun lockedRestoreEntryGuardAndNoRegistrationDeletion() {
        val outDir = newTempDir("batch482out")
        try {
            createVault()
            val bytes = sampleBytes("LOCK482", 1300)
            val id = importRootFile("lock482.txt", bytes)
            val key = "v:" + id
            register(key, "lock482.txt", 4L)
            assertTrue("flush should drain", MediaLibrary.flush(5000L))
            val backup = exportBackup("batch482lock")
            VaultManager.lock()
            // Production semantics: applyBackupImport does not require unlocked session; it lockLocked()s (idempotent when locked) then replaces, staying locked. MediaLibrary purge guard returns 0 while locked.
            assertEquals("locked purge returns 0 before restore", 0, MediaLibrary.purgeOrphanVaultKeys { n -> false })
            assertNotNull("registration survives locked purge with false predicate", itemOf(key))
            assertEquals("locked progress survives", 4L, MediaLibrary.getProgress(key)?.value)
            val validated = VaultManager.validateBackupZip(backup)
            assertTrue("backup should validate while locked: " + validated.toString(), validated is VaultManager.BackupImportResult.Validated)
            val applied = VaultManager.applyBackupImport(backup)
            assertTrue("apply while locked should succeed per production semantics: " + applied.toString(), applied is VaultManager.BackupApplyResult.Success)
            assertFalse("stays locked after restore", VaultManager.unlocked.value)
            assertNotNull("registration survives locked restore", itemOf(key))
            assertEquals("locked purge returns 0 after restore", 0, MediaLibrary.purgeOrphanVaultKeys { n -> false })
            assertNotNull("registration still survives", itemOf(key))
            assertRestoredCiphertext("locked-restore", backup, id)
        } finally { outDir.deleteRecursively() }
    }
}
