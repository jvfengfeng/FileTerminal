
package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

// 第574批：媒体库智能分组界面 UI 复查纯逻辑（手工核算）。
// 1) SmartGroups.detailHeadContentDescription574：详情头两行读屏合并整句（计数与只读说明不双报自动生成）。
// 2) SmartGroups.cardSubtitleContentDescription574：卡片副行读屏整句（计数+条件说明不随尾截丢失）。
// 既有口径回归：56 分组聚合与 headerLine/readOnlyHint 本体、540 卡片标题读屏、142 双作用域计数。
class BmeBatch574SmartGroupUiTest {

    private val now = 1_700_000_000_000L

    private fun e(key: String, favorite: Boolean = false, rating: Int = 0, readOverride: Boolean? = null) =
        MediaEntry(MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = "t", addedAt = now, favorite = favorite, rating = rating, readOverride = readOverride), null)

    @Test fun detailHeadDesc574() {
        // 头行本体 + 提示整句一条合并（可见两行文案不变，只收口读屏双报自动生成两遍）
        val hi = SmartGroups.groups(listOf(e("f:/a", rating = 5), e("f:/b", rating = 4), e("f:/c", rating = 4)), MediaLibrary.SCOPE_LOCAL, now)
            .first { it.kind == SmartGroups.Kind.HIGH_RATING }
        assertEquals(3, hi.count)
        assertEquals("高分（3）\u00b7 自动生成。智能分组按评分、收藏与进度自动生成，仅供查看，不能移出或改名。", SmartGroups.detailHeadContentDescription574(hi))
        // 与可见两行本体同源拼接（可见行零改动由单测锁拼接关系）
        assertEquals(SmartGroups.headerLine(hi) + "。" + SmartGroups.readOnlyHint(), SmartGroups.detailHeadContentDescription574(hi))
    }

    @Test fun cardSubtitleDesc574() {
        // 副行读屏整句：标题，计数 项，条件说明（长条件尾截在读屏可达）
        val fin = SmartGroups.groups((1..12).map { e("f:/f$it", readOverride = true) }, MediaLibrary.SCOPE_LOCAL, now)
            .first { it.kind == SmartGroups.Kind.FINISHED }
        assertEquals(12, fin.count)
        assertEquals("已读完，12 项，已标记读完或进度已完成", SmartGroups.cardSubtitleContentDescription574(fin))
        val hi = SmartGroups.groups(listOf(e("f:/a", rating = 5), e("f:/b", rating = 4), e("f:/c", rating = 4)), MediaLibrary.SCOPE_LOCAL, now)
            .first { it.kind == SmartGroups.Kind.HIGH_RATING }
        assertEquals("高分，3 项，评分 4 星及以上", SmartGroups.cardSubtitleContentDescription574(hi))
    }

    @Test fun regression56_540_142() {
        // 56：分组聚合本体不变（空组过滤、顺序、双作用域过滤）
        val groups = SmartGroups.groups(listOf(e("f:/a", rating = 4), e("v:n1", rating = 5)), MediaLibrary.SCOPE_LOCAL, now)
        assertEquals(listOf(SmartGroups.Kind.HIGH_RATING, SmartGroups.Kind.NOT_STARTED), groups.map { it.kind })
        assertEquals(1, SmartGroups.countOf(SmartGroups.Kind.HIGH_RATING, listOf(e("f:/a", rating = 4)), MediaLibrary.SCOPE_LOCAL, now))
        assertEquals(0, SmartGroups.countOf(SmartGroups.Kind.FINISHED, listOf(e("f:/a", rating = 4)), MediaLibrary.SCOPE_LOCAL, now))
        // 56：可见头行与只读提示本体不变（574 只给读屏加合并/整句口径）
        val ga = SmartGroups.groups(listOf(e("f:/a", rating = 4)), MediaLibrary.SCOPE_LOCAL, now).first { it.kind == SmartGroups.Kind.HIGH_RATING }
        assertEquals("高分（1）\u00b7 自动生成", SmartGroups.headerLine(ga))
        assertEquals("智能分组按评分、收藏与进度自动生成，仅供查看，不能移出或改名。", SmartGroups.readOnlyHint())
        assertEquals(listOf("高分", "收藏", "进行中", "未开始", "已读完", "最近添加"), SmartGroups.Kind.values().map { it.label })
        // 540：卡片标题读屏本体不变（副行整句为其叠加不替代）
        assertEquals("高分", CardInfoDedup.cardTitleContentDescription540("高分"))
        assertEquals("", CardInfoDedup.cardTitleContentDescription540("  "))
        // 142：双作用域计数隔离不变（本地/保险箱不混入同一智能分组）
        val all = listOf(e("f:/a", favorite = true), e("v:n1", favorite = true))
        assertEquals(1, SmartGroups.countOf(SmartGroups.Kind.FAVORITES, all, MediaLibrary.SCOPE_LOCAL, now))
        assertEquals(1, SmartGroups.countOf(SmartGroups.Kind.FAVORITES, all, MediaLibrary.SCOPE_VAULT, now))
    }


}
