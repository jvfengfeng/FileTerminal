package me.zhanghai.android.files.filejob

import me.zhanghai.android.files.util.FileNameRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第514批：新建压缩包与解压目标选择弹窗纯逻辑（手工核算）。
// 1) 固定 zip 弹窗后缀位随键入同步：与 441 同源委托，未带后缀/已带 .zip 均回 .zip、空回空串。
// 2) 冲突改名重置图标仅已改名态显：未改名/空名隐藏不挤输入末段。
// 既有口径回归：405/409 后缀拼接、441 有效后缀、407 行名角色、438 按钮全部回显、391 父目录截断、428 副行。
class BmeBatch514CreateExtractDialogUiTest {

    @Test fun fixedZipSuffixFollowsTyping() {
        assertEquals(".zip", FileNameRules.fixedZipEffectiveSuffix514("pack"))
        assertEquals(".zip", FileNameRules.fixedZipEffectiveSuffix514("pack.zip"))
        assertEquals(".zip", FileNameRules.fixedZipEffectiveSuffix514("pack.ZIP"))
        assertEquals(".zip", FileNameRules.fixedZipEffectiveSuffix514("pack.jpg"))
        assertEquals("", FileNameRules.fixedZipEffectiveSuffix514(""))
        assertEquals("", FileNameRules.fixedZipEffectiveSuffix514(null))
        // 与落盘拼接同源：结果后缀段仍为 .zip（手输 .zip 去重后 name 不双拼，见 CreateZipDialogFragment.name）
        assertEquals("pack.zip", FileNameRules.withArchiveSuffix409("pack.zip", "zip"))
        // 已知双后缀输入经剥离后回目标后缀（441 口径回归）
        assertEquals(".zip", FileNameRules.fixedZipEffectiveSuffix514("pack.tar.xz"))
    }

    @Test fun conflictResetIconOnlyWhenRenamed() {
        assertFalse(ZipArchiveRules.conflictResetIconVisible514("a.txt", "a.txt"))
        assertFalse(ZipArchiveRules.conflictResetIconVisible514(null, "a.txt"))
        assertFalse(ZipArchiveRules.conflictResetIconVisible514("", "a.txt"))
        assertTrue(ZipArchiveRules.conflictResetIconVisible514("a.txt", null))
        assertTrue(ZipArchiveRules.conflictResetIconVisible514("b.txt", "a.txt"))
        // 空原名且typed非空：与原名不同，显图标（重置回空目标名原子串口径由调用方保证）
        assertTrue(ZipArchiveRules.conflictResetIconVisible514("a.txt", ""))
    }

    @Test fun regression441And405And409() {
        assertEquals(".zip", FileNameRules.effectiveArchiveSuffix441("pack.zip", "zip"))
        assertEquals(".7z", FileNameRules.effectiveArchiveSuffix441("pack.tar", "7z"))
        assertEquals("", FileNameRules.effectiveArchiveSuffix441("", "zip"))
        assertEquals(".zip", FileNameRules.archiveSuffix405("zip"))
        assertEquals("", FileNameRules.withArchiveSuffix405("", "zip"))
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack.zip"))
        assertEquals(false, FileNameRules.archivePasswordMismatch409("pw", "pw"))
        assertEquals(true, FileNameRules.archivePasswordMismatch409("pw", ""))
    }

    @Test fun regression407And438And391() {
        assertEquals("原始文件 · a.txt", ZipArchiveRules.conflictRowLabel407("原始文件", "a.txt"))
        assertEquals(28, ZipArchiveRules.conflictRowName407("abcdefghijklmnopqrstuvwxyz0123456789.jpg").length)
        assertEquals("替换 · 全部", FileJobNotificationRules.conflictButtonLabel438("替换", true, false, "全部"))
        assertEquals("重命名", FileJobNotificationRules.conflictButtonLabel438("重命名", true, true, "全部"))
        assertEquals(28, ZipArchiveRules.conflictParentName391("abcdefghijklmnopqrstuvwxyz0123456789.jpg").length)
        assertEquals("下载", ZipArchiveRules.conflictParentName391("下载"))
    }
}