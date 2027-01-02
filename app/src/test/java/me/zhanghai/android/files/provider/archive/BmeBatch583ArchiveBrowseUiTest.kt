package me.zhanghai.android.files.provider.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第583批：压缩包浏览与解压界面 UI 复查纯逻辑（手工核算）。
// 1) archiveRowNameContentDescription583：非搜索归档行截断补完整名、目录补文件夹种类、
//    短文件与非归档回空串、空名回空串、加密目录基础副行接管。
// 2) conflictRowContentDescription583：冲突弹窗行以完整名接管读屏（角色加完整名加副行文本）。
// 既有回归：338 四十八字截断、391 加密目录与徽章、407 二十八字截断与标签、428 计数、
// 511 密码弹窗截断与 hint、514 重置图标显隐、450 进度短名与空密码门控。
class BmeBatch583ArchiveBrowseUiTest {

    @Test fun archiveRowNameDesc583() {
        val fullName = "a".repeat(60) + ".txt"
        val shownName = ArchiveLimits.displayListEntryName338("dir/" + fullName)
        // 截断归档文件：完整名加基础副行，与可见截断形不同回整句
        assertEquals(
            fullName + "，2024年1月1日 · 加密",
            ArchiveLimits.archiveRowNameContentDescription583(fullName, shownName, true, false, "2024年1月1日 · 加密")
        )
        // 截断归档文件无副行：只回完整名
        assertEquals(
            fullName,
            ArchiveLimits.archiveRowNameContentDescription583(fullName, shownName, true, false, "")
        )
        // 短名未截断文件行：回空串保持框内文本朗读
        assertEquals(
            "",
            ArchiveLimits.archiveRowNameContentDescription583("photo.jpg", "photo.jpg", true, false, "2024年1月1日")
        )
        // 归档目录短名：补文件夹种类（加密目录基础副行再接加密标记，不双显加密种类混淆）
        assertEquals(
            "DCIM，文件夹",
            ArchiveLimits.archiveRowNameContentDescription583("DCIM", "DCIM", true, true, "")
        )
        assertEquals(
            "DCIM，文件夹，加密",
            ArchiveLimits.archiveRowNameContentDescription583("DCIM", "DCIM", true, true, "加密")
        )
        // 非归档回空串不变（目录种类也不补，非归档行走既有口径）
        assertEquals(
            "",
            ArchiveLimits.archiveRowNameContentDescription583(fullName, shownName, false, false, "时间")
        )
        assertEquals(
            "",
            ArchiveLimits.archiveRowNameContentDescription583("DCIM", "DCIM", false, true, "")
        )
        // 空名与全空白回空串
        assertEquals("", ArchiveLimits.archiveRowNameContentDescription583(null, null, true, true, "加密"))
        assertEquals("", ArchiveLimits.archiveRowNameContentDescription583("   ", "   ", true, false, null))
        // 完整名首尾空白先修剪再比对
        assertEquals(
            fullName,
            ArchiveLimits.archiveRowNameContentDescription583("  " + fullName + " ", shownName, true, false, null)
        )
    }

    @Test fun conflictRowDesc583() {
        val fullName = "abcdefghijklmnopqrstuvwxyz0123456789.jpg"
        assertEquals(
            "原始文件，" + fullName + "，2024年1月1日 · 文件 · 大小 1 KB",
            me.zhanghai.android.files.filejob.ZipArchiveRules.conflictRowContentDescription583("原始文件", fullName, "2024年1月1日 · 文件 · 大小 1 KB")
        )
        // 空副行只回角色加完整名；角色空只回名；皆空过滤不悬空逗号
        assertEquals(
            "替换为，" + fullName,
            me.zhanghai.android.files.filejob.ZipArchiveRules.conflictRowContentDescription583("替换为", fullName, "")
        )
        assertEquals(
            fullName,
            me.zhanghai.android.files.filejob.ZipArchiveRules.conflictRowContentDescription583("", fullName, null)
        )
        assertEquals(
            "",
            me.zhanghai.android.files.filejob.ZipArchiveRules.conflictRowContentDescription583(null, null, null)
        )
        // 首尾空白修剪后拼接
        assertEquals(
            "原始文件，a.txt",
            me.zhanghai.android.files.filejob.ZipArchiveRules.conflictRowContentDescription583(" 原始文件 ", " a.txt ", "  ")
        )
    }

    @Test fun regression338_391_407_428_511_514_450() {
        // 338：归档列表行名只显末段保短扩展名四十八字截断
        val long338 = ArchiveLimits.displayListEntryName338("DCIM/" + "a".repeat(60) + ".txt")
        assertEquals(48, long338.length)
        assertEquals("…" + "a".repeat(43) + ".txt", long338)
        assertEquals("photo.jpg", ArchiveLimits.displayListEntryName338("photo.jpg"))
        // 391：加密目录文字标记与徽章描述不变
        assertEquals("", ArchiveLimits.directoryDescription391(false))
        assertEquals("加密", ArchiveLimits.directoryDescription391(true))
        assertEquals("加密文件", ArchiveLimits.badgeStateDescription391(false, false, false, true))
        assertEquals("加密目录", ArchiveLimits.badgeStateDescription391(true, false, false, true))
        // 407：冲突行名二十八字截断与角色标签拼接不变
        val conflictName583 = me.zhanghai.android.files.filejob.ZipArchiveRules.conflictRowName407("a".repeat(40) + ".txt")
        assertEquals(28, conflictName583.length)
        assertTrue(conflictName583.endsWith(".txt"))
        assertEquals("原始文件 · a.txt", me.zhanghai.android.files.filejob.ZipArchiveRules.conflictRowLabel407("原始文件", "a.txt"))
        // 428：空包与计数不变
        assertEquals("空压缩包", ArchiveLimits.entryCountLine428(0))
        assertEquals("空压缩包", ArchiveLimits.entryCountLine428(-2))
        assertEquals("共 3 项", ArchiveLimits.entryCountLine428(3))
        // 511：密码弹窗正文截断与输入提示不变
        val pwdName583 = ArchiveLimits.passwordDialogFileName511("a".repeat(40) + ".zip")
        assertEquals(28, pwdName583.length)
        assertEquals("…" + "a".repeat(23) + ".zip", pwdName583)
        assertEquals("密码", ArchiveLimits.passwordInputHint511("  密码  "))
        // 514：冲突改名重置图标显隐不变（未改名隐藏、已改名显）
        assertTrue(me.zhanghai.android.files.filejob.ZipArchiveRules.conflictResetIconVisible514("new.txt", "old.txt"))
        assertTrue(!me.zhanghai.android.files.filejob.ZipArchiveRules.conflictResetIconVisible514("old.txt", "old.txt"))
        // 450：解压进度尾段名与空密码门控不变（密码值本身不断言）
        assertEquals("a.txt", me.zhanghai.android.files.filejob.FileJobNotificationRules.extractProgressText("dir/a.txt"))
        assertEquals("空密码不可继续，请输入密码", me.zhanghai.android.files.filejob.FileJobNotificationRules.passwordInputNotice450(0))
        assertEquals("", me.zhanghai.android.files.filejob.FileJobNotificationRules.passwordInputNotice450(3))
    }
}
