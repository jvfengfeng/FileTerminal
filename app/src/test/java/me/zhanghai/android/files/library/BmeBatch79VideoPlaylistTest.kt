package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch79VideoPlaylistTest {

    private fun exists(path: String): Boolean = path.startsWith("/sdcard/Movies/")

    @Test fun exportFormatLocalAndVault() {
        val entries = listOf(
            VideoPlaylistExport.Entry("f:/sdcard/Movies/a.mp4", "电影A", 100L, 200L),
            VideoPlaylistExport.Entry("v:abc123", "不可见标题", 50L, 0L),
            VideoPlaylistExport.Entry("f:/sdcard/Movies/b.mkv", "", 0L, 0L)
        )
        val text = VideoPlaylistExport.format(entries)
        val expected = "# 文件终端视频播放列表 v1（本地 2 项，保险箱 1 项）\n" +
            "L\t/sdcard/Movies/a.mp4\t电影A\n" +
            "V\t1\t50\n" +
            "L\t/sdcard/Movies/b.mkv\tb.mkv"
        assertEquals(expected, text)
        assertTrue(!text.contains("不可见标题"))
        assertTrue(!text.contains("abc123"))
    }

    @Test fun exportEmptyAndProgress() {
        assertEquals(
            "# 文件终端视频播放列表 v1（本地 0 项，保险箱 0 项）",
            VideoPlaylistExport.format(emptyList())
        )
        assertEquals("100/200", VideoPlaylistExport.progressText(100L, 200L))
        assertEquals("50", VideoPlaylistExport.progressText(50L, 0L))
        assertEquals("", VideoPlaylistExport.progressText(0L, 0L))
        assertEquals("/sdcard/Movies/a.mp4", VideoPlaylistExport.localPathOf("f:/sdcard/Movies/a.mp4"))
        assertEquals("", VideoPlaylistExport.localPathOf("v:abc"))
    }

    @Test fun importParseAndInvalid() {
        val text = "# 文件终端视频播放列表 v1（本地 2 项，保险箱 1 项）\n" +
            "L\t/sdcard/Movies/a.mp4\t电影A\n" +
            "V\t1\t50\n" +
            "L\t/sdcard/Other/c.mp4\t电影C\n" +
            "X\tfoo\n" +
            "L\t/sdcard/Movies/onlypath\n" +
            "\n" +
            "L\t/sdcard/Movies/d.mp4\t\n"
        val result = VideoPlaylistExport.parse(text, ::exists)
        assertEquals(2, result.imported.size)
        assertEquals("/sdcard/Movies/a.mp4", result.imported[0].path)
        assertEquals("电影A", result.imported[0].title)
        assertEquals(2, result.imported[0].lineNumber)
        assertEquals("/sdcard/Movies/d.mp4", result.imported[1].path)
        assertEquals("d.mp4", result.imported[1].title)
        assertEquals(8, result.imported[1].lineNumber)
        assertEquals(4, result.invalidCount)
        assertEquals("vault_line", result.invalid[0].reason)
        assertEquals(3, result.invalid[0].lineNumber)
        assertEquals("not_found", result.invalid[1].reason)
        assertEquals(4, result.invalid[1].lineNumber)
        assertEquals("bad_format", result.invalid[2].reason)
        assertEquals(5, result.invalid[2].lineNumber)
        assertEquals("bad_format", result.invalid[3].reason)
        assertEquals(6, result.invalid[3].lineNumber)
        assertEquals("导入 2 项，失效 4 行", VideoPlaylistExport.importSummary(result))
    }

    @Test fun importEmptyAndHeaderOnly() {
        val empty = VideoPlaylistExport.parse("", ::exists)
        assertEquals(0, empty.imported.size)
        assertEquals(0, empty.invalidCount)
        assertEquals("导入 0 项", VideoPlaylistExport.importSummary(empty))
        val headerOnly = VideoPlaylistExport.parse("# 文件终端视频播放列表 v1（本地 0 项，保险箱 0 项）", ::exists)
        assertEquals(0, headerOnly.imported.size)
        assertEquals(0, headerOnly.invalidCount)
        assertEquals("L\t/p\tT", VideoPlaylistExport.localLine("/p", "T"))
        assertEquals("a.mp4", VideoPlaylistExport.titleKey(" A.MP4 "))
    }
}