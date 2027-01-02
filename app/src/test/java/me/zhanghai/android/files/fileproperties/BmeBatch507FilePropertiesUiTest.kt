package me.zhanghai.android.files.fileproperties

import me.zhanghai.android.files.fileproperties.FilePropertiesText.ContentsKind507
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第507批：文件属性/详情弹窗纯逻辑（手工核算）。
// 1) 文件夹内容统计态：未完成且无样本 -> COUNTING_EMPTY；已完成零计数无失败 -> EMPTY；其余 -> RESULT。
// 2) 媒体标题去重：空标题不显；标题等于文件名或等于去扩展名形（忽略大小写）整行省略；真标题保留；文件名为空保留。
// 既有口径回归：245 名称行去重、427 父目录中截、449 长值中截、338 行数分档、145 空夹与大小格式化、失败注记。
class BmeBatch507FilePropertiesUiTest {

    @Test fun contentsKind507() {
        // 统计中无样本：初值与周期通知前均应显加载，不冒充空夹
        assertEquals(ContentsKind507.COUNTING_EMPTY, FilePropertiesText.contentsKind507(0, 0L, 0, false))
        assertEquals(ContentsKind507.COUNTING_EMPTY, FilePropertiesText.contentsKind507(-1, -5L, 0, false))
        // 已完成零计数：真空夹
        assertEquals(ContentsKind507.EMPTY, FilePropertiesText.contentsKind507(0, 0L, 0, true))
        // 已完成有计数 -> 结果文本
        assertEquals(ContentsKind507.RESULT, FilePropertiesText.contentsKind507(3, 1024L, 0, true))
        // 统计中已有样本 -> 结果文本（2 项计数即视为已有样本）
        assertEquals(ContentsKind507.RESULT, FilePropertiesText.contentsKind507(2, 0L, 0, false))
        // 统计中只有失败样本 -> 结果文本（失败使结果非空、附注记）
        assertEquals(ContentsKind507.RESULT, FilePropertiesText.contentsKind507(0, 0L, 1, false))
        // 已完成零计数但有失败 -> 结果文本，不冒充空夹
        assertEquals(ContentsKind507.RESULT, FilePropertiesText.contentsKind507(0, 0L, 2, true))
        // 完成态负计数按零处理归空夹，与 isEmptyContents 口径一致
        assertEquals(ContentsKind507.EMPTY, FilePropertiesText.contentsKind507(-2, 0L, 0, true))
    }

