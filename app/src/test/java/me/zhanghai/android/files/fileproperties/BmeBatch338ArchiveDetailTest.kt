package me.zhanghai.android.files.fileproperties

import me.zhanghai.android.files.provider.archive.ArchiveLimits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第338批 归档浏览与文件详情对话框 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch338ArchiveDetailTest {

    @Test fun detailLineCountTiers() {
        // 字符数分档：空与 56 字符一行、57 与 120 两行、121 三行封顶（绑定层再椭圆化）
        assertEquals(1, FilePropertiesText.displayLineCount338(null))
        assertEquals(1, FilePropertiesText.displayLineCount338(""))
        assertEquals(1, FilePropertiesText.displayLineCount338("x".repeat(56)))
        assertEquals(2, FilePropertiesText.displayLineCount338("x".repeat(57)))
        assertEquals(2, FilePropertiesText.displayLineCount338("x".repeat(120)))
        assertEquals(3, FilePropertiesText.displayLineCount338("x".repeat(121)))
        assertEquals(3, FilePropertiesText.displayLineCount338("x".repeat(500)))
    }

    @Test fun archiveListNameTruncatesLongEntry() {
        // 长条目名末段再截断：60 a 加 .txt 共 64 经 48 上限得省略号开头共 48 字保扩展名；短名与目录尾段不变
        val longName = "a".repeat(60) + ".txt"
        assertEquals(64, longName.length)
        val shown = ArchiveLimits.displayListEntryName338("DCIM/" + longName)
        assertEquals("…".plus("a".repeat(43)).plus(".txt"), shown)
        assertEquals(48, shown.length)
        assertTrue(shown.endsWith(".txt"))
        assertEquals("photo.jpg", ArchiveLimits.displayListEntryName338("photo.jpg"))
        assertEquals("sub", ArchiveLimits.displayListEntryName338("a/b/sub/"))
        assertEquals("", ArchiveLimits.displayListEntryName338(null))
    }

    @Test fun hashErrorTextCapsLongMessage() {
        // 短消息原样；121 字截首尾共 120；长路径消息保留尾段可读（copyHex 与 resultText 原口径回归在既有单测）
        assertEquals("", me.zhanghai.android.files.library.FileHash.errorText338(null))
        assertEquals("短", me.zhanghai.android.files.library.FileHash.errorText338("短"))
        val exact = me.zhanghai.android.files.library.FileHash.errorText338("a".repeat(120))
        assertEquals(120, exact.length)
        val cut = me.zhanghai.android.files.library.FileHash.errorText338("a".repeat(121))
        assertEquals(120, cut.length)
        assertTrue(cut.contains("…"))
        val longPath = "f".repeat(70) + "MESSAGE" + "s".repeat(50)
        assertEquals(127, longPath.length)
        val shown = me.zhanghai.android.files.library.FileHash.errorText338(longPath)
        assertEquals(120, shown.length)
        assertTrue(shown.endsWith("s".repeat(50)))
    }
}