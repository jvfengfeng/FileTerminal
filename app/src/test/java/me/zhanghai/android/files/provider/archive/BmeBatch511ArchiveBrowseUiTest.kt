package me.zhanghai.android.files.provider.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第511批：归档浏览密码弹窗纯逻辑（手工核算，与 FileJobNotificationRules.displaySourceName 同源）。
// 1) 弹窗正文文件名截断：短名原样、恰界原样、长名 28 字省略保短扩展名、空/null 回空串。
// 2) 密码输入提示标签归一：首尾空白裁剪、空/null 回空串（非空标签原样）。
// 既有口径回归：391 目录加密标记与徽章描述、407 冲突行名、428 空包与计数、338 长名截断、
// 243 提取入口/末段名、450 解压进度短名与空密码门控（密码值本身不断言）。
class BmeBatch511ArchiveBrowseUiTest {

    @Test fun passwordDialogFileName511() {
        assertEquals("a.zip", ArchiveLimits.passwordDialogFileName511("a.zip"))
        assertEquals("", ArchiveLimits.passwordDialogFileName511(null))
        assertEquals("", ArchiveLimits.passwordDialogFileName511(""))
        assertEquals("", ArchiveLimits.passwordDialogFileName511("   "))
        // 恰 28 字原样
        assertEquals("b".repeat(24) + ".zip", ArchiveLimits.passwordDialogFileName511("b".repeat(24) + ".zip"))
        // 超界保尾截断：28 字、省略号开头、.zip 结尾（手工复算：省略号 1 字加头 23 字加 .zip 4 字）
        val long511 = ArchiveLimits.passwordDialogFileName511("a".repeat(40) + ".zip")
        assertEquals(28, long511.length)
        assertEquals("…" + "a".repeat(23) + ".zip", long511)
        assertTrue(long511.endsWith(".zip"))
        // 无扩展名长名同截断总长
        val noExt511 = ArchiveLimits.passwordDialogFileName511("c".repeat(40))
        assertEquals(28, noExt511.length)
        assertTrue(noExt511.startsWith("…"))
    }

    @Test fun passwordInputHint511() {
        assertEquals("密码", ArchiveLimits.passwordInputHint511("密码"))
        assertEquals("密码", ArchiveLimits.passwordInputHint511("  密码  "))
        assertEquals("", ArchiveLimits.passwordInputHint511(null))
        assertEquals("", ArchiveLimits.passwordInputHint511(""))
        assertEquals("", ArchiveLimits.passwordInputHint511("   "))
        assertEquals("Password", ArchiveLimits.passwordInputHint511("Password"))
    }

    @Test fun regression391And407And428() {
        // 391：加密目录文字标记与徽章无障碍描述
        assertEquals("", ArchiveLimits.directoryDescription391(false))
        assertEquals("加密", ArchiveLimits.directoryDescription391(true))
        assertEquals("加密文件", ArchiveLimits.badgeStateDescription391(false, false, false, true))
        assertEquals("加密目录", ArchiveLimits.badgeStateDescription391(true, false, false, true))
        assertEquals("损坏的符号链接", ArchiveLimits.badgeStateDescription391(false, true, true, false))
        // 407：冲突行名 28 字保扩展名截断（与 511 同源 displaySourceName）
        val conflictName511 = me.zhanghai.android.files.filejob.ZipArchiveRules.conflictRowName407("a".repeat(40) + ".txt")
        assertEquals(28, conflictName511.length)
        assertTrue(conflictName511.endsWith(".txt"))
        assertEquals(conflictName511, ArchiveLimits.passwordDialogFileName511("a".repeat(40) + ".txt"))
        // 428：空包/计数与错误态分离（空回空压缩包、非空架构面不混大小）
        assertEquals("空压缩包", ArchiveLimits.entryCountLine428(0))
        assertEquals("空压缩包", ArchiveLimits.entryCountLine428(-2))
        assertEquals("共 3 项", ArchiveLimits.entryCountLine428(3))
        assertEquals("大小 2 KB", ArchiveLimits.entrySizeLine428(2048L, "2 KB"))
        assertEquals("", ArchiveLimits.entrySizeLine428(0L, "0 B"))
    }

    @Test fun regression338And243And450() {
        // 338：列表行名只显末段保短扩展名 48 字截断
        val long338 = ArchiveLimits.displayListEntryName338("DCIM/" + "a".repeat(60) + ".txt")
        assertEquals(48, long338.length)
        assertEquals("…" + "a".repeat(43) + ".txt", long338)
        assertEquals("photo.jpg", ArchiveLimits.displayListEntryName338("photo.jpg"))
        // 243：条目末段名与加密后缀口径
        assertEquals("photo.jpg", ArchiveLimits.displayEntryName("DCIM/photo.jpg"))
        assertEquals(" · 加密", ArchiveLimits.encryptedSuffix(true))
        assertEquals("", ArchiveLimits.encryptedSuffix(false))
        // 450：解压进度尾段名与空密码门控（511 仅截断正文名，门控口径不变）
        assertEquals("a.txt", me.zhanghai.android.files.filejob.FileJobNotificationRules.extractProgressText("dir/a.txt"))
        assertEquals("空密码不可继续，请输入密码", me.zhanghai.android.files.filejob.FileJobNotificationRules.passwordInputNotice450(0))
        assertEquals("", me.zhanghai.android.files.filejob.FileJobNotificationRules.passwordInputNotice450(3))
        assertFalse(ArchiveLimits.passwordDialogFileName511("a.zip").contains("…"))
    }
}