    @Test fun shouldShowMediaTitle507Dedup() {
        // 空标题整行省略
        assertFalse(FilePropertiesText.shouldShowMediaTitle507(null, "song.mp3"))
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("", "song.mp3"))
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("  ", "song.mp3"))
        // 与文件名全名同名（含大小写与首尾空白）整行省略
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("song.mp3", "song.mp3"))
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("SONG.MP3", "song.mp3"))
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("  song.mp3  ", "song.mp3"))
        // 与文件名去扩展名形同名整行省略（常见回填形）
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("song", "song.mp3"))
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("Song", "song.MP3"))
        // 多段扩展名只剥尾段：标题为去尾段形仍属同名回填
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("a.tar", "a.tar.gz"))
        // 真标题保留
        assertTrue(FilePropertiesText.shouldShowMediaTitle507("夜曲", "song.mp3"))
        assertTrue(FilePropertiesText.shouldShowMediaTitle507("song live", "song.mp3"))
        // 文件名为空、无扩展名、点开隐藏名：不误剥、保留真标题
        assertTrue(FilePropertiesText.shouldShowMediaTitle507("夜曲", ""))
        assertTrue(FilePropertiesText.shouldShowMediaTitle507("夜曲", null))
        assertTrue(FilePropertiesText.shouldShowMediaTitle507("夜曲", "noext"))
        // 点开隐藏名与标题全同仍属同名回填整行省略；标题为去首点形则不同名保留
        assertFalse(FilePropertiesText.shouldShowMediaTitle507(".hidden", ".hidden"))
        assertTrue(FilePropertiesText.shouldShowMediaTitle507("hidden", ".hidden"))
    }

    @Test fun regression245And427And449() {
        // 245：标题纯名与名称行同源相等且 <=28 字才省名称行
        assertTrue(FilePropertiesText.shouldOmitNameRow("photo.jpg", "photo.jpg"))
        assertFalse(FilePropertiesText.shouldOmitNameRow("a".repeat(29), "a".repeat(29)))
        assertFalse(FilePropertiesText.shouldOmitNameRow("photo.jpg", "other.jpg"))
        // 427：父目录超 56 字中截共 56 字；短串原样
        assertEquals(56, FilePropertiesText.parentDisplay427("a".repeat(80)).length)
        assertEquals("/sdcard/DCIM", FilePropertiesText.parentDisplay427("/sdcard/DCIM"))
        assertEquals("", FilePropertiesText.parentDisplay427(null))
        // 449：长值中截共上限字、短串原样、空回空
        assertEquals(56, FilePropertiesText.middleTruncate449("/" + "a".repeat(100), 56).length)
        assertEquals("/sdcard", FilePropertiesText.middleTruncate449("/sdcard", 56))
        assertEquals("", FilePropertiesText.middleTruncate449(null, 56))
        // 338：行数分档 56->1、120->2、超->3
        assertEquals(1, FilePropertiesText.displayLineCount338("x".repeat(56)))
        assertEquals(2, FilePropertiesText.displayLineCount338("x".repeat(57)))
        assertEquals(2, FilePropertiesText.displayLineCount338("x".repeat(120)))
        assertEquals(3, FilePropertiesText.displayLineCount338("x".repeat(121)))
    }

    @Test fun regression145ContentsAndFailedNote() {
        // 145：空夹判定与文件夹大小同源口径
        assertTrue(FilePropertiesText.isEmptyContents(0))
        assertTrue(FilePropertiesText.isEmptyContents(-1))
        assertFalse(FilePropertiesText.isEmptyContents(1))
        assertEquals("0 B", FilePropertiesText.folderSizeText(0L))
        assertEquals("1.0 KB", FilePropertiesText.folderSizeText(1024L))
        assertEquals("1.5 KB", FilePropertiesText.folderSizeText(1536L))
        // 失败注记：无失败空串，有失败带计数
        assertEquals("", FilePropertiesText.failedNote(0))
        assertEquals("（2 项无法访问，未计入）", FilePropertiesText.failedNote(2))
        // 文件大小贡献：目录与非正大小贡献 0，失败条目不计入内容
        assertEquals(0L, FilePropertiesText.folderFileSizeContribution(true, 999L))
        assertEquals(999L, FilePropertiesText.folderFileSizeContribution(false, 999L))
        assertEquals(0L, FilePropertiesText.folderFileSizeContribution(false, -1L))
        assertFalse(FilePropertiesText.countsAsContents(true))
        assertTrue(FilePropertiesText.countsAsContents(false))
    }

    @Test fun typeAndTimeRegression507() {
        // 类型行去重（245）与零时长/零维度未知判定（145）回归
        assertEquals("image/jpeg", FilePropertiesText.typeLine("JPG", "image/jpeg", "jpg"))
        assertEquals("JPEG 图片 (image/jpeg)", FilePropertiesText.typeLine("JPEG 图片", "image/jpeg", "jpg"))
        assertTrue(FilePropertiesText.isZeroDurationMillis(0L))
        assertFalse(FilePropertiesText.isZeroDurationMillis(1L))
        assertTrue(FilePropertiesText.isZeroDimension(0, 1080))
        assertFalse(FilePropertiesText.isZeroDimension(1920, 1080))
        // 饱和累加与总量求和（219/316 口径）
        assertEquals(12L, FilePropertiesText.sumFolderSizes(listOf(5L, -1L, 7L)))
        assertEquals(Long.MAX_VALUE, FilePropertiesText.saturatingAdd(Long.MAX_VALUE, 1L))
    }
}