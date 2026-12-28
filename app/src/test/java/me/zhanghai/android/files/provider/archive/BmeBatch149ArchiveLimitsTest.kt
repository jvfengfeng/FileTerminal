package me.zhanghai.android.files.provider.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第149批：归档浏览边界纯逻辑单测（断言手工推导）。
 *  条目上限：50000 不超限、50001 超限；段级归一：父引用在深度为零时逃出根之下（false），
 *  正常段与单点段不逃出（true），两点段回退一层后仍在根之下（true）；纯父引用链归一后剩余名段为零即落根。
 *  说明：本测只覆盖 ArchiveLimits 纯函数（无 Android/Paths 依赖），归档读取侧与浏览判定改动点需 CI 与
 *  模拟器复核嵌套归档点击进入、加密归档浏览密码提示与超大条目数归档明确失败。 */
class BmeBatch149ArchiveLimitsTest {

    @Test fun entryLimitBoundary() {
        // 手工复算：上限 50000，计数等于上限不超限，上限加一超限，零不超限。
        assertEquals(50000, ArchiveLimits.MAX_ENTRY_COUNT)
        assertFalse(ArchiveLimits.exceedsEntryLimit(0))
        assertFalse(ArchiveLimits.exceedsEntryLimit(49999))
        assertFalse(ArchiveLimits.exceedsEntryLimit(50000))
        assertTrue(ArchiveLimits.exceedsEntryLimit(50001))
        assertTrue(ArchiveLimits.exceedsEntryLimit(100000))
        assertEquals("条目数上限 50000", ArchiveLimits.limitDescription())
    }

    @Test fun parentRefSegmentDetected() {
        // 手工复算：两点段精确相等才命中；单点段、三点段、含点普通段、空段均不命中。
        assertTrue(ArchiveLimits.isParentRefSegment(".."))
        assertFalse(ArchiveLimits.isParentRefSegment("."))
        assertFalse(ArchiveLimits.isParentRefSegment("..."))
        assertFalse(ArchiveLimits.isParentRefSegment("a..b"))
        assertFalse(ArchiveLimits.isParentRefSegment(""))
    }

    @Test fun rootAfterNormalizeDetected() {
        // 手工复算：归一后剩余名段为零即落根；两个以上名段未落根。
        assertTrue(ArchiveLimits.isRootAfterNormalize(0))
        assertFalse(ArchiveLimits.isRootAfterNormalize(1))
        assertFalse(ArchiveLimits.isRootAfterNormalize(3))
    }

    @Test fun staysUnderRootMatchesNormalize() {
        // 手工复算栈深度：空列表深度 0 不逃出；单段根下深度 1 不逃出；单点段忽略不逃出；
        // 父引用在深度 0 逃出；一段加父引用回退到 0 不逃出；两段加两次父引用回退到 0 不逃出；
        // 一段加两次父引用第二次在深度 0 逃出；空段忽略按单点段口径。
        assertTrue(ArchiveLimits.staysUnderRoot(emptyList()))
        assertTrue(ArchiveLimits.staysUnderRoot(listOf("a")))
        assertTrue(ArchiveLimits.staysUnderRoot(listOf(".", "a")))
        assertFalse(ArchiveLimits.staysUnderRoot(listOf("..", "a")))
        assertTrue(ArchiveLimits.staysUnderRoot(listOf("a", "..")))
        assertTrue(ArchiveLimits.staysUnderRoot(listOf("a", "b", "..", "..")))
        assertFalse(ArchiveLimits.staysUnderRoot(listOf("a", "..", "..")))
        assertTrue(ArchiveLimits.staysUnderRoot(listOf("", "a")))
        assertFalse(ArchiveLimits.staysUnderRoot(listOf("..")))
    }
}
