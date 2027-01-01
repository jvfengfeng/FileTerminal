package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BmeBatch408GroupPickerTest {
    @Test fun newGroupNameErrorClassification() {
        val existing = listOf("科幻", "history")
        // 合法名返 null（空白修剪后判定）
        assertNull(DialogText.newGroupNameError408("新分组", existing))
        assertNull(DialogText.newGroupNameError408(" 历史 ", emptyList()))
        // 空与纯空白（含全角空格）归一为空
        assertEquals("分组名不能为空", DialogText.newGroupNameError408("", existing))
        assertEquals("分组名不能为空", DialogText.newGroupNameError408("   ", existing))
        assertEquals("分组名不能为空", DialogText.newGroupNameError408("　", existing))
        assertEquals("分组名不能为空", DialogText.newGroupNameError408(null, existing))
        // 重名：精确、大小写不敏感、带空白、全角空格等价
        assertEquals("已存在同名分组", DialogText.newGroupNameError408("科幻", existing))
        assertEquals("已存在同名分组", DialogText.newGroupNameError408("HISTORY", existing))
        assertEquals("已存在同名分组", DialogText.newGroupNameError408(" history ", existing))
        // 既有 validate 回归：空集合法
        assertEquals(GroupNameValidation.Status.OK, GroupNameValidation.validate("a", emptyList()).status)
    }
    @Test fun groupRowStateAndCount() {
        assertEquals("已选", DialogText.groupRowState408(true))
        assertEquals("", DialogText.groupRowState408(false))
        assertEquals("共 0 项", DialogText.groupRowCount408(0))
        assertEquals("共 12 项", DialogText.groupRowCount408(12))
        assertEquals("共 0 项", DialogText.groupRowCount408(-3))
        // 第334批回归：计数行与标题拼装口径不变
        assertEquals("已选 2 项", DialogText.selectedCountLine334("已选", 2, 5).substringBefore(" 项") + " 项")
    }
    @Test fun ellipsizeRegression() {
        assertEquals("a.txt", DialogText.ellipsizeOneLine("a.txt"))
        val long28 = DialogText.ellipsizeOneLine("abcdefghijklmnopqrstuvwxyz0123456789")
        assertEquals(28, long28.length)
        assertEquals("共 3 项", DialogText.groupRowCount408(3))
    }
}
