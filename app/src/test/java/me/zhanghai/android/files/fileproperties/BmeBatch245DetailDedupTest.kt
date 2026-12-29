package me.zhanghai.android.files.fileproperties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch245DetailDedupTest {

    @Test fun omitNameRowOnlyForShortEqualNames() {
        // 标题纯名与名称行同源相等且长度<=28 才省（DialogText 长名阈同口径）；长名/不等/空均保留
        assertTrue(FilePropertiesText.shouldOmitNameRow("photo.jpg", "photo.jpg"))
        assertTrue(FilePropertiesText.shouldOmitNameRow("  photo.jpg ", "photo.jpg"))
        assertFalse(FilePropertiesText.shouldOmitNameRow("photo.jpg", "other.jpg"))
        assertFalse(FilePropertiesText.shouldOmitNameRow("", "photo.jpg"))
        assertFalse(FilePropertiesText.shouldOmitNameRow(null, "photo.jpg"))
        assertFalse(FilePropertiesText.shouldOmitNameRow("photo.jpg", null))
        assertFalse(FilePropertiesText.shouldOmitNameRow("a".repeat(29), "a".repeat(29)))
        assertTrue(FilePropertiesText.shouldOmitNameRow("a".repeat(28), "a".repeat(28)))
        // 含属性后缀的标题串与纯名不等 -> 保留名称行（弹窗标题走标准格式时的安全兜底）
        assertFalse(FilePropertiesText.shouldOmitNameRow("photo.jpg 的属性", "photo.jpg"))
    }

    @Test fun typeLineDedup() {
        // 手工复算：类型名=扩展名（忽略大小写）或=MIME 时只显 MIME；其余拼类型名加括注 MIME
        assertEquals("image/jpeg", FilePropertiesText.typeLine("JPG", "image/jpeg", "jpg"))
        assertEquals("image/jpeg", FilePropertiesText.typeLine("jpg", "image/jpeg", ".jpg"))
        assertEquals("image/jpeg", FilePropertiesText.typeLine("image/jpeg", "image/jpeg", "jpg"))
        assertEquals("JPEG 图片 (image/jpeg)", FilePropertiesText.typeLine("JPEG 图片", "image/jpeg", "jpg"))
        assertEquals("JFIF (image/jpeg)", FilePropertiesText.typeLine("JFIF", "image/jpeg", "jpg"))
        assertEquals("文件夹 (inode/directory)", FilePropertiesText.typeLine("文件夹", "inode/directory", ""))
        assertEquals("image/jpeg", FilePropertiesText.typeLine("", "image/jpeg", "jpg"))
        assertEquals("JPG", FilePropertiesText.typeLine("JPG", "", "jpg"))
        assertEquals("", FilePropertiesText.typeLine("", "", ""))
        assertEquals("", FilePropertiesText.typeLine(null, null, null))
        // 多段扩展名只取尾段比较
        assertEquals("application/gzip", FilePropertiesText.typeLine("GZ", "application/gzip", "tar.gz"))
        assertEquals("压缩文件 (application/gzip)", FilePropertiesText.typeLine("压缩文件", "application/gzip", "tar.gz"))
    }

    @Test fun digestLineDedup() {
        // 单条原样；多条只显首条加条数后缀；空/空串首条回空串
        assertEquals("SHA256:abc", FilePropertiesText.digestLine(listOf("SHA256:abc")))
        assertEquals("SHA256:abc \u00d7 3 · 其余 2", FilePropertiesText.digestLine(listOf("SHA256:abc", "SHA1:def", "MD5:ghi")))
        assertEquals("SHA256:abc \u00d7 2 · 其余 1", FilePropertiesText.digestLine(listOf("SHA256:abc", "SHA1:def")))
        assertEquals("", FilePropertiesText.digestLine(null))
        assertEquals("", FilePropertiesText.digestLine(emptyList()))
        assertEquals("", FilePropertiesText.digestLine(listOf("  ", "SHA1:def")))
        assertEquals("SHA256:abc", FilePropertiesText.digestLine(listOf("  SHA256:abc  ")))
        // 既有口径复核：文件夹饱和与大小格式化不变
        assertEquals("1.5 KB", FilePropertiesText.folderSizeText(1536L))
        assertEquals(12L, FilePropertiesText.sumFolderSizes(listOf(5L, -1L, 7L)))
    }
}
