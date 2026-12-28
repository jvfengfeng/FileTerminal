package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.zhanghai.android.files.vault.VaultPin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 第142批：收藏/置顶/智能分组一致性单测（断言手工复算）。
 *  MediaItem(key,type,title,addedAt,favorite=false,readOverride=null,tags=empty,customCover=null,spentMs=0L,rating=0,note="",sizeBytes=-1L,lastOpenedAt=0L)；
 *  MediaEntry(item,progress) 两参；MediaProgress(key,type,title,value,extra,updatedAt,total=0L,spentMs=0L)。
 *  批量移出口径需 MediaLibrary 单例落盘（org.json/Android），加 Robolectric 运行器（沿 MediaLibraryEncryptionTest）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch142FavPinSmartTest {

    private lateinit var context: Context

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        MediaLibrary.init(context)
    }

    private fun item(key: String, title: String = "t", favorite: Boolean = false) =
        MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = 1_700_000_100_000L, favorite = favorite)

    @Test fun batchRemoveClearsProgressTitleAndVideoBookmark() {
        // 复算：先登记+进度+视频书签，批量移出后三表均无残留（旧批量版漏清 progress/titles/videoBookmarks）
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/a.txt", "A文")
        MediaLibrary.setProgress("f:/a.txt", MediaLibrary.TYPE_NOVEL, "A文", 5L, null, 10L)
        assertEquals(1, MediaLibrary.progresses(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).count { it.key == "f:/a.txt" })
        MediaLibrary.addVideoBookmark("f:/a.txt", VideoBookmark(positionMs = 90_000L, createdAt = 2L))
        assertEquals(1, MediaLibrary.videoBookmarksOf("f:/a.txt").size)
        assertEquals(1, MediaLibrary.removeFromLibrary(listOf("f:/a.txt")))
        assertEquals(0, MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).count { it.key == "f:/a.txt" })
        assertEquals(0, MediaLibrary.progresses(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).count { it.key == "f:/a.txt" })
        assertEquals(0, MediaLibrary.videoBookmarksOf("f:/a.txt").size)
        // 重登记同 key 后标题回退登记名而非旧标题残留（titles 已清）
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/a.txt", "B文")
        assertEquals("B文", MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).first { it.key == "f:/a.txt" }.title)
        assertFalse(MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).first { it.key == "f:/a.txt" }.favorite)
    }

    @Test fun smartGroupCountEqualsListAndScopeIsolated() {
        // 复算：本地收藏1(v:收藏1不串扰)、高分本地1(5星)；countOf==groups对应组.size
        val now = 1_700_000_100_000L
        val localFav = MediaEntry(item("f:/fav.txt", favorite = true), null)
        val localHi = MediaEntry(MediaItem(key = "f:/hi.txt", type = MediaLibrary.TYPE_NOVEL, title = "t", addedAt = now, rating = 5), null)
        val vaultFav = MediaEntry(item("v:node9", favorite = true), null)
        val all = listOf(localFav, localHi, vaultFav)
        assertEquals(1, SmartGroups.countOf(SmartGroups.Kind.FAVORITES, all, MediaLibrary.SCOPE_LOCAL, now))
        assertEquals(1, SmartGroups.countOf(SmartGroups.Kind.FAVORITES, all, MediaLibrary.SCOPE_VAULT, now))
        assertEquals(1, SmartGroups.countOf(SmartGroups.Kind.HIGH_RATING, all, MediaLibrary.SCOPE_LOCAL, now))
        assertEquals(0, SmartGroups.countOf(SmartGroups.Kind.HIGH_RATING, all, MediaLibrary.SCOPE_VAULT, now))
        assertEquals(SmartGroups.countOf(SmartGroups.Kind.FAVORITES, all, MediaLibrary.SCOPE_LOCAL, now),
            SmartGroups.groups(all, MediaLibrary.SCOPE_LOCAL, now).first { it.kind == SmartGroups.Kind.FAVORITES }.entries.size)
        // 锁定态隔离口径：本地作用域只喂本地条目时保险箱收藏不计入（调用方 libraryItems(scope) 已隔离）
        assertEquals(0, SmartGroups.countOf(SmartGroups.Kind.FAVORITES, listOf(localFav, localHi), MediaLibrary.SCOPE_VAULT, now))
    }

    @Test fun vaultPinSameTimeDirFirstStable() {
        // 同 pinnedAt=100：文件夹在文件前（新口径）；不同时间仍倒序；非置顶口径不变
        assertEquals(-1, Integer.signum(VaultPin.compareNodes(100L, true, "z-dir", 100L, false, "a.bin")))
        assertEquals(1, Integer.signum(VaultPin.compareNodes(100L, false, "a.bin", 100L, true, "z-dir")))
        assertEquals(-1, Integer.signum(VaultPin.compareNodes(200L, false, "b.bin", 100L, true, "a-dir")))
        assertEquals(-1, Integer.signum(VaultPin.compareNodes(0L, true, "z-dir", 0L, false, "a.bin")))
        assertEquals(0, VaultPin.compareNodes(100L, false, "a.bin", 100L, false, "a.bin"))
    }
}
