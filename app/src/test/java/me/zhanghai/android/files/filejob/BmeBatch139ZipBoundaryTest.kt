package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第139批：ZIP 解压边界纯逻辑单测（断言手工复算）。
 *  解压炸弹条目数/总量上限、空包与全路径不安全包失败判定。纯逻辑无需 Robolectric。 */
class BmeBatch139ZipBoundaryTest {

    @Test fun extractCaps() {
        // 条目数上限 50000：501 项与 500 号边界逐项算清（count > MAX 才超）
        assertFalse(ZipArchiveRules.entryCountExceeded(0))
        assertFalse(ZipArchiveRules.entryCountExceeded(500))
        assertFalse(ZipArchiveRules.entryCountExceeded(ZipArchiveRules.MAX_EXTRACT_ENTRIES))
        assertTrue(ZipArchiveRules.entryCountExceeded(ZipArchiveRules.MAX_EXTRACT_ENTRIES + 1))
        assertTrue(ZipArchiveRules.entryCountExceeded(100000))
        // 总量上限 4GiB=4294967296：恰满不触发、超 1 字节触发；负值（未累计）不触发
        assertEquals(4294967296L, ZipArchiveRules.MAX_EXTRACT_TOTAL_BYTES)
        assertFalse(ZipArchiveRules.totalExceedsLimit(0L))
        assertFalse(ZipArchiveRules.totalExceedsLimit(-1L))
        assertFalse(ZipArchiveRules.totalExceedsLimit(4294967296L))
        assertTrue(ZipArchiveRules.totalExceedsLimit(4294967297L))
    }

    @Test fun emptyAndUnsafePackagesFail() {
        // 空包（0 条目）：明确空包文案整包失败，不再静默报成功
        assertEquals("压缩包为空，没有可解压的条目", ZipArchiveRules.extractEmptyMessage(0, 0, 0))
        // 全部条目因 ../ / 绝对路径被跳过：路径不安全文案
        assertEquals("压缩包内的条目路径不安全，已全部跳过", ZipArchiveRules.extractEmptyMessage(3, 0, 3))
        assertEquals("压缩包内的条目路径不安全，已全部跳过", ZipArchiveRules.extractEmptyMessage(1, 0, 1))
        // 只要解出任一条目即成功
        assertNull(ZipArchiveRules.extractEmptyMessage(3, 1, 2))
        assertNull(ZipArchiveRules.extractEmptyMessage(1, 1, 0))
        // 无解出但残余为用户主动跳过冲突（skippedUnsafe < total）：按成功处理
        assertNull(ZipArchiveRules.extractEmptyMessage(3, 0, 0))
        assertNull(ZipArchiveRules.extractEmptyMessage(3, 0, 1))
    }

    @Test fun slipPathsStillRejected() {
        // 既有穿越/绝对路径口径回归（139 批新增计数不放宽判定）
        assertNull(ZipArchiveRules.safeExtractPath("../../evil.txt"))
        assertNull(ZipArchiveRules.safeExtractPath("a/../../evil.txt"))
        assertNull(ZipArchiveRules.safeExtractPath("/abs/evil.txt"))
        assertNull(ZipArchiveRules.safeExtractPath("C:/evil.txt"))
        assertEquals("sub/ok.txt", ZipArchiveRules.safeExtractPath("sub/ok.txt"))
    }
}
