package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaTapZone
import me.zhanghai.android.files.ui.reader.NovelBarFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch36Test {

    @Test fun listRowHeightRules() {
        assertEquals("list_row_height", ListRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), ListRowHeight.LABELS)
        assertEquals(listOf(56, 72, 88), ListRowHeight.ROW_VALUES_DP)
        assertEquals(listOf(36, 44, 52), ListRowHeight.COVER_VALUES_DP)
        assertEquals(1, ListRowHeight.DEFAULT_INDEX)
        assertEquals(72, ListRowHeight.DEFAULT_ROW_DP)
        assertEquals(44, ListRowHeight.DEFAULT_COVER_DP)
        assertEquals(56, ListRowHeight.rowDpOf(0))
        assertEquals(72, ListRowHeight.rowDpOf(1))
        assertEquals(88, ListRowHeight.rowDpOf(2))
        assertEquals(36, ListRowHeight.coverDpOf(0))
        assertEquals(44, ListRowHeight.coverDpOf(1))
        assertEquals(52, ListRowHeight.coverDpOf(2))
        assertEquals(72, ListRowHeight.rowDpOf(99))
        assertEquals(44, ListRowHeight.coverDpOf(-1))
        assertEquals(1, ListRowHeight.restoreIndex(99))
        assertEquals(0, ListRowHeight.step(0, -1))
        assertEquals(2, ListRowHeight.step(2, 1))
        assertEquals(2, ListRowHeight.step(1, 1))
        assertEquals("紧凑", ListRowHeight.label(0))
        assertEquals("标准", ListRowHeight.label(1))
        assertEquals("宽松", ListRowHeight.label(2))
    }

    @Test fun mangaTapZoneRules() {
        assertEquals("tap_zone", MangaTapZone.PREF_KEY)
        assertEquals(listOf("窄", "标准", "宽"), MangaTapZone.LABELS)
        assertEquals(1, MangaTapZone.DEFAULT_INDEX)
        assertEquals(0.15f, MangaTapZone.edgeOf(0), 0.0001f)
        assertEquals(0.30f, MangaTapZone.DEFAULT_EDGE, 0.0001f)
        assertEquals(0.40f, MangaTapZone.edgeOf(2), 0.0001f)
        assertEquals(0.30f, MangaTapZone.edgeOf(99), 0.0001f)
        assertEquals(1, MangaTapZone.restoreIndex(99))
        assertEquals(0, MangaTapZone.step(0, -1))
        assertEquals(2, MangaTapZone.step(2, 1))
        assertEquals(2, MangaTapZone.step(1, 1))
        assertEquals("窄", MangaTapZone.label(0))
        assertEquals("标准", MangaTapZone.label(1))
        assertEquals("宽", MangaTapZone.label(2))
        // 手算口径：标准档 edge=0.30，LTR fraction<0.30 PREV、>0.70 NEXT、边界(0.30/0.70)归 CENTER（与旧版严格不等号一致）
        assertEquals(MangaTapZone.Zone.PREV, MangaTapZone.zoneOf(1, 0.0f, false))
        assertEquals(MangaTapZone.Zone.PREV, MangaTapZone.zoneOf(1, 0.29f, false))
        assertEquals(MangaTapZone.Zone.CENTER, MangaTapZone.zoneOf(1, 0.30f, false))
        assertEquals(MangaTapZone.Zone.CENTER, MangaTapZone.zoneOf(1, 0.50f, false))
        assertEquals(MangaTapZone.Zone.CENTER, MangaTapZone.zoneOf(1, 0.70f, false))
        assertEquals(MangaTapZone.Zone.NEXT, MangaTapZone.zoneOf(1, 0.71f, false))
        assertEquals(MangaTapZone.Zone.NEXT, MangaTapZone.zoneOf(1, 1.0f, false))
        // 窄档 edge=0.15：0.20 归中央、0.10 上一页、0.90 下一页
        assertEquals(MangaTapZone.Zone.PREV, MangaTapZone.zoneOf(0, 0.10f, false))
        assertEquals(MangaTapZone.Zone.CENTER, MangaTapZone.zoneOf(0, 0.20f, false))
        assertEquals(MangaTapZone.Zone.NEXT, MangaTapZone.zoneOf(0, 0.90f, false))
        // 宽档 edge=0.40：0.35 上一页、0.65 下一页、0.50 中央
        assertEquals(MangaTapZone.Zone.PREV, MangaTapZone.zoneOf(2, 0.35f, false))
        assertEquals(MangaTapZone.Zone.CENTER, MangaTapZone.zoneOf(2, 0.50f, false))
        assertEquals(MangaTapZone.Zone.NEXT, MangaTapZone.zoneOf(2, 0.65f, false))
        // RTL 镜像：左侧 NEXT、右侧 PREV（标准档）
        assertEquals(MangaTapZone.Zone.NEXT, MangaTapZone.zoneOf(1, 0.10f, true))
        assertEquals(MangaTapZone.Zone.CENTER, MangaTapZone.zoneOf(1, 0.50f, true))
        assertEquals(MangaTapZone.Zone.PREV, MangaTapZone.zoneOf(1, 0.90f, true))
        // 钳制：越界钳到 [0,1]，NaN 归中央
        assertEquals(MangaTapZone.Zone.PREV, MangaTapZone.zoneOf(1, -0.5f, false))
        assertEquals(MangaTapZone.Zone.NEXT, MangaTapZone.zoneOf(1, 1.5f, false))
        assertEquals(MangaTapZone.Zone.CENTER, MangaTapZone.zoneOf(1, Float.NaN, false))
        assertTrue(MangaTapZone.edgeOf(0) < MangaTapZone.edgeOf(1))
        assertTrue(MangaTapZone.edgeOf(1) < MangaTapZone.edgeOf(2))
    }

    @Test fun novelBarFontSizeRules() {
        assertEquals("bar_font_size", NovelBarFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), NovelBarFontSize.LABELS)
        assertEquals(listOf(12, 14, 16), NovelBarFontSize.SP_VALUES)
        assertEquals(1, NovelBarFontSize.DEFAULT_INDEX)
        assertEquals(14, NovelBarFontSize.DEFAULT_SP)
        assertEquals(12, NovelBarFontSize.spOf(0))
        assertEquals(14, NovelBarFontSize.spOf(1))
        assertEquals(16, NovelBarFontSize.spOf(2))
        assertEquals(14, NovelBarFontSize.spOf(99))
        assertEquals(14, NovelBarFontSize.spOf(-1))
        assertEquals(1, NovelBarFontSize.restoreIndex(99))
        assertEquals(0, NovelBarFontSize.step(0, -1))
        assertEquals(2, NovelBarFontSize.step(2, 1))
        assertEquals(2, NovelBarFontSize.step(1, 1))
        assertEquals("小", NovelBarFontSize.label(0))
        assertEquals("中", NovelBarFontSize.label(1))
        assertEquals("大", NovelBarFontSize.label(2))
    }
}