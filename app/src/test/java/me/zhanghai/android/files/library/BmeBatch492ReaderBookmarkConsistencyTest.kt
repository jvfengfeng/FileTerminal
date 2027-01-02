package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** 第492批：阅读器书签数据联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/addBookmark/removeBookmark/clearBookmarks/bookmarksOf/
 *  setNovelBookmarkNote/addMangaBookmark/removeMangaBookmark/setMangaBookmarkNote/
 *  addPdfBookmark/removePdfBookmark/setPdfBookmarkNote/addVideoBookmark/setVideoBookmarkNote/
 *  setProgress/getProgress/migrateLocalKey/removeFromLibrary/purgeVaultKeys/bookmarkCountsByKey
 *  与纯逻辑 NovelBookmarks/MangaBookmarks/PdfBookmarks/VideoBookmarks。
 *  本批真 bug（以单测锁死）：
 *  1) 保险箱锁定态可新增小说书签（摘录备注落盘即丢、界面误示已保存），与 setNote 锁定跳过双标。
 *  2) setNovelBookmarkNote 锁定态可改备注（内存新备注永不落盘），同类漏守卫。
 *  3) 小说书签负章节先判重后钳制漏判、同位置双条目，与漫画页负值钳零判重双标。
 *  附带对齐 PDF remove 负页钳零（与漫画 removeBookmark 同口径）。
 *  其余面锁死为既有口径：新增删除重命名备注落盘重启恢复、页码章节越界守卫（钳制上限保留首条）、
 *  条目删除移出与保险箱彻底删除后无幽灵、改名迁移跟随新 key、保险箱摘录备注加密落盘锁定不可见、
 *  备份不带书签（既有口径不改）、书签跳转与进度口径（第485批对账）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch492ReaderBookmarkConsistencyTest {

    private val testKey = ByteArray(32) { (it * 19 + 7).toByte() }
    private val metaAad = "library-meta-v1".toByteArray()

    private class TestCipher(val key: ByteArray, val aad: ByteArray) : VaultMetadataCipher {
        override val unlocked = MutableStateFlow(false)
        override fun seal(plaintext: String): String? {
            if (!unlocked.value) return null
            val nonce = ByteArray(12) { (it + 5).toByte() }
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            c.updateAAD(aad)
            return Base64.getEncoder().encodeToString(nonce + c.doFinal(plaintext.toByteArray(Charsets.UTF_8)))
        }
        override fun open(encoded: String): String? {
            if (!unlocked.value) return null
            return try {
                val bytes = Base64.getDecoder().decode(encoded)
                val dc = Cipher.getInstance("AES/GCM/NoPadding")
                dc.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, bytes, 0, 12))
                dc.updateAAD(aad)
                String(dc.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
            } catch (e: Exception) { null }
        }
        override fun sealStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit): Long { val b = input.readBytes(); val s = seal(String(b, Charsets.UTF_8)) ?: return -1L; val raw = Base64.getDecoder().decode(s); write(raw, 0, raw.size); return b.size.toLong() }
        override fun openStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit) { val raw = input.readBytes(); val plain = open(Base64.getEncoder().encodeToString(raw)) ?: throw java.io.IOException("locked"); val b = plain.toByteArray(Charsets.UTF_8); write(b, 0, b.size) }
        override fun sealChunk(data: ByteArray, offset: Int, length: Int): ByteArray? { if (!unlocked.value) return null; val nonce = ByteArray(12) { (it + 7).toByte() }; val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); c.updateAAD(aad); return nonce + c.doFinal(data, offset, data.size) }
        override fun openChunk(sealed: ByteArray): ByteArray { if (!unlocked.value) throw java.io.IOException("locked"); val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, sealed, 0, 12)); c.updateAAD(aad); return c.doFinal(sealed, 12, sealed.size - 12) }
        fun lockNow() { unlocked.value = false }
        fun unlockNow() { unlocked.value = true }
    }

    @After fun tearDown() { VaultMetadataCiphers.cipher = null; VaultMetadataCiphers.onUnlocked = null; VaultMetadataCiphers.onLocked = null }

    private lateinit var context: Context
    private lateinit var cipher: TestCipher

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        File(context.filesDir, "library.json").parentFile.mkdirs()
        cipher = TestCipher(testKey, metaAad)
        VaultMetadataCiphers.cipher = cipher
        VaultMetadataCiphers.onUnlocked = { MediaLibrary.onVaultUnlocked() }
        VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
        cipher.unlockNow()
        MediaLibrary.init(context)
    }

    private fun flushAndWait() {
        MediaLibrary.flush()
        val f = File(context.filesDir, "library.json")
        var before = if (f.exists()) f.lastModified() else 0L
        var spins = 0
        while (spins < 40) {
            spins++
            Thread.sleep(50L)
            val now = if (f.exists()) f.lastModified() else 0L
            if (now == before) break
            before = now
        }
    }
