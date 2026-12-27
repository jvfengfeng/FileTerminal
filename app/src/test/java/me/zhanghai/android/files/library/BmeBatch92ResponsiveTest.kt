package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch92ResponsiveTest {

    @Test fun columnsForWidth() {
        // 手工核算（MIN_CARD_WIDTH_DP=120，内容宽=可用-内边距24，间距 8 时总间距=8*(n-1)）：
        // 期望3列宽360(分屏): 内容336，3列需 360+16=376>336 降列；2列需 240+8=248<=336 -> 2
        assertEquals(2, ResponsiveLayout.columnsForWidth(360, 3, 8, 24))
        // 期望3列宽411(普通竖屏): 内容387 >= 376 -> 3
        assertEquals(3, ResponsiveLayout.columnsForWidth(411, 3, 8, 24))
        // 期望3列宽800(横屏/大屏): 内容776 >> 376 -> 保持期望 3（不自动增列，尊重用户密度设置）
        assertEquals(3, ResponsiveLayout.columnsForWidth(800, 3, 8, 24))
        // 期望4列宽360: 内容336，4列需 480+24=504>336；3列需 360+16=376>336；2列需 240+8=248<=336 -> 2
        assertEquals(2, ResponsiveLayout.columnsForWidth(360, 4, 8, 24))
        // 期望4列宽600: 内容576，4列需 504<=576 -> 4
        assertEquals(4, ResponsiveLayout.columnsForWidth(600, 4, 8, 24))
        // 极窄宽200: 内容176，2列需248>176，1列需120<=176 -> 1
        assertEquals(1, ResponsiveLayout.columnsForWidth(200, 3, 8, 24))
        // 未测量(0)回退期望；期望<=0 回退1
        assertEquals(3, ResponsiveLayout.columnsForWidth(0, 3, 8, 24))
        assertEquals(1, ResponsiveLayout.columnsForWidth(400, 0, 8, 24))
        // 间距16 期望3 宽420: 内容396，3列需 360+32=392<=396 -> 3；宽400: 内容376<392，2列需240+16=256<=376 -> 2
        assertEquals(3, ResponsiveLayout.columnsForWidth(420, 3, 16, 24))
        assertEquals(2, ResponsiveLayout.columnsForWidth(400, 3, 16, 24))
        // 内边距吃满(宽20<24): 内容钳0 -> 1
        assertEquals(1, ResponsiveLayout.columnsForWidth(20, 3, 8, 24))
    }

    @Test fun narrowAndScroll() {
        // NARROW_WIDTH_DP=420：419窄、420不窄（<阈值严格）、0未测量不判窄、800不窄
        assertTrue(ResponsiveLayout.isNarrowWidth(419))
        assertFalse(ResponsiveLayout.isNarrowWidth(420))
        assertFalse(ResponsiveLayout.isNarrowWidth(0))
        assertFalse(ResponsiveLayout.isNarrowWidth(800))
        // 横滑判定：需求>可用为真；相等/小于为假；任一<=0 为假
        assertTrue(ResponsiveLayout.needsHorizontalScroll(500, 360))
        assertFalse(ResponsiveLayout.needsHorizontalScroll(360, 360))
        assertFalse(ResponsiveLayout.needsHorizontalScroll(300, 360))
        assertFalse(ResponsiveLayout.needsHorizontalScroll(0, 360))
        assertFalse(ResponsiveLayout.needsHorizontalScroll(500, 0))
    }

    @Test fun dialogMaxHeight() {
        // 手工核算（下限240，ratio钳30..90，max=min(期望,max(屏高*ratio/100,240)) 再抬下限240）：
        // 期望520 屏高800 56% -> 448
        assertEquals(448, ResponsiveLayout.dialogMaxHeightDp(520, 800, 56))
        // 期望520 屏高360(横屏) 56% -> 201->下限240
        assertEquals(240, ResponsiveLayout.dialogMaxHeightDp(520, 360, 56))
        // 期望520 屏高1200 56% -> 672->min(520,672)=520
        assertEquals(520, ResponsiveLayout.dialogMaxHeightDp(520, 1200, 56))
        // 未测量(0) -> max(520,240)=520
        assertEquals(520, ResponsiveLayout.dialogMaxHeightDp(520, 0, 56))
        // ratio越界钳制：10->30，2000*30/100=600，期望520 -> 520
        assertEquals(520, ResponsiveLayout.dialogMaxHeightDp(520, 2000, 10))
        // ratio 95->90，1000*90/100=900，期望460 -> 460
        assertEquals(460, ResponsiveLayout.dialogMaxHeightDp(460, 1000, 95))
        // 期望小于下限240抬到240：期望100 屏高800 56% -> min(100,448)=100 -> 抬240
        assertEquals(240, ResponsiveLayout.dialogMaxHeightDp(100, 800, 56))
    }
}
