package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.GestureLevels
import me.zhanghai.android.files.ui.reader.LetterSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch14Test {

    // ---- 任务 1 播放器手势档位钳制与记忆纯逻辑 ----
    @Test fun gestureLevelsRules() {
        // 音量钳制 [0,1]，非有限数回退默认 0.7；亮度钳制 [0.01,1]，回退 0.5
        assertEquals(0.7f, GestureLevels.clampVolume(Float.NaN), 0.0001f)
        assertEquals(1f, GestureLevels.clampVolume(2f), 0.0001f)
        assertEquals(0f, GestureLevels.clampVolume(-1f), 0.0001f)
        assertEquals(0.5f, GestureLevels.clampBrightness(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(0.01f, GestureLevels.clampBrightness(0f), 0.0001f)
        assertEquals(1f, GestureLevels.clampBrightness(5f), 0.0001f)
        // 记忆恢复：无记录用默认；有记录按百分比换算并钳制
        assertEquals(0.7f, GestureLevels.restoreVolume(-1, false), 0.0001f)
        assertEquals(0.4f, GestureLevels.restoreVolume(40, true), 0.0001f)
        assertEquals(1f, GestureLevels.restoreVolume(999, true), 0.0001f)
        assertEquals(0.5f, GestureLevels.restoreBrightness(-1, false), 0.0001f)
        assertEquals(0.01f, GestureLevels.restoreBrightness(0, true), 0.0001f)
        // 百分比互转与拖动增量
        assertEquals(70, GestureLevels.toPercent(0.7f, false))
        assertEquals(1, GestureLevels.toPercent(0f, true))
        assertEquals("40%", GestureLevels.percentText(0.4f, false))
        assertEquals(0.6f, GestureLevels.afterDrag(0.5f, 0.1f, false), 0.0001f)
        assertEquals(1f, GestureLevels.afterDrag(0.9f, 0.5f, false), 0.0001f)
        assertEquals(0.01f, GestureLevels.afterDrag(0.05f, -0.5f, true), 0.0001f)
        assertEquals(0.5f, GestureLevels.afterDrag(Float.NaN, Float.NaN, true), 0.0001f)
    }

    // ---- 任务 2 小说字间距档位纯逻辑 ----
    @Test fun letterSpacingRules() {
        // 恢复钳制与默认
        assertEquals(LetterSpacing.DEFAULT_INDEX, LetterSpacing.restoreIndex(99))
        assertEquals(LetterSpacing.DEFAULT_INDEX, LetterSpacing.restoreIndex(-1))
        assertEquals(0.02f, LetterSpacing.emOf(LetterSpacing.DEFAULT_INDEX), 0.0001f)
        assertEquals(0f, LetterSpacing.emOf(0), 0.0001f)
        // 步进钳到两端
        assertEquals(0, LetterSpacing.step(0, -1))
        assertEquals(LetterSpacing.LEVELS.size - 1, LetterSpacing.step(LetterSpacing.LEVELS.size - 1, 1))
        assertEquals(3, LetterSpacing.step(1, 2))
        // 存量 em 就近恢复
        assertEquals(2, LetterSpacing.nearestIndex(0.04f))
        assertEquals(LetterSpacing.DEFAULT_INDEX, LetterSpacing.nearestIndex(Float.NaN))
        assertEquals(0.05f, LetterSpacing.clampEm(0.049f), 0.0001f)
        assertEquals("无", LetterSpacing.label(0))
        assertEquals("适中", LetterSpacing.label(2))
        assertTrue(LetterSpacing.label(99).isNotEmpty())
    }

    // ---- 任务 3 收藏置顶排序纯逻辑 ----
    @Test fun favoriteFirstSortRules() {
        fun entry(title: String, fav: Boolean, added: Long) =
            MediaEntry(MediaItem(key = "f:/$title", type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = added, favorite = fav), null)
        val entries = listOf(entry("a", false, 300), entry("b", true, 200), entry("c", false, 100), entry("d", true, 50))
        // 关：与原排序一致（加入倒序 a,b,c,d）
        assertEquals(listOf("a", "b", "c", "d"), MediaLibraryQuery.sortFavoriteFirst(entries, MediaSortOrder.ADDED_DESC, false).map { it.item.title })
        // 开：收藏组在前且组内保持原排序（b,d 在 a,c 之前）
        assertEquals(listOf("b", "d", "a", "c"), MediaLibraryQuery.sortFavoriteFirst(entries, MediaSortOrder.ADDED_DESC, true).map { it.item.title })
        // 全收藏/全不收藏时开等于关
        val allFav = entries.map { it.copy(item = it.item.copy(favorite = true)) }
        assertEquals(MediaLibraryQuery.sort(allFav, MediaSortOrder.ADDED_DESC).map { it.item.title }, MediaLibraryQuery.sortFavoriteFirst(allFav, MediaSortOrder.ADDED_DESC, true).map { it.item.title })
        val noneFav = entries.map { it.copy(item = it.item.copy(favorite = false)) }
        assertEquals(MediaLibraryQuery.sort(noneFav, MediaSortOrder.ADDED_DESC).map { it.item.title }, MediaLibraryQuery.sortFavoriteFirst(noneFav, MediaSortOrder.ADDED_DESC, true).map { it.item.title })
        // 其他排序下同样置顶：先按标题升序 a,b,c,d，收藏组 b,d 按标题序提前 -> b,d,a,c（组内保持原排序）
        assertEquals(listOf("b", "d", "a", "c"), MediaLibraryQuery.sortFavoriteFirst(entries, MediaSortOrder.TITLE_ASC, true).map { it.item.title })
        // 记忆键按作用域+类型区分
        assertEquals("fav_first_local_novel", MediaLibraryQuery.favoriteFirstKey("local", "novel"))
        assertTrue(MediaLibraryQuery.favoriteFirstKey("vault", "video") != MediaLibraryQuery.favoriteFirstKey("local", "video"))
    }
}