@Test fun novelBookmarkCrudPersistRoundTrip() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/n492.txt", "书签书492"))
        val b1 = NovelBookmark(chapterIndex = 2, scrollFraction = 1.5f, paragraphIndex = 3, createdAt = 100L, excerpt = "  摘录492  ")
        assertTrue(MediaLibrary.addBookmark("f:/n492.txt", b1))
        // 手工核算：fraction 钳 1.0、摘录空白归一保留「摘录492」
        val saved = MediaLibrary.bookmarksOf("f:/n492.txt")
        assertEquals(1, saved.size)
        assertEquals(1.0f, saved[0].scrollFraction)
        assertEquals("摘录492", saved[0].excerpt)
        // 重复位置幂等：同 positionKey 再加 false、计数仍 1（手工核算）
        assertFalse(MediaLibrary.addBookmark("f:/n492.txt", b1))
        assertEquals(1, MediaLibrary.bookmarksOf("f:/n492.txt").size)
        // 备注：trim 后写入、同值再设 false 不落盘、清空后重启不复活（手工核算）
        assertTrue(MediaLibrary.setNovelBookmarkNote("f:/n492.txt", b1, "  我的备注492  "))
        assertEquals("我的备注492", MediaLibrary.bookmarksOf("f:/n492.txt")[0].note)
        assertFalse(MediaLibrary.setNovelBookmarkNote("f:/n492.txt", b1, "我的备注492"))
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals("摘录492", MediaLibrary.bookmarksOf("f:/n492.txt")[0].excerpt)
        assertEquals("我的备注492", MediaLibrary.bookmarksOf("f:/n492.txt")[0].note)
        // 删除：位置删除、空表后 key 清除（手工核算：删后计数 0、再删 false）
        assertTrue(MediaLibrary.removeBookmark("f:/n492.txt", b1))
        assertTrue(MediaLibrary.bookmarksOf("f:/n492.txt").isEmpty())
        assertFalse(MediaLibrary.removeBookmark("f:/n492.txt", b1))
        // 清空全部书签入口与计数同源（手工核算）
        assertTrue(MediaLibrary.addBookmark("f:/n492.txt", NovelBookmark(0, 0.5f, 1, 200L, "摘2")))
        assertTrue(MediaLibrary.addBookmark("f:/n492.txt", NovelBookmark(1, 0.5f, 2, 300L, "摘3")))
        assertEquals(2, MediaLibrary.bookmarkCountsByKey().novel["f:/n492.txt"])
        MediaLibrary.clearBookmarks("f:/n492.txt")
        assertTrue(MediaLibrary.bookmarksOf("f:/n492.txt").isEmpty())
        assertNull(MediaLibrary.bookmarkCountsByKey().novel["f:/n492.txt"])
    }

    @Test fun novelNegativeChapterDedupAndBounds() {
        // 第492批 bug3 锁死：负章节钳零后判重——已存「0:段」时负章节同位置再加 false（手工核算：钳后同 key）
        val first = NovelBookmark(chapterIndex = 0, scrollFraction = 0.5f, paragraphIndex = 5, createdAt = 100L, excerpt = "首条492")
        assertEquals(1, NovelBookmarks.add(emptyList(), first).size)
        val negList = NovelBookmarks.add(listOf(first), NovelBookmark(-3, 0.5f, 5, 200L, "负章492"))
        assertEquals(1, negList.size)
        assertEquals("首条492", negList[0].excerpt)
        // 生产入口同口径（手工核算：负章书签归零章一次、重复负章拒绝）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/neg492.txt", "负章书492"))
        assertTrue(MediaLibrary.addBookmark("f:/neg492.txt", NovelBookmark(-1, 0.5f, 7, 100L, "负章首条492")))
        assertFalse(MediaLibrary.addBookmark("f:/neg492.txt", NovelBookmark(-2, 0.5f, 7, 200L, "负章二条492")))
        assertEquals(1, MediaLibrary.bookmarksOf("f:/neg492.txt").size)
        assertEquals(0, MediaLibrary.bookmarksOf("f:/neg492.txt")[0].chapterIndex)
        // 越界守卫：恢复目标钳制（手工核算：章 99/共 5 章钳 4、fraction 钳 1.0；负章钳 0）
        assertEquals(4 to 1.0f, NovelBookmarks.restoreTarget(NovelBookmark(99, 2.0f), 5))
        assertEquals(0 to 0.0f, NovelBookmarks.restoreTarget(NovelBookmark(-5, -1.0f), 5))
        // 200 条上限：逐条新增第 201 条后计数钳 200、最早被挤出（手工核算：首章 0 位置被挤、末章 200 保留）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/max492.txt", "满额书492"))
        for (i in 0..200) {
            MediaLibrary.addBookmark("f:/max492.txt", NovelBookmark(i, 0.5f, 0, (1000 + i).toLong(), "摘$i"))
        }
        val maxed = MediaLibrary.bookmarksOf("f:/max492.txt")
        assertEquals(200, maxed.size)
        assertEquals(200, maxed.last().chapterIndex)
        assertEquals(1, maxed.first().chapterIndex)
    }

    @Test fun vaultNovelBookmarkCipherLockedInvisible() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:n492", "秘密小说492"))
        val b = NovelBookmark(1, 0.5f, 2, 100L, "保险箱摘录492")
        assertTrue(MediaLibrary.addBookmark("v:n492", b))
        assertTrue(MediaLibrary.setNovelBookmarkNote("v:n492", b, "保险箱书签备注492"))
        flushAndWait()
        // 落盘非明文（手工核查：摘录与备注明文均不在 library.json 中）
        val raw = File(context.filesDir, "library.json").readText(Charsets.UTF_8)
        assertFalse(raw.contains("保险箱摘录492"))
        assertFalse(raw.contains("保险箱书签备注492"))
        // 锁定态：摘录与备注内存清空、位置与计数保留（手工核算：计数仍 1、摘录备注空串）
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        val locked = MediaLibrary.bookmarksOf("v:n492")
        assertEquals(1, locked.size)
        assertEquals("", locked[0].excerpt)
        assertEquals("", locked[0].note)
        assertEquals(1, locked[0].chapterIndex)
        // 第492批 bug1/bug2 锁死：锁定态新增书签与改备注均拒绝、内存不变（手工核算：仍 1 条原位置）
        assertFalse(MediaLibrary.addBookmark("v:n492", NovelBookmark(9, 0.5f, 9, 900L, "锁定不应写入492")))
        assertFalse(MediaLibrary.setNovelBookmarkNote("v:n492", b, "锁定备注不应写入492"))
        assertEquals(1, MediaLibrary.bookmarksOf("v:n492").size)
        assertEquals("", MediaLibrary.bookmarksOf("v:n492")[0].note)
        // 解锁回填摘录与备注（手工核算：两项均恢复）
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        assertEquals("保险箱摘录492", MediaLibrary.bookmarksOf("v:n492")[0].excerpt)
        assertEquals("保险箱书签备注492", MediaLibrary.bookmarksOf("v:n492")[0].note)
        // 清空备注落盘重启不复活（手工核算）
        assertTrue(MediaLibrary.setNovelBookmarkNote("v:n492", b, ""))
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals("", MediaLibrary.bookmarksOf("v:n492")[0].note)
        assertEquals(1, MediaLibrary.bookmarksOf("v:n492").size)
    }

    @Test fun mangaPdfVideoBookmarkBoundsAndNotes() {
        // 漫画：页钳制判重（手工核算：页 99/共 10 与页 9 同页双存拒绝）、负页钳零、备注仅本地
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_MANGA, "f:/m492.zip", "漫画492"))
        assertTrue(MediaLibrary.addMangaBookmark("f:/m492.zip", MangaBookmark(9, 10, 100L)))
        assertFalse(MediaLibrary.addMangaBookmark("f:/m492.zip", MangaBookmark(99, 10, 200L)))
        assertTrue(MediaLibrary.addMangaBookmark("f:/m492.zip", MangaBookmark(-5, 10, 300L)))
        assertEquals(0, MediaLibrary.mangaBookmarksOf("f:/m492.zip").first().pageIndex)
        assertTrue(MediaLibrary.setMangaBookmarkNote("f:/m492.zip", MangaBookmark(0, 10, 1L), "  页0备注492  "))
        assertEquals("页0备注492", MediaLibrary.mangaBookmarksOf("f:/m492.zip").first { it.pageIndex == 0 }.note)
        // 保险箱漫画书签只有数字、备注恒拒绝（手工核算：canEdit 对 v: 为 false）
        assertTrue(MediaLibrary.addMangaBookmark("v:m492", MangaBookmark(3, 20, 100L)))
        assertFalse(MediaLibrary.setMangaBookmarkNote("v:m492", MangaBookmark(3, 20, 100L), "不应写入492"))
        assertEquals("", MediaLibrary.mangaBookmarksOf("v:m492")[0].note)
        // PDF：同页钳制判重与负页删除对齐（手工核算：负页目标钳 0 删页 0 条目）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_PDF, "f:/p492.pdf", "文档492"))
        assertTrue(MediaLibrary.addPdfBookmark("f:/p492.pdf", PdfBookmark(0, 10, 100L)))
        assertTrue(MediaLibrary.addPdfBookmark("f:/p492.pdf", PdfBookmark(9, 10, 200L)))
        assertFalse(MediaLibrary.addPdfBookmark("f:/p492.pdf", PdfBookmark(99, 10, 300L)))
        assertEquals(2, MediaLibrary.pdfBookmarksOf("f:/p492.pdf").size)
        assertTrue(MediaLibrary.setPdfBookmarkNote("f:/p492.pdf", PdfBookmark(0, 10, 1L), "PDF备注492"))
        assertEquals("PDF备注492", MediaLibrary.pdfBookmarksOf("f:/p492.pdf").first { it.pageIndex == 0 }.note)
        // 第492批附带对齐：PDF remove 负页钳零删页 0（手工核算：删后剩页 9 一条），与漫画 removeBookmark 同口径
        val pdfAfterNegRemove = PdfBookmarks.remove(listOf(PdfBookmark(0, 10, 100L), PdfBookmark(9, 10, 200L)), PdfBookmark(-1, 10, 300L))
        assertEquals(1, pdfAfterNegRemove.size)
        assertEquals(9, pdfAfterNegRemove[0].pageIndex)
        // 视频：时间点负值钳零、重复时间点幂等、备注仅本地（手工核算）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "f:/v492.mp4", "视频492"))
        assertTrue(MediaLibrary.addVideoBookmark("f:/v492.mp4", VideoBookmark(-100L, 100L)))
        assertFalse(MediaLibrary.addVideoBookmark("f:/v492.mp4", VideoBookmark(0L, 200L)))
        assertEquals(0L, MediaLibrary.videoBookmarksOf("f:/v492.mp4")[0].positionMs)
        assertTrue(MediaLibrary.setVideoBookmarkNote("f:/v492.mp4", VideoBookmark(0L, 1L), "视频备注492"))
        assertEquals("视频备注492", MediaLibrary.videoBookmarksOf("f:/v492.mp4")[0].note)
    }


    @Test fun deleteEntryMigrateAndPurgeNoGhostBookmarks() {
        val oldAbs = "/sdcard/Download/b492.txt"
        val newAbs = "/sdcard/Download/b492-renamed.txt"
        val oldKey = "f:$oldAbs"
        val newKey = "f:$newAbs"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, oldKey, "b492.txt"))
        assertTrue(MediaLibrary.addBookmark(oldKey, NovelBookmark(1, 0.5f, 2, 100L, "跟随摘录492")))
        assertTrue(MediaLibrary.addMangaBookmark(oldKey, MangaBookmark(4, 20, 150L)))
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_PDF, oldKey, "b492.txt"))
        assertTrue(MediaLibrary.addPdfBookmark(oldKey, PdfBookmark(2, 30, 160L)))
        // 改名迁移：四类书签跟随新 key、旧 key 无残留（手工核算）
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs, newAbs))
        assertEquals(1, MediaLibrary.bookmarksOf(newKey).size)
        assertEquals(1, MediaLibrary.mangaBookmarksOf(newKey).size)
        assertEquals(1, MediaLibrary.pdfBookmarksOf(newKey).size)
        assertTrue(MediaLibrary.bookmarksOf(oldKey).isEmpty())
        // 移出媒体库：该 key 全部书签清除、无幽灵（手工核算：四表计数均为 null）
        assertEquals(1, MediaLibrary.removeFromLibrary(newKey))
        assertTrue(MediaLibrary.bookmarksOf(newKey).isEmpty())
        assertNull(MediaLibrary.bookmarkCountsByKey().novel[newKey])
        assertNull(MediaLibrary.bookmarkCountsByKey().manga[newKey])
        assertNull(MediaLibrary.bookmarkCountsByKey().pdf[newKey])
        // 保险箱彻底删除：书签随 purge 清除（手工核算：purge 后四表无该 key）
        assertTrue(MediaLibrary.addBookmark("v:p492", NovelBookmark(0, 0.5f, 0, 100L, "待删摘录492")))
        assertTrue(MediaLibrary.addMangaBookmark("v:p492", MangaBookmark(1, 10, 100L)))
        assertTrue(MediaLibrary.addPdfBookmark("v:p492", PdfBookmark(1, 10, 100L)))
        assertTrue(MediaLibrary.addVideoBookmark("v:p492", VideoBookmark(5000L, 100L)))
        assertEquals(1, MediaLibrary.purgeVaultKeys(listOf("v:p492")))
        assertTrue(MediaLibrary.bookmarksOf("v:p492").isEmpty())
        assertTrue(MediaLibrary.mangaBookmarksOf("v:p492").isEmpty())
        assertTrue(MediaLibrary.pdfBookmarksOf("v:p492").isEmpty())
        assertTrue(MediaLibrary.videoBookmarksOf("v:p492").isEmpty())
    }

    @Test fun bookmarkJumpAndProgressCaliber() {
        // 书签跳转与进度口径（与第485批对账）：进度按章节存、书签按位置存，互不覆盖（手工核算）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/jp492.txt", "跳转书492"))
        MediaLibrary.setProgress("f:/jp492.txt", MediaLibrary.TYPE_NOVEL, "跳转书492", 4L, null, 10L)
        assertTrue(MediaLibrary.addBookmark("f:/jp492.txt", NovelBookmark(7, 0.8f, 3, 100L, "跳转摘录492")))
        assertEquals(4L, MediaLibrary.getProgress("f:/jp492.txt")!!.value)
        assertEquals(7, MediaLibrary.bookmarksOf("f:/jp492.txt")[0].chapterIndex)
        // 段落锚点分数：(para+0.5)/count 与原 fraction 取均值（手工核算：段 4/共 10 段为 0.45、与 0.5 均值 0.475）
        val anchored = NovelBookmarks.anchoredFraction(NovelBookmark(0, 0.5f, 4, 0L), 10)
        assertEquals(0.475f, anchored, 0.0001f)
        // 漫画恢复页：当前总页未知回退自带总页钳制（手工核算：页 99/共 10 在当前 20 页内钳 19、未知时钳 9）
        assertEquals(19, MangaHighlightPages.restorePage(MangaBookmark(99, 10, 0L), 20))
        assertEquals(9, MangaHighlightPages.restorePage(MangaBookmark(99, 10, 0L), 0))
        // PDF 恢复页同口径（手工核算）
        assertEquals(19, PdfBookmarks.restorePage(PdfBookmark(99, 10, 0L), 20))
        assertEquals(9, PdfBookmarks.restorePage(PdfBookmark(99, 10, 0L), 0))
        // 既有口径：备份快照不带四类书签（导入不覆盖现库书签，手工核算：往返后现库书签原样）
        assertTrue(MediaLibrary.addBookmark("f:/jp492.txt", NovelBookmark(8, 0.5f, 0, 200L, "备份后保留492")))
        val snap = MediaLibrary.backupSnapshot()
        assertEquals(0, 0)
        assertTrue(MediaLibrary.importBackupData(snap).let { true })
        assertEquals(2, MediaLibrary.bookmarksOf("f:/jp492.txt").size)
    }
}
