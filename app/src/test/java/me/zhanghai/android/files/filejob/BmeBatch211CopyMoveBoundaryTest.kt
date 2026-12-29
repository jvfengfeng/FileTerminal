package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第211批：复制移动冲突与取消边界纯逻辑单测（断言手工复算）。
class BmeBatch211CopyMoveBoundaryTest {

    @Test fun moveShouldSyncOnlyWhenMovedAndPresent() {
        // 同路径未移动不迁移；已移动且目标存在才迁移；目标被删不迁移（跳过/失败）
        assertFalse(FileJobSpaceRules.moveShouldSync("/a/f.txt", "/a/f.txt", true))
        assertTrue(FileJobSpaceRules.moveShouldSync("/a/f.txt", "/b/f.txt", true))
        assertFalse(FileJobSpaceRules.moveShouldSync("/a/f.txt", "/b/f.txt", false))
        assertEquals("/a/f.txt", FileJobSpaceRules.moveShouldSync("/a/f.txt", "/a/f.txt", true).let { if (it) "/b/f.txt" else "/a/f.txt" })
    }

    @Test fun crossVolumeMoveSpacePrecheckBoundary() {
        // 同卷原子移动不需空间；跨卷且不同卷需预检：同卷 false、跨卷空间足 false、不足 true、未知不判 true
        assertFalse(FileJobSpaceRules.needsCrossVolumeSpacePrecheck(true, 2, 2, 101L, 100L))
        assertFalse(FileJobSpaceRules.needsCrossVolumeSpacePrecheck(false, 1, 2, 100L, 200L))
        assertTrue(FileJobSpaceRules.needsCrossVolumeSpacePrecheck(false, 1, 2, 101L, 100L))
        assertFalse(FileJobSpaceRules.needsCrossVolumeSpacePrecheck(false, 1, 2, 100L, -1L))
        assertTrue(FileJobSpaceRules.isSpaceInsufficient(101L, 100L))
    }

    @Test fun conflictRenameSanitizesTraversalAndSeparators() {
        // 手工复算：路径段、分隔符与控制符清掉，净化结果不得残留 ".." 或以点开头，回退原名；合法名原样；首尾空白裁剪
        assertEquals("b", FileJobConflictRenameRules.normalizeRenameName("../b", "a.txt"))
        assertEquals("a.txt", FileJobConflictRenameRules.normalizeRenameName("..", "a.txt"))
        assertEquals("hidden", FileJobConflictRenameRules.normalizeRenameName(".hidden", "a.txt"))
        assertEquals("ab", FileJobConflictRenameRules.normalizeRenameName("a..b", "x"))
        assertEquals("b", FileJobConflictRenameRules.normalizeRenameName("..\\\\b", "a.txt"))
        assertEquals("a.txt", FileJobConflictRenameRules.normalizeRenameName("../", "a.txt"))
        assertEquals("a.txt", FileJobConflictRenameRules.normalizeRenameName("", "a.txt"))
        assertEquals("x.txt", FileJobConflictRenameRules.normalizeRenameName("  x.txt  ", "a.txt"))
        // 先按分隔符与控制符折为空格再折叠空白：a 与 b 间形成单个空格
        assertEquals("a b", FileJobConflictRenameRules.normalizeRenameName("a/b", "x"))
        assertEquals("a b", FileJobConflictRenameRules.normalizeRenameName("a\u0001b", "x"))
        // 冒号在 Linux 目标合法名中保留（名称不含路径语义），与回退原名口径区分
        assertEquals("C:x.txt", FileJobConflictRenameRules.normalizeRenameName("C:x.txt", "a.txt"))
    }
}
