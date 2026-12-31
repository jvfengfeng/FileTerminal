package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第327批 媒体库网格多选与工具栏 UI 重叠复查纯逻辑单测（手工复算）。 */
class BmeBatch327MediaGridDedupTest {

    @Test fun percentTextGatedWhenBottomSpent() {
        // 底部行已报累计时长时百分比文案收口为空串
        assertEquals("", CardInfoDedup.percentTextGatedByBottomSpent(50, true))
        assertEquals("", CardInfoDedup.percentTextGatedByBottomSpent(100, true))
        // 未报累计时长时沿用既有 percentText 口径
        assertEquals("进度 50%", CardInfoDedup.percentTextGatedByBottomSpent(50, false))
        assertEquals("已读完 100%", CardInfoDedup.percentTextGatedByBottomSpent(100, false))
        assertEquals("进度 0%", CardInfoDedup.percentTextGatedByBottomSpent(0, false))
    }

    @Test fun percentTextClampingUnchanged() {
        // 既有钳制口径回归：负值钳0、超100钳已读完
        assertEquals("进度 0%", CardInfoDedup.percentText(-5))
        assertEquals("已读完 100%", CardInfoDedup.percentText(150))
        assertEquals("进度 33%", CardInfoDedup.percentText(33))
    }

    @Test fun statsTextGateStillHolds() {
        // 第259批口径回归：多选时统计行隐藏、批量条计数单一来源
        assertTrue(!TransientSelection.shouldShowStatsText(true))
        assertTrue(TransientSelection.shouldShowStatsText(false))
    }
}
