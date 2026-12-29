package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch247DialogMenuDedupTest {

    @Test fun bodyCancelButtonHiddenWhileRunning() {
        // 运行中正文区不另设同文取消（底部唯一）；非运行同样不设（无取消语义）
        assertFalse(DialogText.shouldShowBodyCancelButton(running = true))
        assertFalse(DialogText.shouldShowBodyCancelButton(running = false))
    }

    @Test fun buttonShortWhenTitleEquals() {
        // 标题与按钮严格相等且在短映射表内改短形；不等/空/表外原样
        assertEquals("移入", DialogText.buttonLabelWhenTitleEquals("移入保险箱", "移入保险箱"))
        assertEquals("移入", DialogText.buttonLabelWhenTitleEquals("移入回收站", "移入回收站"))
        assertEquals("移入保险箱", DialogText.buttonLabelWhenTitleEquals("确认导入", "移入保险箱"))
        assertEquals("删除", DialogText.buttonLabelWhenTitleEquals("删除", "删除"))
        assertEquals("", DialogText.buttonLabelWhenTitleEquals("移入保险箱", ""))
        assertEquals("移入保险箱", DialogText.buttonLabelWhenTitleEquals("", "移入保险箱"))
        assertEquals("移入", DialogText.buttonLabelWhenTitleEquals(" 移入保险箱 ", " 移入保险箱 "))
        // 既有危险判定与标题正文去重不变（第88批口径复核）
        assertTrue(DialogText.isDangerousLabel("彻底删除"))
        assertFalse(DialogText.isDangerousLabel("移入回收站"))
        assertEquals("确定继续吗？其中全部条目将被彻底删除。", DialogText.dedupTitleFromBody("清空回收站", "确定清空回收站吗？其中全部条目将被彻底删除。"))
    }

    @Test fun dialogTitleTruncation() {
        // 手工复算：28 字原样、29 字截到 28（含省略号）；空/空格修剪；既有 ellipsizeOneLine 口径复核
        val s28 = "a".repeat(28)
        assertEquals(s28, DialogText.dialogTitleText(s28))
        val out29 = DialogText.dialogTitleText("a".repeat(29))
        assertEquals(28, out29.length)
        assertTrue(out29.endsWith("\u2026"))
        assertEquals("photo.jpg", DialogText.dialogTitleText("  photo.jpg  "))
        assertEquals("", DialogText.dialogTitleText(null))
        assertEquals("", DialogText.dialogTitleText("   "))
        assertEquals("abcd" + "\u2026", DialogText.ellipsizeOneLine("abcdeX", 5))
    }
}
