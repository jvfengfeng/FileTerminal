package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第334批 媒体库分组详情与添加对话框 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch334GroupDetailDialogTest {

    @Test fun dialogTitleWithNameVariants() {
        // 短组名拼前缀；空名只显前缀；空前缀只显组名；长组名 28 字截尾（前27加省略号）
        assertEquals("添加内容 · 我爱看的书", DialogText.dialogTitleWithName("添加内容", "我爱看的书"))
        assertEquals("添加内容", DialogText.dialogTitleWithName("添加内容", ""))
        assertEquals("添加内容", DialogText.dialogTitleWithName("添加内容", "   "))
        assertEquals("短组", DialogText.dialogTitleWithName("", "短组"))
        val longName = "012345678901234567890123456789" // 30 字符
        assertEquals("添加内容 · 012345678901234567890123456\u2026", DialogText.dialogTitleWithName("添加内容", longName))
    }

    @Test fun longHintGate() {
        assertEquals("", DialogText.longHintText334(null))
        assertEquals("", DialogText.longHintText334("  "))
        assertEquals("没有找到可添加的文件", DialogText.longHintText334(" 没有找到可添加的文件 "))
    }

    @Test fun selectedCountLineVariants() {
        // 勾选数钳非负后拼项数；前缀去空白；总数参数当前不拼入文案（计数行只报已选，调用方以 rows 总数另行呈现不双报）
        assertEquals("勾选要加入分组的内容（已选 3 项）", DialogText.selectedCountLine334("勾选要加入分组的内容（已选 ", 3, 10) + "）")
        assertEquals("已选 0 项", DialogText.selectedCountLine334("已选 ", -2, 10))
        assertEquals("已选 5 项", DialogText.selectedCountLine334(" 已选 ", 5, 0))
    }

    @Test fun groupStatsRegression() {
        // 既有口径回归：总数与已读完后缀拼装不变
        assertEquals("共 0 项", GroupStats.lineOf(GroupStats.Count(0, 0)))
        assertEquals("共 5 项", GroupStats.lineOf(GroupStats.Count(5, 0)))
        assertEquals("共 5 项 · 已读完 2", GroupStats.lineOf(GroupStats.Count(5, 2)))
        assertTrue(DialogText.ellipsizeOneLine("短名") == "短名")
    }
}
