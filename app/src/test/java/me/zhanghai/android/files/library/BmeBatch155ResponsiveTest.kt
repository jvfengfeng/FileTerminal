package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch155ResponsiveTest {

    @Test fun mainGridNarrowDowngrade() {
        // 手工复算（最小卡宽120、内边距24、总间距=间距乘(col-1)）：
        // 分屏半宽360且用户4列间距10：内容336，4列需480+30=510，3列需360+20=380，均大于336；2列需240+10=250达标 -> 2
        assertEquals(2, ResponsiveLayout.columnsForWidth(360, 4, 10, 24))
        // 分屏半宽360且用户4列间距6：4列需498、3列需372，均大于336 -> 2
        assertEquals(2, ResponsiveLayout.columnsForWidth(360, 4, 6, 24))
        // 极窄半宽300且用户3列间距6：内容276，3列需372大于276，2列需246达标 -> 2
        assertEquals(2, ResponsiveLayout.columnsForWidth(300, 3, 6, 24))
        // 常规竖屏411且用户3列间距10：内容387，3列需380达标 -> 3（不误降）
        assertEquals(3, ResponsiveLayout.columnsForWidth(411, 3, 10, 24))
        // 横屏800且用户4列间距14：内容776，4列需522达标 -> 4（不误降）
        assertEquals(4, ResponsiveLayout.columnsForWidth(800, 4, 14, 24))
        // 用户2列在窄宽360间距10：内容336，2列需250达标 -> 2（下限不低于用户选择中的1列钳制）
        assertEquals(2, ResponsiveLayout.columnsForWidth(360, 2, 10, 24))
        // 未测量宽0回退用户列数（尊重偏好，不擅降）
        assertEquals(4, ResponsiveLayout.columnsForWidth(0, 4, 10, 24))
    }

    @Test fun pdfSettingsDialogCap() {
        // 手工复算 dialogMaxHeightDp（下限240、比例钳30至90、屏高乘比例整除）：
        // 横屏矮高360取56%得201，钳下限240
        assertEquals(240, ResponsiveLayout.dialogMaxHeightDp(520, 360, 56))
        // 竖屏800取56%得448，不超期望520 -> 448
        assertEquals(448, ResponsiveLayout.dialogMaxHeightDp(520, 800, 56))
        // 期望520在高屏1200取56%得672，取小520
        assertEquals(520, ResponsiveLayout.dialogMaxHeightDp(520, 1200, 56))
    }

    @Test fun narrowFlags() {
        assertTrue(ResponsiveLayout.isNarrowWidth(360))
        assertFalse(ResponsiveLayout.isNarrowWidth(800))
        // 序号行需求宽复算：勾选区约48加间距8加起始110加间距8加位数100=274；半宽对话框可用约300时不溢出、极窄240时需横滑(改weight后以此判定对照)
        assertFalse(ResponsiveLayout.needsHorizontalScroll(274, 300))
        assertTrue(ResponsiveLayout.needsHorizontalScroll(274, 240))
    }
}
