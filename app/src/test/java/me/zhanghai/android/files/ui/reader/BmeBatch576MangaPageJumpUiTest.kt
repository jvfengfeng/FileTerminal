
package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.reader.MangaPaging
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第576批：漫画阅读器页码跳转界面 UI 复查纯逻辑（手工核算）。
// 1) ReaderPageLine.jumpTargetLine576：双页落点预告（输入第二页吸附跨页区间，与 367/417 同源）。
// 2) ReaderPageLine.jumpDialogContentDescription576：说明两行读屏合并整句（当前行+钳制说明）。
// 既有口径回归：528 可提交门与当前行、432 标签与钳制说明、351 滑杆、367/414/417 双页区间与气泡、519 步进端点。
class BmeBatch576MangaPageJumpUiTest {

    @Test fun jumpTarget576() {
        // 双页：输入任一页均预告所在跨页区间（第二页吸附回区间首页口径）
        assertEquals("将跳转到第 3-4 页", ReaderPageLine.jumpTargetLine576("4", 20, 2, false))
        assertEquals("将跳转到第 3-4 页", ReaderPageLine.jumpTargetLine576("3", 20, 2, false))
        assertEquals("将跳转到第 19-20 页", ReaderPageLine.jumpTargetLine576("20", 20, 2, false))
        // 双页封面单独：首页单页预告、第二页落 2-3 区间
        assertEquals("将跳转到第 1 页", ReaderPageLine.jumpTargetLine576("1", 20, 2, true))
        assertEquals("将跳转到第 2-3 页", ReaderPageLine.jumpTargetLine576("2", 20, 2, true))
        // 单页/条漫(per=1)：回落单页预告；末跨页仅一页（21 页双页看末页）同回落单页
        assertEquals("将跳转到第 5 页", ReaderPageLine.jumpTargetLine576("5", 20, 1, false))
        assertEquals("将跳转到第 20 页", ReaderPageLine.jumpTargetLine576("999", 20, 1, false))
        assertEquals("将跳转到第 21 页", ReaderPageLine.jumpTargetLine576("21", 21, 2, false))
        // 不可解析/无总页：回空串不显预告（与 528 禁用门同源防误导）
        assertEquals("", ReaderPageLine.jumpTargetLine576("", 20, 2, false))
        assertEquals("", ReaderPageLine.jumpTargetLine576("abc", 20, 2, false))
        assertEquals("", ReaderPageLine.jumpTargetLine576(null, 20, 2, false))
        assertEquals("", ReaderPageLine.jumpTargetLine576("5", 0, 2, false))
    }

    @Test fun jumpDialogDesc576() {
        // 当前行 + 钳制说明合并一条（可见两行本体不变，只收口读屏碎文两格）
        assertEquals("当前第 5 / 20 页。超出范围会自动钳到第一页或最后一页。", ReaderPageLine.jumpDialogContentDescription576(4, 20))
        assertEquals("当前第 20 / 20 页。超出范围会自动钳到第一页或最后一页。", ReaderPageLine.jumpDialogContentDescription576(19, 20))
        // 无总页：当前行空回仅钳制说明句
        assertEquals("超出范围会自动钳到第一页或最后一页。", ReaderPageLine.jumpDialogContentDescription576(0, 0))
        assertEquals("超出范围会自动钳到第一页或最后一页。", ReaderPageLine.jumpDialogContentDescription576(3, -2))
    }

    @Test fun regression528_432_367_417_519() {
        // 528：可提交门与当前行本体不变（576 预告只在可提交时非空，与门同源）
        assertTrue(ReaderPageLine.jumpCanSubmit528("4", 20))
        assertFalse(ReaderPageLine.jumpCanSubmit528("", 20))
        assertEquals("当前第 5 / 20 页", ReaderPageLine.jumpCurrentLine528(4, 20))
        assertEquals("", ReaderPageLine.jumpCurrentLine528(0, 0))
        // 432：标签与钳制说明本体不变
        assertEquals("页码（1..20）", ReaderPageLine.jumpFieldLabel432(20))
        assertEquals("页码", ReaderPageLine.jumpFieldLabel432(0))
        assertEquals("超出范围会自动钳到第一页或最后一页。", ReaderPageLine.jumpHelperText432())
        // 367/414/417：双页区间与气泡口径不变（576 预告区间为其同源复用）
        assertEquals("3-4 / 20", ReaderPageLine.bubblePageText417(2, 20, 2, false))
        assertEquals("3-4 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(2, 20, 2, false, "", ""))
        assertEquals(2, ReaderPageLine.perSpreadOfMode417(1))
        assertEquals(1, ReaderPageLine.perSpreadOfMode417(0))
        assertEquals(1, ReaderPageLine.perSpreadOfMode417(2))
        // 519：步进端点本体不变
        assertTrue(ReaderPageLine.mangaStepIsMin519(0, 3))
        assertTrue(ReaderPageLine.mangaStepIsMax519(2, 3))
        // MangaPaging 解析/回填同源回归
        assertEquals(9, MangaPaging.pageFromInput("10", 20) ?: -1)
        assertEquals(19, MangaPaging.pageFromInput("999", 20) ?: -1)
        assertEquals(5, MangaPaging.displayPage(4, 20))
    }
}
