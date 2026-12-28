package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch56Test {

    private val day = 24L * 60L * 60L * 1000L
    private val now = 1_700_000_000_000L

    private fun entry(id: String = "id1", name: String = "a.txt", path: String = "/sdcard/a.txt", deletedAt: Long = now, size: Long = 12L, dir: Boolean = false) =
        TrashRules.Entry(id, name, path, deletedAt, size, dir)

    private fun item(key: String, title: String = "t", addedAt: Long = now, favorite: Boolean = false, rating: Int = 0, readOverride: Boolean? = null) =
        MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = addedAt, favorite = favorite, readOverride = readOverride, rating = rating)

    private fun prog(key: String, value: Long, total: Long = 0L) =
        MediaProgress(key = key, type = MediaLibrary.TYPE_NOVEL, title = "t", value = value, extra = null, updatedAt = now, total = total)

    private fun e(key: String, title: String = "t", addedAt: Long = now, favorite: Boolean = false, rating: Int = 0, readOverride: Boolean? = null, progress: MediaProgress? = null) =
        MediaEntry(item(key, title, addedAt, favorite, rating, readOverride), progress)

    @Test fun trashExpiryBoundary() {
        assertFalse(TrashRules.isExpired(now, now))
        // 第 105 批统一口径：恰满 30 天算过期（>= RETENTION_MS，与保险箱 VaultTrash.isExpired 一致）；差 1ms 未过期
        assertFalse(TrashRules.isExpired(now, now + TrashRules.RETENTION_MS - 1L))
        assertTrue(TrashRules.isExpired(now, now + TrashRules.RETENTION_MS))
        assertTrue(TrashRules.isExpired(now, now + TrashRules.RETENTION_MS + 1L))
        assertFalse(TrashRules.isExpired(now, now - 1000L))
        assertTrue(TrashRules.isExpired(0L, now))
        assertTrue(TrashRules.isExpired(-5L, now))
        val (keep, expired) = TrashRules.partitionExpired(
            listOf(entry(id = "a", deletedAt = now), entry(id = "b", deletedAt = now - TrashRules.RETENTION_MS - 1L), entry(id = "c", deletedAt = 0L)),
            now
        )
        assertEquals(listOf("a"), keep.map { it.id })
        assertEquals(listOf("b", "c"), expired.map { it.id })
        assertEquals(30L * day, TrashRules.RETENTION_MS)
        assertEquals("1700000000000-id1", entry().dirName)
    }

    @Test fun trashRestoreNaming() {
        assertEquals("a.txt", TrashRules.restoreTargetName("a.txt", emptySet()))
        assertEquals("a (1).txt", TrashRules.restoreTargetName("a.txt", setOf("a.txt")))
        assertEquals("a (2).txt", TrashRules.restoreTargetName("a.txt", setOf("a.txt", "a (1).txt")))
        assertEquals("archive.tar (1).gz", TrashRules.restoreTargetName("archive.tar.gz", setOf("archive.tar.gz")))
        assertEquals("noext (1)", TrashRules.restoreTargetName("noext", setOf("noext")))
        assertEquals(".hidden (1)", TrashRules.restoreTargetName(".hidden", setOf(".hidden")))
        assertEquals("unnamed", TrashRules.restoreTargetName("", emptySet()))
        assertEquals("unnamed (1)", TrashRules.restoreTargetName("  ", setOf("unnamed")))
    }

    @Test fun trashJsonRoundTripAndDamage() {
        val orig = entry(id = "x-1", name = "a" + '\u0022' + "b.txt", path = "/sdcard/Download/a" + '\u0022' + "b.txt", deletedAt = now, size = 99L, dir = true)
        val parsed = TrashRules.parseJson(TrashRules.toJson(orig))
        assertEquals(orig, parsed)
        // 损坏容错：空/非 JSON/缺 id/缺路径 -> null
        assertNull(TrashRules.parseJson(null))
        assertNull(TrashRules.parseJson(""))
        assertNull(TrashRules.parseJson("not json"))
        assertNull(TrashRules.parseJson("{\"name\":\"a.txt\",\"originalPath\":\"/a.txt\"}"))
        assertNull(TrashRules.parseJson("{\"id\":\"i\",\"name\":\"a.txt\"}"))
        // 缺 deletedAt/size/isDirectory 时回落：deletedAt=0(过期)、size=0、非目录
        val partial = TrashRules.parseJson("{\"id\":\"i2\",\"name\":\"b.txt\",\"originalPath\":\"/b.txt\"}")
        assertEquals(0L, partial!!.deletedAt)
        assertEquals(0L, partial.size)
        assertFalse(partial.isDirectory)
        assertTrue(TrashRules.isExpired(partial.deletedAt, now))
        // name 空白时由原路径末段兜底
        val fallback = TrashRules.parseJson("{\"id\":\"i3\",\"name\":\"\",\"originalPath\":\"/x/y/c.dat\",\"deletedAt\":123,\"size\":-4,\"isDirectory\":true}")
        assertEquals("c.dat", fallback!!.name)
        assertEquals(123L, fallback.deletedAt)
        assertEquals(0L, fallback.size)
        assertTrue(fallback.isDirectory)
        // 负 size 钳 0；截断 JSON -> null
        assertNull(TrashRules.parseJson("{\"id\":\"i4\",\"name\":\"a"))
        assertEquals(0L, TrashRules.parseJson(TrashRules.toJson(entry(size = -9L)))!!.size)
    }

    @Test fun smartHighRatingAndFavoriteBoundaries() {
        assertTrue(SmartGroups.isHighRating(e("f:/a", rating = 4)))
        assertFalse(SmartGroups.isHighRating(e("f:/a", rating = 3)))
        assertTrue(SmartGroups.isHighRating(e("f:/a", rating = 5)))
        assertFalse(SmartGroups.isHighRating(e("f:/a", rating = 0)))
        val groups = SmartGroups.groups(
            listOf(
                e("f:/a", rating = 3),
                e("f:/b", rating = 4, favorite = true),
                e("v:node1", rating = 5)
            ),
            MediaLibrary.SCOPE_LOCAL, now
        )
        // 本地作用域：高分与收藏各含 b；保险箱条目不混入
        assertEquals(listOf(SmartGroups.Kind.HIGH_RATING, SmartGroups.Kind.FAVORITES, SmartGroups.Kind.NOT_STARTED, SmartGroups.Kind.RECENT_ADDED), groups.map { it.kind })
        assertEquals(listOf("f:/b"), groups[0].entries.map { it.item.key })
        assertEquals(1, SmartGroups.countOf(SmartGroups.Kind.HIGH_RATING, listOf(e("f:/a", rating = 4)), MediaLibrary.SCOPE_LOCAL, now))
        assertEquals(0, SmartGroups.countOf(SmartGroups.Kind.FINISHED, listOf(e("f:/a", rating = 4)), MediaLibrary.SCOPE_LOCAL, now))
    }

    @Test fun smartReadStates() {
        val unread = e("f:/u", progress = null)
        val reading = e("f:/r", progress = prog("f:/r", 1L, 10L))
        val finished = e("f:/f", progress = prog("f:/f", 10L, 10L))
        val manualFinished = e("f:/m", readOverride = true, progress = null)
        val manualUnread = e("f:/mu", readOverride = false, progress = prog("f:/mu", 5L, 10L))
        val zeroProgress = e("f:/z", progress = prog("f:/z", 0L, 10L))
        val groups = SmartGroups.groups(listOf(unread, reading, finished, manualFinished, manualUnread, zeroProgress), MediaLibrary.SCOPE_LOCAL, now)
        fun keys(kind: SmartGroups.Kind) = groups.firstOrNull { it.kind == kind }?.entries?.map { it.item.key } ?: emptyList()
        assertEquals(listOf("f:/r"), keys(SmartGroups.Kind.IN_PROGRESS))
        assertEquals(listOf("f:/u", "f:/mu", "f:/z"), keys(SmartGroups.Kind.NOT_STARTED))
        assertEquals(listOf("f:/f", "f:/m"), keys(SmartGroups.Kind.FINISHED))
    }

    @Test fun smartRecentAddedBoundaryAndScope() {
        val atBoundary = e("f:/b", addedAt = now - SmartGroups.RECENT_ADDED_MS)
        val justOutside = e("f:/o", addedAt = now - SmartGroups.RECENT_ADDED_MS - 1L)
        val inside = e("f:/i", addedAt = now)
        val future = e("f:/fut", addedAt = now + day)
        val noTime = e("f:/n", addedAt = 0L)
        val vaultRecent = e("v:n1", addedAt = now)
        assertTrue(SmartGroups.isRecentAdded(atBoundary, now))
        assertFalse(SmartGroups.isRecentAdded(justOutside, now))
        assertTrue(SmartGroups.isRecentAdded(inside, now))
        assertTrue(SmartGroups.isRecentAdded(future, now))
        assertFalse(SmartGroups.isRecentAdded(noTime, now))
        assertEquals(7L * day, SmartGroups.RECENT_ADDED_MS)
        val local = SmartGroups.groups(listOf(atBoundary, inside, vaultRecent), MediaLibrary.SCOPE_LOCAL, now)
        assertEquals(listOf("f:/b", "f:/i"), local.first { it.kind == SmartGroups.Kind.RECENT_ADDED }.entries.map { it.item.key })
        val vault = SmartGroups.groups(listOf(atBoundary, inside, vaultRecent), MediaLibrary.SCOPE_VAULT, now)
        assertEquals(listOf("v:n1"), vault.first { it.kind == SmartGroups.Kind.RECENT_ADDED }.entries.map { it.item.key })
        // 空组不显示：全部未开始时只有未开始组（外加可能的最近添加）
        val onlyUnread = SmartGroups.groups(listOf(e("f:/x", addedAt = now - 30L * day)), MediaLibrary.SCOPE_LOCAL, now)
        assertEquals(listOf(SmartGroups.Kind.NOT_STARTED), onlyUnread.map { it.kind })
        assertEquals("最近添加（2）· 自动生成", SmartGroups.headerLine(local.first { it.kind == SmartGroups.Kind.RECENT_ADDED }))
        assertEquals("智能分组按评分、收藏与进度自动生成，仅供查看，不能移出或改名。", SmartGroups.readOnlyHint())
        assertEquals(listOf("高分", "收藏", "进行中", "未开始", "已读完", "最近添加"), SmartGroups.Kind.values().map { it.label })
    }
}
