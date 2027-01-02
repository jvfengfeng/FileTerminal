package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第503批：媒体库条目长按/更多菜单与卡片详情信息 UI 纯逻辑（手工核算）。
// 1) 菜单图标分化：customCover/note/rename/tags 四动作图标互不相同（此前同 Edit）；group/refreshCover/star 同源保留；未知回空串（无图）。
// 2) 危险项区分：删除分组/移出分组/移出媒体库/清除进度归危险（error 色），移入回收站（可恢复）与收藏/评分/备注/取消不归危险。
// 3) 继续卡状态项可见性：有真实 MediaItem 才显收藏/已读完/标签/评分状态项；item 为 null 回落隐藏避免假状态。
// 既有口径锁死：卡片底行去重（收藏优先、进度摘要与累计互斥）、百分比文案、手动已读完标记、组内卡标记行、长名 28 字尾截、危险确认按钮只报文案动作。
class BmeBatch503MediaMenuUiTest {

    @Test fun menuIconsDedup503() {
        // 手工核算：四动作图标各异且与既有 folder/refresh/star 口径一致；未知与空回空串。
        assertEquals("image", CardInfoDedup.menuItemIcon503("customCover"))
        assertEquals("note", CardInfoDedup.menuItemIcon503("note"))
        assertEquals("rename", CardInfoDedup.menuItemIcon503("rename"))
        assertEquals("tag", CardInfoDedup.menuItemIcon503("tags"))
        assertEquals("folder", CardInfoDedup.menuItemIcon503("group"))
        assertEquals("refresh", CardInfoDedup.menuItemIcon503("refreshCover"))
        assertEquals("star", CardInfoDedup.menuItemIcon503("favorite"))
        assertEquals("starBorder", CardInfoDedup.menuItemIcon503("rating"))
        assertEquals("", CardInfoDedup.menuItemIcon503("restoreCover"))
        assertEquals("", CardInfoDedup.menuItemIcon503(""))
        val four503 = listOf("customCover", "note", "rename", "tags").map { CardInfoDedup.menuItemIcon503(it) }
        assertEquals(4, four503.toSet().size)
    }

    @Test fun dangerMenuItems503() {
        // 手工核算：删除/移出/清除类归危险；移入回收站可恢复不归危险；普通操作与空文案不归危险。
        assertTrue(CardInfoDedup.dangerMenuItem503("删除分组"))
        assertTrue(CardInfoDedup.dangerMenuItem503("移出分组"))
        assertTrue(CardInfoDedup.dangerMenuItem503("移出媒体库"))
        assertTrue(CardInfoDedup.dangerMenuItem503("清除进度"))
        assertTrue(DialogText.isDangerousLabel("删除"))
        assertFalse(CardInfoDedup.dangerMenuItem503("移入回收站"))
        assertFalse(CardInfoDedup.dangerMenuItem503("收藏"))
        assertFalse(CardInfoDedup.dangerMenuItem503("评分"))
        assertFalse(CardInfoDedup.dangerMenuItem503("编辑备注"))
        assertFalse(CardInfoDedup.dangerMenuItem503("取消"))
        assertFalse(CardInfoDedup.dangerMenuItem503(""))
        assertFalse(DialogText.isDangerousLabel(null))
    }

    @Test fun recentCardStatusActions503() {
        // 手工核算：有 item 才显状态项；无 item 回落隐藏（封面三项与加入分组仍由接线侧保留）。
        assertTrue(CardInfoDedup.recentCardHasStatusActions503(true))
        assertFalse(CardInfoDedup.recentCardHasStatusActions503(false))
    }

    @Test fun cardBottomLineDedupRegression503() {
        // 手工核算既有口径：收藏优先并与进度摘要同行；有进度摘要时不拼累计；无进度摘要回退累计；三皆空回空串。
        assertEquals("★ 收藏 · 读到第 3 章", CardInfoDedup.bottomLine(true, "读到第 3 章", 60000L) { "1 分钟" })
        assertEquals("读到第 3 章", CardInfoDedup.bottomLine(false, "读到第 3 章", 60000L) { "1 分钟" })
        assertEquals("累计 1 分钟", CardInfoDedup.bottomLine(false, null, 60000L) { "1 分钟" })
        assertEquals("", CardInfoDedup.bottomLine(false, null, 0L) { "1 分钟" })
        assertEquals("进度 42%", CardInfoDedup.percentText(42))
        assertEquals("已读完 100%", CardInfoDedup.percentText(100))
        assertEquals("已读完", CardInfoDedup.progressLineText393(42, true))
        assertEquals("★ 收藏 · 已读完", CardInfoDedup.groupMarkLine393(true, true))
        assertEquals("", CardInfoDedup.groupMarkLine393(false, false))
    }

    @Test fun longTitleAndDialogTextRegression503() {
        // 手工核算既有口径：28 字尾截（含省略号共 28）；恰界原样；短名原样；空回空串；危险确认按钮只报文案动作原串。
        val longName503 = "a".repeat(35)
        val clipped503 = DialogText.ellipsizeOneLine(longName503)
        assertEquals(28, clipped503.length)
        assertTrue(clipped503.endsWith("…"))
        assertEquals("短名", DialogText.ellipsizeOneLine("短名"))
        assertEquals("", DialogText.ellipsizeOneLine(""))
        assertEquals("删除", DialogText.dangerConfirmLabel("删除"))
        assertEquals("移出媒体库", DialogText.dangerConfirmLabel(" 移出媒体库 "))
        assertEquals(null, DialogText.dedupTitleFromBody("清空回收站", "没有重复").let { if (it == "没有重复") null else it })
    }
}
