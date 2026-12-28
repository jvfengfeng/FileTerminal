package me.zhanghai.android.files.fileproperties

import me.zhanghai.android.files.library.CacheUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第145批：文件属性页文本口径纯逻辑单测（断言手工复算）。
 *  folderSizeText 与占用分析 CacheUsage.format 同口径：1024 进位、%.1f、<=0 显示 0 B；
 *  isEmptyContents 仅 count<=0 判空；时长 0ms / 分辨率任一维 0 视为未知整行省略。纯逻辑无需 Robolectric。 */
class BmeBatch145FilePropertiesTextTest {

    @Test fun emptyContentsOnlyWhenCountNonPositive() {
        assertTrue(FilePropertiesText.isEmptyContents(0))
        assertTrue(FilePropertiesText.isEmptyContents(-1))
        assertFalse(FilePropertiesText.isEmptyContents(1))
        assertFalse(FilePropertiesText.isEmptyContents(5))
    }

    @Test fun folderSizeTextMatchesCacheUsageFormat() {
        // 手工复算：0→0 B；负数→0 B；1023<1024→1023 B；1024→1.0 KB；1536=1.5 KB；1048576→1.0 MB；1073741824→1.0 GB
        assertEquals("0 B", FilePropertiesText.folderSizeText(0L))
        assertEquals("0 B", FilePropertiesText.folderSizeText(-5L))
        assertEquals("1023 B", FilePropertiesText.folderSizeText(1023L))
        assertEquals("1.0 KB", FilePropertiesText.folderSizeText(1024L))
        assertEquals("1.5 KB", FilePropertiesText.folderSizeText(1536L))
        assertEquals("1.0 MB", FilePropertiesText.folderSizeText(1048576L))
        assertEquals("1.0 GB", FilePropertiesText.folderSizeText(1073741824L))
        // 与占用分析同源：逐值与 CacheUsage.format 一致
        for (b in listOf(0L, 1L, 1023L, 1024L, 1536L, 1048576L, 1073741824L, 1099511627776L)) {
            assertEquals(CacheUsage.format(b), FilePropertiesText.folderSizeText(b))
        }
    }

    @Test fun zeroDurationIsUnknown() {
        assertTrue(FilePropertiesText.isZeroDurationMillis(0L))
        assertTrue(FilePropertiesText.isZeroDurationMillis(-1L))
        assertFalse(FilePropertiesText.isZeroDurationMillis(1L))
        assertFalse(FilePropertiesText.isZeroDurationMillis(61000L))
    }

    @Test fun zeroDimensionIsUnknown() {
        assertTrue(FilePropertiesText.isZeroDimension(0, 1080))
        assertTrue(FilePropertiesText.isZeroDimension(1920, 0))
        assertTrue(FilePropertiesText.isZeroDimension(-1, 10))
        assertFalse(FilePropertiesText.isZeroDimension(1920, 1080))
    }
}
