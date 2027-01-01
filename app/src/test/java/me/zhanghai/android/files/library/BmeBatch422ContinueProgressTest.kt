package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** B422 near finished, consistency and resume line pure logic. Hand computed. */
class BmeBatch422ContinueProgressTest {

    @Test fun nearFinishedBand() {
        assertEquals("接近看完", CardInfoDedup.nearFinishedText422(95))
        assertEquals("接近看完", CardInfoDedup.nearFinishedText422(99))
        assertEquals("", CardInfoDedup.nearFinishedText422(94))
        assertEquals("", CardInfoDedup.nearFinishedText422(100))
        assertEquals("接近看完", CardInfoDedup.nearFinishedText422(97))
        assertEquals("", CardInfoDedup.nearFinishedText422(-3))
    }

    @Test fun cardDetailConsistency() {
        assertTrue(CardInfoDedup.cardDetailConsistent422(42, 42))
        assertTrue(CardInfoDedup.cardDetailConsistent422(null, null))
        assertFalse(CardInfoDedup.cardDetailConsistent422(42, 43))
        assertFalse(CardInfoDedup.cardDetailConsistent422(null, 0))
        assertFalse(CardInfoDedup.cardDetailConsistent422(0, null))
    }

    @Test fun resumeLinePercentAndRemaining() {
        // pos 50000 of 100000: pct = (50000*100+50000)/100000 = 50 (5050000/100000=50), rem 50000ms = 50s
        assertEquals("已播 50% · 还剩 50 秒", CardInfoDedup.resumeLine422(50000L, 100000L))
        // pos 0: pct 0, rem 100s
        assertEquals("已播 0% · 还剩 100 秒", CardInfoDedup.resumeLine422(0L, 100000L))
        // pos at end: pct 100, rem 0 omitted
        assertEquals("已播 100%", CardInfoDedup.resumeLine422(100000L, 100000L))
        // unknown total empty
        assertEquals("", CardInfoDedup.resumeLine422(5000L, 0L))
        assertEquals("", CardInfoDedup.resumeLine422(5000L, -100L))
        // over clamp: pos 150000 of 100000 -> 100%
        assertEquals("已播 100%", CardInfoDedup.resumeLine422(150000L, 100000L))
        // rounding: 949/1000 -> (94900+500)/1000=95, rem 51ms/1000=0s but rem>0 so shows 0 sec
        assertEquals("已播 95% · 还剩 0 秒", CardInfoDedup.resumeLine422(949L, 1000L))
    }

    @Test fun finishedStateTextStates() {
        assertEquals("已读完", CardInfoDedup.finishedStateText422(42, true))
        assertEquals("已读完 100%", CardInfoDedup.finishedStateText422(100, false))
        assertEquals("已读完 100%", CardInfoDedup.finishedStateText422(100, true))
        assertEquals("接近看完 97%", CardInfoDedup.finishedStateText422(97, false))
        assertEquals("接近看完 95%", CardInfoDedup.finishedStateText422(95, false))
        assertEquals("进度 42%", CardInfoDedup.finishedStateText422(42, false))
        assertEquals("进度 94%", CardInfoDedup.finishedStateText422(94, false))
    }

    @Test fun regression393AndPercent() {
        assertEquals("已读完", CardInfoDedup.progressLineText393(42, true))
        assertEquals("已读完 100%", CardInfoDedup.progressLineText393(100, false))
        assertEquals("进度 42%", CardInfoDedup.percentText(42))
        assertFalse(CardInfoDedup.isFinished(97))
        assertTrue(CardInfoDedup.isFinished(100))
    }
}
