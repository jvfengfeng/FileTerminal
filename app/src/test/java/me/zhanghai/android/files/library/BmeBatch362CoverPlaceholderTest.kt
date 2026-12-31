package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch362CoverPlaceholderTest {

    @Test fun placeholderStateLabelDistinguishesFailed() {
        assertEquals("\u6f2b", LoadFeedback.placeholderStateLabel(MediaLibrary.TYPE_MANGA, false))
        assertEquals("\u6f2b \u00b7 \u52a0\u8f7d\u5931\u8d25", LoadFeedback.placeholderStateLabel(MediaLibrary.TYPE_MANGA, true))
        assertEquals("PDF \u00b7 \u52a0\u8f7d\u5931\u8d25", LoadFeedback.placeholderStateLabel(MediaLibrary.TYPE_PDF, true))
        assertEquals("\u89c6\u9891", LoadFeedback.placeholderStateLabel(MediaLibrary.TYPE_VIDEO, false))
        assertEquals("\u5a92\u4f53 \u00b7 \u52a0\u8f7d\u5931\u8d25", LoadFeedback.placeholderStateLabel(MediaLibrary.TYPE_NOVEL, true))
        assertEquals("\u5a92\u4f53 \u00b7 \u52a0\u8f7d\u5931\u8d25", LoadFeedback.placeholderStateLabel("unknown", true))
    }

    @Test fun novelCoverTitleTextDedup() {
        assertEquals("\u6211\u7684\u5c0f\u8bf4", LoadFeedback.novelCoverTitleText("  \u6211\u7684\u5c0f\u8bf4  ", true))
        assertEquals("\u672a\u547d\u540d", LoadFeedback.novelCoverTitleText("   ", true))
        assertEquals("\u672a\u547d\u540d", LoadFeedback.novelCoverTitleText("", true))
        assertEquals("\u5c0f\u8bf4", LoadFeedback.novelCoverTitleText("\u6211\u7684\u5c0f\u8bf4", false))
        assertEquals("\u5c0f\u8bf4", LoadFeedback.novelCoverTitleText("", false))
    }
}
