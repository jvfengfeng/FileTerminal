package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch72Test {

    private fun fav(id: String, name: String, at: Long = 0L) = FavoriteDirectories.Entry(id, name, at)

    @Test fun favoriteDedupAndRename() {
        // 手工核算：加 a、b 后列表 2 条；同 id a 再加（不同显示名）原样返回仍 2 条且显示名不变
        var list = FavoriteDirectories.add(emptyList(), fav("n1", "照片"))
        list = FavoriteDirectories.add(list, fav("n2", "文档"))
        assertEquals(2, list.size)
        val dup = FavoriteDirectories.add(list, fav("n1", "改名照片"))
        assertEquals(list, dup)
        assertEquals("照片", dup.first { it.id == "n1" }.displayName)
        // id 空白规范化为空 -> 不加入；显示名空白压缩在 normalizeName
        assertEquals(list, FavoriteDirectories.add(list, fav("  ", "空 id")))
        assertEquals("我的 相册", FavoriteDirectories.normalizeName("  我的   相册  "))
        // 重命名：n1 改为个人相册 -> 生效；改为空 -> 原样不变
        val renamed = FavoriteDirectories.rename(list, "n1", "个人相册")
        assertEquals("个人相册", renamed.first { it.id == "n1" }.displayName)
        assertEquals(list, FavoriteDirectories.rename(list, "n1", "   "))
        // 移除：移除 n2 剩 n1；移除不存在原样
        assertEquals(listOf("n1"), FavoriteDirectories.remove(list, "n2").map { it.id })
        assertEquals(list, FavoriteDirectories.remove(list, "nope"))
    }

    @Test fun favoriteSortAndDedupById() {
        // 手工核算排序：addedAt 升序、同时间按显示名小写升序、再 id
        // 条目：b(at200)、a(at100,名字 zebra)、c(at100,名字 Apple) -> at100 组内 Apple(a) < zebra(c) -> [a, c, b]
        val raw = listOf(fav("b", "Beta", 200L), fav("c", "zebra", 100L), fav("a", "Apple", 100L))
        assertEquals(listOf("a", "c", "b"), FavoriteDirectories.sorted(raw).map { it.id })
        // dedupById：同 id 保留首个
        val dupList = listOf(fav("x", "一", 1L), fav("x", "二", 2L), fav("y", "三", 3L))
        val deduped = FavoriteDirectories.dedupById(dupList)
        assertEquals(2, deduped.size)
        assertEquals("一", deduped.first().displayName)
        // 上限裁剪：插入序保留最新在前（add 把新条目放首位再 take 100）
        var capped: List<FavoriteDirectories.Entry> = emptyList()
        for (i in 1..105) capped = FavoriteDirectories.add(capped, fav("n" + i, "名" + i, i.toLong()))
        assertEquals(FavoriteDirectories.MAX_FAVORITES, capped.size)
        assertEquals("n105", capped.first().id)
    }

    @Test fun favoriteValidityAndLockLeakGuard() {
        // 手工核算：锁定优先于存在性（即便节点存在也判 LOCKED）；解锁且不存在 -> MISSING；解锁且存在 -> VALID
        assertEquals(FavoriteDirectories.Validity.LOCKED, FavoriteDirectories.validityOf(true, false))
        assertEquals(FavoriteDirectories.Validity.LOCKED, FavoriteDirectories.validityOf(false, false))
        assertEquals(FavoriteDirectories.Validity.MISSING, FavoriteDirectories.validityOf(false, true))
        assertEquals(FavoriteDirectories.Validity.VALID, FavoriteDirectories.validityOf(true, true))
        // 锁定显示名恒为通用文案，不含原始显示名（不泄露保险箱目录名）
        val secret = fav("n9", "绝密相册")
        val lockedLabel = FavoriteDirectories.displayFor(secret, FavoriteDirectories.Validity.LOCKED)
        assertEquals("保险箱目录（已锁定）", lockedLabel)
        assertFalse(lockedLabel.contains("绝密"))
        // 失效：显示名为空 -> 兜底「已失效的收藏（已失效）」；有显示名保留原名加后缀
        assertEquals("已失效的收藏（已失效）", FavoriteDirectories.displayFor(fav("n", ""), FavoriteDirectories.Validity.MISSING))
        assertEquals("绝密相册（已失效）", FavoriteDirectories.displayFor(secret, FavoriteDirectories.Validity.MISSING))
        assertEquals("绝密相册", FavoriteDirectories.displayFor(secret, FavoriteDirectories.Validity.VALID))
        // 作用域划分：本地 f:/路径 与保险箱 v: 节点 id 不互串（纯逻辑以 id 本身区分）
        assertEquals(MediaLibrary.SCOPE_LOCAL, MediaLibrary.keyScope("f:/sdcard/DCIM"))
        assertEquals(MediaLibrary.SCOPE_VAULT, MediaLibrary.keyScope("v:n1"))
    }

    @Test fun milestoneExactTierAndBelowFirst() {
        // 手工核算阈值（累计档：60/600/6000/30000 分钟；连续档：3/7/30/100 天）
        // 恰好 60 分钟（3600000ms）-> achieved=[初读1小时]、next=漫游10小时、还差 540 分钟（600-60）
        val exact = ReadingMilestones.progress(3600000L, 3)
        assertEquals(60, exact.totalMinutes)
        assertEquals(listOf("初读 1 小时"), exact.achieved.map { it.label })
        assertEquals("漫游 10 小时", exact.next?.label)
        assertEquals(540, exact.minutesToNext)
        // 连续恰好 3 天 -> achieved=[连续3天]、next=连续7天、还差 4 天
        assertEquals(listOf("连续 3 天"), exact.streakAchieved.map { it.label })
        assertEquals("连续 7 天", exact.streakNext?.label)
        assertEquals(4, exact.daysToNext)
        // 未达首档：30 分钟(1800000ms) -> achieved 空、next=初读、还差 30；0 天 -> next=连续3天还差 3
        val below = ReadingMilestones.progress(1800000L, 0)
        assertTrue(below.achieved.isEmpty())
        assertEquals("初读 1 小时", below.next?.label)
        assertEquals(30, below.minutesToNext)
        assertTrue(below.streakAchieved.isEmpty())
        assertEquals(3, below.daysToNext)
        // 59 分钟（3540000ms）未达首档：还差 1 分钟
        val justBelow = ReadingMilestones.progress(3540000L, 2)
        assertEquals(59, justBelow.totalMinutes)
        assertEquals(1, justBelow.minutesToNext)
        assertEquals(1, justBelow.daysToNext)
    }

    @Test fun milestoneTopTierAndSummary() {
        // 最高档：30000 分钟恰好（30000*60000=1800000000ms）-> achieved 全 4 档、next=null、还差 0
        val top = ReadingMilestones.progress(1800000000L, 100)
        assertEquals(30000, top.totalMinutes)
        assertEquals(4, top.achieved.size)
        assertNull(top.next)
        assertEquals(0, top.minutesToNext)
        assertEquals(4, top.streakAchieved.size)
        assertNull(top.streakNext)
        assertEquals(0, top.daysToNext)
        assertTrue(ReadingMilestones.summaryLine(top).contains("已达最高档"))
        // 超最高档不溢出：60000 分钟（3600000000ms > 30000 阈值）仍为最高档、next=null
        val over = ReadingMilestones.progress(3600000000L, 150)
        assertEquals(60000, over.totalMinutes)
        assertNull(over.next)
        // summaryLine 未达首档文案包含「未达成」与下一档标签
        val line = ReadingMilestones.summaryLine(ReadingMilestones.progress(0L, 0))
        assertTrue(line.contains("未达成"))
        assertTrue(line.contains("初读 1 小时"))
        assertTrue(line.contains("还差 3 天"))
    }

    @Test fun milestoneClampNegatives() {
        // 手工核算钳制：负毫秒 -> 0 分钟；负天数 -> 0；亚分钟截断（59999ms -> 0 分钟）
        val neg = ReadingMilestones.progress(-1000L, -5)
        assertEquals(0, neg.totalMinutes)
        assertEquals(0, neg.streakDays)
        assertTrue(neg.achieved.isEmpty())
        assertEquals(60, neg.minutesToNext)
        assertEquals(3, neg.daysToNext)
        assertEquals(0, ReadingMilestones.normalizeMinutes(59999L))
        assertEquals(1, ReadingMilestones.normalizeMinutes(60000L))
        assertEquals(90, ReadingMilestones.normalizeMinutes(5400000L))
        assertEquals(0, ReadingMilestones.normalizeDays(-1))
        assertEquals(7, ReadingMilestones.normalizeDays(7))
    }
}
