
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaLibraryRatingBookmarkFlushTest {
    private lateinit var context: Context
    private lateinit var file: File
    @Before fun setUp() {
        me.zhanghai.android.files.core.content.VaultMetadataCiphers.cipher = null
        VaultMetadataCiphersReset()
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.let { it.deleteRecursively() }
        file = File(context.filesDir, "library.json"); file.parentFile.mkdirs()
    }
    private fun VaultMetadataCiphersReset() {
        me.zhanghai.android.files.core.content.VaultMetadataCiphers.onUnlocked = null
        me.zhanghai.android.files.core.content.VaultMetadataCiphers.onLocked = null
    }
    @Test fun ratingAndBookmarkRoundTripAndFlushDrains() {
        MediaLibrary.init(context)
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/a.txt", "A"))
        assertTrue(MediaLibrary.setRating("f:/a.txt", 5))
        assertTrue(MediaLibrary.setRating("f:/a.txt", 9)) // 钳到 5，无变化仍 true
        assertEquals(5, MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).first().rating)
        assertTrue(MediaLibrary.addBookmark("f:/a.txt", NovelBookmark(1, 0.5f, 3, 42L, "摘录")))
        assertFalse(MediaLibrary.addBookmark("f:/a.txt", NovelBookmark(1, 0.9f, 3, 43L, "重复位置")))
        assertTrue(MediaLibrary.flush(5000))
        val txt = file.readText(Charsets.UTF_8)
        assertTrue(txt.contains("\"rating\":5"))
        assertTrue(txt.contains("摘录"))
        MediaLibrary.init(context)
        assertEquals(5, MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).first().rating)
        assertEquals(1, MediaLibrary.bookmarksOf("f:/a.txt").size)
    }
    @Test fun corruptLoadClearsVaultCipherResidual() {
        // 先用好文件建立保险箱条目（无加密桥时标题明文走旧路径），再写坏文件重 init，不应残留旧条目
        MediaLibrary.init(context)
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:n1", "旧秘密"))
        assertTrue(MediaLibrary.flush(5000))
        file.writeText("{broken")
        File(file.parentFile, "library.json.bak").delete()
        MediaLibrary.init(context)
        assertTrue(MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).isEmpty())
    }
}
