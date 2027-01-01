package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Test

/** 第441批 重命名与新建文件弹窗 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch441RenameCreateUiTest {

    @Test fun effectiveArchiveSuffixFollowsStrippedName() {
        // 普通名回目标后缀
        assertEquals(".zip", FileNameRules.effectiveArchiveSuffix441("pack", "zip"))
        assertEquals(".7z", FileNameRules.effectiveArchiveSuffix441("pack.tar", "7z"))
        // 自带已知后缀经 409 剥离后拼目标后缀，仍回目标后缀（与落盘共源）
        assertEquals(".zip", FileNameRules.effectiveArchiveSuffix441("pack.zip", "zip"))
        assertEquals(".zip", FileNameRules.effectiveArchiveSuffix441("pack.tar.xz", "zip"))
        // 普通扩展名保留，目标后缀追加其后
        assertEquals(".zip", FileNameRules.effectiveArchiveSuffix441("pack.jpg", "zip"))
        assertEquals("pack.jpg.zip", FileNameRules.withArchiveSuffix409("pack.jpg", "zip"))
        // 空主名与空目标回空串（空名拦截仍走既有错误行）
        assertEquals("", FileNameRules.effectiveArchiveSuffix441("", "zip"))
        assertEquals("", FileNameRules.effectiveArchiveSuffix441(null, "zip"))
        assertEquals("", FileNameRules.effectiveArchiveSuffix441("pack", ""))
    }

    @Test fun renameExtensionSuffixFromExtensions() {
        // 单扩展与双后缀共源（FileName.extensions tar.gz 双后缀口径）
        assertEquals(".jpg", FileNameRules.nameExtensionSuffix441("photo.jpg"))
        assertEquals(".tar.gz", FileNameRules.nameExtensionSuffix441("archive.tar.gz"))
        assertEquals(".7z", FileNameRules.nameExtensionSuffix441("file.7z"))
        // 无点与尾点与空回空串（无后缀位锚点）
        assertEquals("", FileNameRules.nameExtensionSuffix441("noext"))
        assertEquals("", FileNameRules.nameExtensionSuffix441("a."))
        assertEquals("", FileNameRules.nameExtensionSuffix441(null))
        assertEquals("", FileNameRules.nameExtensionSuffix441("  "))
        // 首尾空白修剪后取后缀
        assertEquals(".txt", FileNameRules.nameExtensionSuffix441("  notes.txt  "))
    }

    @Test fun regressions405And409() {
        // 第405批回归：问题分词与后缀拼接逐值不变
        assertEquals(FileNameRules.NameProblem405.EMPTY, FileNameRules.problem405("   "))
        assertEquals(FileNameRules.NameProblem405.SEPARATOR_OR_RESERVED, FileNameRules.problem405("a/b"))
        assertEquals(".zip", FileNameRules.archiveSuffix405("zip"))
        assertEquals("", FileNameRules.withArchiveSuffix405("", "zip"))
        // 第409批回归：已知后缀剥离与密码比对不变
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack.zip"))
        assertEquals("pack.jpg", FileNameRules.stripKnownArchiveSuffix409("pack.jpg"))
        assertEquals(false, FileNameRules.archivePasswordMismatch409("pw", "pw"))
        assertEquals(true, FileNameRules.archivePasswordMismatch409("pw", ""))
    }
}
