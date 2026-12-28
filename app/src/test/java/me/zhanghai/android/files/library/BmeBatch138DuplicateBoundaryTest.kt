package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第138批：哈希校验/重复检测边界纯逻辑单测（断言手工复算）。
 *  空文件排除、样本范围、扫描中途变化判定、批量移走结果文案。纯逻辑无需 Robolectric。 */
class BmeBatch138DuplicateBoundaryTest {

    private fun dup(path: String, size: Long, modifiedAt: Long, hash: String) =
        DuplicateFiles.Entry(path, path.substringAfterLast("/"), size, modifiedAt, hash)

    @Test fun emptyFilesNotGrouped() {
        // 空文件全同哈希（真实空文件摘要 e3b0...）旧口径成一组可释放 0；现 size<=0 一律不入组
        val emptyHash = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        val groups = DuplicateFiles.groups(listOf(
            dup("/a/zero.bin", 0L, 1L, emptyHash),
            dup("/b/zero.bin", 0L, 2L, emptyHash),
            dup("/c/big.bin", 100L, 3L, "h1"),
            dup("/d/big.bin", 100L, 4L, "h1")
        ))
        assertEquals(1, groups.size)
        assertEquals("h1", groups.single().hash)
        assertEquals(100L, groups.single().reclaimableBytes)
        // 负 size 同样排除
        assertTrue(DuplicateFiles.groups(listOf(dup("/a/n.bin", -1L, 1L, "hn"), dup("/b/n.bin", -1L, 2L, "hn"))).isEmpty())
    }

    @Test fun sampleRangesCoverHeadAndTail() {
        // BLOCK=65536: 短文件只读首块 [0,size)；恰满一块同理；大文件首块+尾块，尾块起点 size-65536
        assertEquals(listOf(0L until 100L), DuplicateFiles.sampleRanges(100L))
        assertEquals(listOf(0L until 65536L), DuplicateFiles.sampleRanges(65536L))
        assertEquals(listOf(0L until 65536L, 4464L until 70000L), DuplicateFiles.sampleRanges(70000L))
        // 200000: 尾块起点 200000-65536=134464，尾块终点 200000（exclusive 200000）
        val big = DuplicateFiles.sampleRanges(200000L)
        assertEquals(2, big.size)
        assertEquals(0L, big[0].first); assertEquals(65535L, big[0].last)
        assertEquals(134464L, big[1].first); assertEquals(199999L, big[1].last)
        // 空/负大小无区间
        assertTrue(DuplicateFiles.sampleRanges(0L).isEmpty())
        assertTrue(DuplicateFiles.sampleRanges(-5L).isEmpty())
    }

    @Test fun sizeUnchangedGuardsMidScanEdit() {
        assertTrue(DuplicateFiles.sizeUnchanged(100L, 100L))
        assertFalse(DuplicateFiles.sizeUnchanged(100L, 50L))
        assertFalse(DuplicateFiles.sizeUnchanged(100L, 200L))
        // 任一为未知（<=0）按一致（由空文件排除与调用方跳过兜底）
        assertTrue(DuplicateFiles.sizeUnchanged(0L, 100L))
        assertTrue(DuplicateFiles.sizeUnchanged(100L, -1L))
        assertTrue(DuplicateFiles.sizeUnchanged(0L, -1L))
    }

    @Test fun trashResultTextPartialFailure() {
        assertEquals("已移入回收站 3 项", DuplicateFiles.trashResultText(3, 3))
        assertEquals("已移入回收站 0 项（另有 2 项未移入，可能已被删除或移动，可重新扫描）", DuplicateFiles.trashResultText(0, 2))
        assertEquals("已移入回收站 1 项（另有 1 项未移入，可能已被删除或移动，可重新扫描）", DuplicateFiles.trashResultText(1, 2))
    }
}
