package me.zhanghai.android.files.library

import androidx.media3.ui.AspectRatioFrameLayout
import me.zhanghai.android.files.ui.player.VideoResizeMode
import me.zhanghai.android.files.ui.reader.PdfTextCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BmeBatch12Test {

    // ---- 任务 1 PDF 文本规范化/门禁纯逻辑（库无文本层 API，本地复制不可达；保险箱恒禁止） ----
    @Test fun pdfTextCopyRules() {
        assertEquals("a b c", PdfTextCopy.normalize("  a\n\tb   c  "))
        assertEquals("", PdfTextCopy.normalize(null))
        assertEquals("", PdfTextCopy.normalize("   "))
        assertTrue(PdfTextCopy.canCopy("f:/b/a.pdf", " 正文 "))
        assertFalse(PdfTextCopy.canCopy("v:node1", "正文"))
        assertFalse(PdfTextCopy.canCopy("f:/b/a.pdf", "  "))
        assertEquals("正文 内容", PdfTextCopy.textToCopy("f:/b/a.pdf", " 正文\n内容 "))
        assertNull(PdfTextCopy.textToCopy("v:node1", "正文"))
        assertNull(PdfTextCopy.textToCopy("f:/b/a.pdf", null))
    }

    // ---- 任务 2 视频画面比例三档纯逻辑 ----
    @Test fun videoResizeModeRules() {
        // 恢复钳制与循环切换
        assertEquals(VideoResizeMode.MODE_FIT, VideoResizeMode.restore(99))
        assertEquals(VideoResizeMode.MODE_FIT, VideoResizeMode.restore(-1))
        assertEquals(VideoResizeMode.MODE_FILL_CROP, VideoResizeMode.next(VideoResizeMode.MODE_FIT))
        assertEquals(VideoResizeMode.MODE_STRETCH, VideoResizeMode.next(VideoResizeMode.MODE_FILL_CROP))
        assertEquals(VideoResizeMode.MODE_FIT, VideoResizeMode.next(VideoResizeMode.MODE_STRETCH))
        // Media3 映射与文案
        assertEquals(AspectRatioFrameLayout.RESIZE_MODE_FIT, VideoResizeMode.toMedia3(VideoResizeMode.MODE_FIT))
        assertEquals(AspectRatioFrameLayout.RESIZE_MODE_ZOOM, VideoResizeMode.toMedia3(VideoResizeMode.MODE_FILL_CROP))
        assertEquals(AspectRatioFrameLayout.RESIZE_MODE_FILL, VideoResizeMode.toMedia3(VideoResizeMode.MODE_STRETCH))
        assertEquals("适应", VideoResizeMode.label(VideoResizeMode.MODE_FIT))
        assertEquals("填充", VideoResizeMode.label(VideoResizeMode.MODE_FILL_CROP))
        assertEquals("拉伸", VideoResizeMode.label(VideoResizeMode.MODE_STRETCH))
        // 显示尺寸：画布 100x200，视频 16:9(1.778)
        val fit = VideoResizeMode.displaySize(100f, 200f, 16f / 9f, VideoResizeMode.MODE_FIT)
        assertEquals(100f, fit.first, 0.001f); assertEquals(56.25f, fit.second, 0.001f)
        val crop = VideoResizeMode.displaySize(100f, 200f, 16f / 9f, VideoResizeMode.MODE_FILL_CROP)
        assertEquals(355.56f, crop.first, 0.1f); assertEquals(200f, crop.second, 0.001f)
        val stretch = VideoResizeMode.displaySize(100f, 200f, 16f / 9f, VideoResizeMode.MODE_STRETCH)
        assertEquals(100f to 200f, stretch)
        // 无效输入回退
        assertEquals(100f to 200f, VideoResizeMode.displaySize(100f, 200f, 0f, VideoResizeMode.MODE_FIT))
        assertEquals(0f to 0f, VideoResizeMode.displaySize(0f, 200f, 1.78f, VideoResizeMode.MODE_FIT))
    }

    // ---- 任务 3 最近打开相对时间纯逻辑 ----
    @Test fun recentOpenedFormatRules() {
        fun at(dayOffset: Int, hour: Int = 12): Long = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }.timeInMillis
        val now = at(0, 15)
        assertEquals("", RecentOpenedFormat.format(0L, now))
        assertEquals("今天打开", RecentOpenedFormat.format(at(0, 1), now))
        assertEquals("昨天打开", RecentOpenedFormat.format(at(-1, 23), now))
        assertEquals("3天前打开", RecentOpenedFormat.format(at(-3), now))
        assertEquals("6天前打开", RecentOpenedFormat.format(at(-6), now))
        assertEquals("一周前打开", RecentOpenedFormat.format(at(-10), now))
        val old = RecentOpenedFormat.format(at(-40), now)
        assertTrue(old.endsWith("打开"))
        assertTrue(old.contains("-") && !old.contains("天前"))
        // 未来时间按今天；自然日差而非 24 小时窗口
        assertEquals("今天打开", RecentOpenedFormat.format(at(2), now))
        assertEquals(1L, RecentOpenedFormat.dayDiff(at(-1, 23), now))
        assertEquals(0L, RecentOpenedFormat.dayDiff(0L, now))
    }
}
