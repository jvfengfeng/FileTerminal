package me.zhanghai.android.files.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第343批 书签管理与添加书签界面 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch343BookmarkUiTest {

    @Test fun listNameKeepsInvalidSuffix() {
        // 列表名行：有效名 28 字内原样（trim 后），超限截尾 27 字加省略号共 28 字
        assertEquals("我的照片", BookmarkEntryRules.listBookmarkName343("我的照片", true))
        assertEquals("我的照片", BookmarkEntryRules.listBookmarkName343("  我的照片  ", true))
        assertEquals("a".repeat(28), BookmarkEntryRules.listBookmarkName343("a".repeat(28), true))
        assertEquals("a".repeat(27) + "…", BookmarkEntryRules.listBookmarkName343("a".repeat(40), true))
        assertEquals("", BookmarkEntryRules.listBookmarkName343(null, true))
        // 失效名：后缀恒完整保留，总长上限 28 字（名预算 23 字，超限截尾 22 字加省略号）
        assertEquals("我的照片（已失效）", BookmarkEntryRules.listBookmarkName343("我的照片", false))
        assertEquals("a".repeat(23) + "（已失效）", BookmarkEntryRules.listBookmarkName343("a".repeat(23), false))
        assertEquals("a".repeat(22) + "…（已失效）", BookmarkEntryRules.listBookmarkName343("a".repeat(24), false))
        assertEquals("（已失效）", BookmarkEntryRules.listBookmarkName343("", false))
        assertEquals(28, BookmarkEntryRules.listBookmarkName343("a".repeat(40), false).length)
        assertTrue(BookmarkEntryRules.listBookmarkName343("a".repeat(40), false).endsWith("（已失效）"))
    }

    @Test fun editPathMidEllipsis() {
        // 编辑对话框路径展示：64 字内原样（trim 后），超限中段省略共 64 字保首尾
        assertEquals("", BookmarkEntryRules.editPathText343(null))
        assertEquals("", BookmarkEntryRules.editPathText343("  "))
        assertEquals("/a/b", BookmarkEntryRules.editPathText343("  /a/b  "))
        val long = "/storage/emulated/0/DCIM/Camera/" + "x".repeat(60)
        val shown = BookmarkEntryRules.editPathText343(long)
        assertEquals(64, shown.length)
        assertTrue(shown.startsWith("/storage/emulated/0/DCIM/Camera"))
        assertTrue(shown.endsWith("x".repeat(32)))
        assertEquals("y".repeat(31) + "…" + "y".repeat(32), BookmarkEntryRules.editPathText343("y".repeat(70)))
    }

    @Test fun removeTitleAndBaseRegression() {
        // 删除确认标题：28 字内原样，超限省略号开头保留尾段共 28 字（第337批同口径）
        assertEquals("我的照片", BookmarkEntryRules.removeConfirmTitle343("我的照片"))
        assertEquals("b".repeat(28), BookmarkEntryRules.removeConfirmTitle343("b".repeat(28)))
        assertEquals("…" + "a".repeat(27), BookmarkEntryRules.removeConfirmTitle343("a".repeat(40)))
        assertEquals("", BookmarkEntryRules.removeConfirmTitle343(null))
        // 回归：路径副行去重与抽屉标题口径不变（第248与342批）
        assertEquals("/storage/emulated/0/DCIM", BookmarkEntryRules.displayPathText("/storage/emulated/0/DCIM/Camera", "Camera"))
        assertEquals("我的照片（已失效）", BookmarkEntryRules.drawerBookmarkTitle342("我的照片", false))
    }
}