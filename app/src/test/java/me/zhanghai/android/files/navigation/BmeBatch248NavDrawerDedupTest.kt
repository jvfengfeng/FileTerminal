package me.zhanghai.android.files.navigation

import me.zhanghai.android.files.storage.StorageVolumeRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch248NavDrawerDedupTest {

    @Test fun displayPathTextDedup() {
        // 手工复算：名字等于路径尾段只显父目录；异名保留全路径；相等回空；根目录尾段回根
        assertEquals("/storage/emulated/0/DCIM", BookmarkEntryRules.displayPathText("/storage/emulated/0/DCIM/Camera", "Camera"))
        assertEquals("/storage/emulated/0/DCIM/Camera", BookmarkEntryRules.displayPathText("/storage/emulated/0/DCIM/Camera", "我的照片"))
        assertEquals("/storage/emulated/0/DCIM/Camera", BookmarkEntryRules.displayPathText("/storage/emulated/0/DCIM/Camera", ""))
        assertEquals("/storage/emulated/0/DCIM/Camera", BookmarkEntryRules.displayPathText("/storage/emulated/0/DCIM/Camera", null))
        assertEquals("", BookmarkEntryRules.displayPathText("Camera", "Camera"))
        assertEquals("/", BookmarkEntryRules.displayPathText("/Camera", "Camera"))
        assertEquals("", BookmarkEntryRules.displayPathText(null, "Camera"))
        assertEquals("", BookmarkEntryRules.displayPathText("   ", "Camera"))
        // 尾斜杠与反斜杠归一后同口径（长度均 <=40 不截断）
        assertEquals("/a/b", BookmarkEntryRules.displayPathText("/a/b/c\\/", "c"))
        // 长路径（53 字父目录）超 40 以省略号开头保留尾 39 字，总长 40
        val longPath = "/storage/emulated/0/" + "x".repeat(30) + "/Camera"
        val out = BookmarkEntryRules.displayPathText(longPath, "我的照片")
        // 手工复算：全路径 57 字超 40，截取末 39 字（x 若干 + /Camera）加省略号，总长 40 且以 Camera 结尾
        assertEquals(40, out.length)
        assertTrue(out.startsWith("\u2026"))
        assertTrue(out.endsWith("Camera"))
        // 既有同书签判定不变（第161批口径复核）
        assertTrue(BookmarkEntryRules.isSameBookmark("/sdcard/a", null, "/sdcard/a", ""))
    }

    @Test fun standardAddressTitleDedup() {
        // 手工复算：首地址原样；同名（不区分大小写）与空尾段只显一份；异名拼接；超 12 字截尾 11 字加省略号
        assertEquals("相片", BookmarkEntryRules.standardAddressTitle("相片", "DCIM", 0))
        assertEquals("相片", BookmarkEntryRules.standardAddressTitle("相片", "相片", 1))
        assertEquals("DCIM", BookmarkEntryRules.standardAddressTitle("DCIM", "dcim", 2))
        assertEquals("下载", BookmarkEntryRules.standardAddressTitle("下载", "  ", 1))
        assertEquals("相片 \u00b7 DCIM2", BookmarkEntryRules.standardAddressTitle("相片", "DCIM2", 1))
        assertEquals("相片 \u00b7 abcdefghijk\u2026", BookmarkEntryRules.standardAddressTitle("相片", "abcdefghijklmnop", 1))
        assertEquals("相片", BookmarkEntryRules.standardAddressTitle("相片", null, 1))
        assertEquals("", BookmarkEntryRules.standardAddressTitle(null, "x", 1))
    }

    @Test fun dedupKeepFlagsSameVolume() {
        // 手工复算：同卷二次挂载（大小写与尾斜杠差异）后者标记 false；null 与空恒 true；顺序与长度不变
        val flags = StorageVolumeRules.dedupKeepFlags(listOf("/storage/emulated/0", "/STORAGE/EMULATED/0/", "/storage/1AB2-3CD4", null, "", "/storage/1ab2-3cd4"))
        assertEquals(listOf(true, false, true, true, true, false), flags)
        assertEquals(6, flags.size)
        assertEquals(emptyList<Boolean>(), StorageVolumeRules.dedupKeepFlags(emptyList()))
        assertEquals(listOf(true, true), StorageVolumeRules.dedupKeepFlags(listOf(null, null)))
        // 既有卷判定不变（第179批口径复核）：归一与同卷判定
        assertEquals("/storage/emulated/0", StorageVolumeRules.normalizePath("  /Storage/Emulated/0/  "))
        assertEquals(Pair(1000L, 400L), StorageVolumeRules.clampCapacity(1000L, 400L))
    }
}
