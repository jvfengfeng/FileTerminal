package me.zhanghai.android.files.filejob

import me.zhanghai.android.files.provider.archive.ArchiveLimits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第212批：压缩包解压安全纯逻辑单测（断言手工复算）。
 *  解压冲突改名净化不带出单级名；归档浏览原始条目父引用逃出根判穿越丢弃。 */
class BmeBatch212ArchiveExtractSafetyTest {

    @Test fun extractRenameSanitized() {
        // 手工复算：分隔符折空白再折叠，穿越片段去掉，首点裁掉，结果空回退原名
        assertEquals("b", ZipArchiveRules.safeRenameName("../b", "a.txt"))
        assertEquals("b", ZipArchiveRules.safeRenameName("..\\\\b", "a.txt"))
        assertEquals("a.txt", ZipArchiveRules.safeRenameName("..", "a.txt"))
        assertEquals("a.txt", ZipArchiveRules.safeRenameName("", "a.txt"))
        assertEquals("a.txt", ZipArchiveRules.safeRenameName("../", "a.txt"))
        assertEquals("hidden", ZipArchiveRules.safeRenameName(".hidden", "a.txt"))
        assertEquals("ab", ZipArchiveRules.safeRenameName("a..b", "x"))
        assertEquals("x.txt", ZipArchiveRules.safeRenameName("  x.txt  ", "a.txt"))
        assertEquals("a b", ZipArchiveRules.safeRenameName("a/b", "x"))
        assertEquals("ok.txt", ZipArchiveRules.safeRenameName("ok.txt", "a.txt"))
        assertEquals("a.txt", ZipArchiveRules.safeRenameName(null, "a.txt"))
    }

    @Test fun archiveEntryRootContainment() {
        // 手工复算栈深度：根下正常条目不逃出；穿越一条到根下仍不逃出；两级穿越第二级逃出判假
        assertTrue(ArchiveLimits.entryNameStaysUnderRoot("a/b.txt"))
        assertTrue(ArchiveLimits.entryNameStaysUnderRoot("a/../b.txt"))
        assertFalse(ArchiveLimits.entryNameStaysUnderRoot("../evil.txt"))
        assertFalse(ArchiveLimits.entryNameStaysUnderRoot("a/../../evil.txt"))
        assertTrue(ArchiveLimits.entryNameStaysUnderRoot("/abs/file.txt"))
        assertFalse(ArchiveLimits.entryNameStaysUnderRoot("..\\\\evil.txt"))
        assertTrue(ArchiveLimits.entryNameStaysUnderRoot("dir/"))
    }
}
