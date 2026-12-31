package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

// Robolectric：经 MediaLibrary 使用 org.json 与真实私有目录（与 MediaLibraryCompatTest 同口径）。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch325VaultMediaDedupTest {

    private lateinit var context: Context
    private lateinit var file: File

    @Before fun setUp() {
        me.zhanghai.android.files.core.content.VaultMetadataCiphers.cipher = null
        me.zhanghai.android.files.core.content.VaultMetadataCiphers.onUnlocked = null
        me.zhanghai.android.files.core.content.VaultMetadataCiphers.onLocked = null
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.let { it.deleteRecursively() }
        file = File(context.filesDir, "library.json")
        file.parentFile.mkdirs()
        MediaLibrary.init(context)
    }

    @Test fun batchVaultLockedUsesPlaceholderTitleNoPlaintext() {
        // 手工核算：加密桥未注入即未解锁，批量加入 v: 条目内存标题应为占位、且不含真实文件名
        val r = MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, listOf("v:n1" to "秘密小说.txt"))
        assertEquals(1, r.added)
        assertEquals(0, r.alreadyPresent)
        val items = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT)
        assertEquals(1, items.size)
        assertEquals("保险箱文件", items[0].title)
        assertFalse(items[0].title.contains("秘密"))
    }

    @Test fun batchDuplicateKeyKeepsFirstAndCountsOnce() {
        // 手工核算：同批同 key 重复只登记一次（added=1），再批量加入同 key 计 alreadyPresent=1
        val r1 = MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, listOf("v:n1" to "a.mp4", "v:n1" to "b.mp4", "v:n2" to "c.mp4"))
        assertEquals(2, r1.added)
        assertEquals(0, r1.alreadyPresent)
        val r2 = MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, listOf("v:n1" to "a.mp4"))
        assertEquals(0, r2.added)
        assertEquals(1, r2.alreadyPresent)
        assertEquals(2, MediaLibrary.libraryItems(MediaLibrary.TYPE_VIDEO, MediaLibrary.SCOPE_VAULT).size)
    }

    @Test fun batchLocalResolvesSizeAndReaddKeepsProgressFavorite() {
        // 手工核算：本地文件长 5 字节，首次批量加入解析 sizeBytes=5；重复加入不丢收藏与进度
        val local = File(context.filesDir, "book.txt")
        local.writeText("hello", Charsets.UTF_8)
        val key = "f:" + local.absolutePath
        val r1 = MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, listOf(key to "book.txt"))
        assertEquals(1, r1.added)
        assertEquals(5L, MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).first { it.key == key }.sizeBytes)
        assertTrue(MediaLibrary.setFavorite(key, true))
        MediaLibrary.setProgress(key, MediaLibrary.TYPE_NOVEL, "book.txt", 2L, null, 9L)
        val r2 = MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, listOf(key to "book.txt"))
        assertEquals(0, r2.added)
        assertEquals(1, r2.alreadyPresent)
        val item = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).first { it.key == key }
        assertTrue(item.favorite)
        assertEquals(2L, MediaLibrary.getProgress(key)?.value)
    }

    @Test fun singleAddVaultLockedAlsoPlaceholder() {
        // 手工核算：单条加入与批量同口径，未解锁时内存标题为占位
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_PDF, "v:n9", "秘密.pdf"))
        val item = MediaLibrary.libraryItems(MediaLibrary.TYPE_PDF, MediaLibrary.SCOPE_VAULT).first { it.key == "v:n9" }
        assertEquals("保险箱文件", item.title)
    }
}
