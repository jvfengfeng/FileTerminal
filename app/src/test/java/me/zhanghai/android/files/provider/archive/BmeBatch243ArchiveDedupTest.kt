package me.zhanghai.android.files.provider.archive

import me.zhanghai.android.files.filejob.FileJobNotificationRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch243ArchiveDedupTest {

    @Test fun displayNameLastSegment() {
        // 条目名只显末段：相对路径取尾段，尾斜杠目录取尾段名，空/点段兜底
        assertEquals("photo.jpg", ArchiveLimits.displayEntryName("DCIM/photo.jpg"))
        assertEquals("photo.jpg", ArchiveLimits.displayEntryName("photo.jpg"))
        assertEquals("sub", ArchiveLimits.displayEntryName("a/b/sub/"))
        assertEquals("", ArchiveLimits.displayEntryName(null))
        assertEquals("", ArchiveLimits.displayEntryName(""))
        assertEquals("", ArchiveLimits.displayEntryName("/"))
        assertEquals("file.txt", ArchiveLimits.displayEntryName("\\dir\\file.txt"))
        // 既有穿越口径复核不变
        assertTrue(ArchiveLimits.entryNameStaysUnderRoot("a/b.txt"))
        assertEquals(50000, ArchiveLimits.MAX_ENTRY_COUNT)
        assertEquals("条目数上限 50000", ArchiveLimits.limitDescription())
    }

    @Test fun truncateAndEncryptedDescription() {
        // 手工复算：cap=10，名长 20 无扩展 -> 省略号 + 前 9 字，总长 10
        val longNoExt = "a".repeat(20)
        val cutNoExt = ArchiveLimits.truncateEntryName(longNoExt, 10)
        assertEquals(10, cutNoExt.length)
        assertTrue(cutNoExt.startsWith("\u2026"))
        // 名长 12 含 .txt(4 字)：headBudget = 10-1-4 = 5，省略号 + 5字 + .txt，总长 10
        val longExt = "b".repeat(8) + ".txt"
        val cutExt = ArchiveLimits.truncateEntryName(longExt, 10)
        assertEquals("\u2026" + "b".repeat(5) + ".txt", cutExt)
        assertEquals(10, cutExt.length)
        // 短名原样与空格修剪
        assertEquals("ok.txt", ArchiveLimits.truncateEntryName("  ok.txt  ", 28))
        // cap 下限 6：cap 传 2 按 6 计，名长恰 6 不截
        assertEquals("abcdef", ArchiveLimits.truncateEntryName("abcdef", 2))
        // 加密后缀与描述拼接
        assertEquals("", ArchiveLimits.encryptedSuffix(false))
        assertEquals(" · 加密", ArchiveLimits.encryptedSuffix(true))
        assertEquals("t · 1 KB", ArchiveLimits.fileDescription("t", "1 KB", " · ", false))
        assertEquals("t · 1 KB · 加密", ArchiveLimits.fileDescription("t", "1 KB", " · ", true))
        assertEquals("加密", ArchiveLimits.fileDescription("", "", " · ", true))
        assertEquals("", ArchiveLimits.fileDescription(null, null, " · ", false))
        assertEquals("1 KB · 加密", ArchiveLimits.fileDescription("  ", "1 KB", " · ", true))
    }

    @Test fun extractProgressTextDedup() {
        // 解压通知文本仅当前条目末段；空回退空串；计数由进度条承载不拼文本
        assertEquals("photo.jpg", FileJobNotificationRules.extractProgressText("DCIM/photo.jpg"))
        assertEquals("photo.jpg", FileJobNotificationRules.extractProgressText("photo.jpg"))
        assertEquals("", FileJobNotificationRules.extractProgressText(null))
        assertEquals("", FileJobNotificationRules.extractProgressText(""))
        assertEquals("", FileJobNotificationRules.extractProgressText("/"))
        // 既有节流/缩放口径复核
        assertTrue(FileJobNotificationRules.shouldPostZipNotification(0L, 100L, 500L))
        assertEquals(Pair(100, 40), FileJobNotificationRules.scaledProgress(100L, 40L))
    }
}
