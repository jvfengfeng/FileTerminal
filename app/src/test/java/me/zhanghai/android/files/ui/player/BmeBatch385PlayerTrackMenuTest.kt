package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch385PlayerTrackMenuTest {

    @Test fun closeMenuTextCheckedOnlyWhenNone() {
        assertEquals("\u2713 \u5173\u95ed\u5b57\u5e55", MediaTracks.closeMenuText385(SubtitleSourceMode.MODE_NONE))
        assertEquals(6, MediaTracks.closeMenuText385(SubtitleSourceMode.MODE_NONE).length)
        assertEquals("\u5173\u95ed\u5185\u5d4c\u5b57\u5e55\uff08\u5916\u6302\u7ee7\u7eed\uff09", MediaTracks.closeMenuText385(SubtitleSourceMode.MODE_EXTERNAL))
        assertEquals(12, MediaTracks.closeMenuText385(SubtitleSourceMode.MODE_EXTERNAL).length)
        assertEquals("\u5173\u95ed\u5b57\u5e55", MediaTracks.closeMenuText385(SubtitleSourceMode.MODE_EMBEDDED))
        assertEquals(4, MediaTracks.closeMenuText385(SubtitleSourceMode.MODE_EMBEDDED).length)
    }

    @Test fun openableAndStateDescriptionRegression() {
        // 第385批：无轨时按钮可开菜单只显提示行（提示行口径不变），有轨时行为不变
        assertTrue(MediaTracks.isTrackMenuOpenable385(emptyList()))
        assertEquals("\u5f53\u524d\u89c6\u9891\u6ca1\u6709\u97f3\u8f68/\u5b57\u5e55\u8f68\u53ef\u663e\u793a", MediaTracks.menuHint(emptyList()))
        assertEquals(15, MediaTracks.menuHint(emptyList()).length)
        assertFalse(MediaTracks.isTrackMenuEnabled(emptyList()))
        // 选中态无障碍文案两档各 3 字
        assertEquals("\u5df2\u9009\u4e2d", MediaTracks.trackMenuStateDescription385(true))
        assertEquals("\u672a\u9009\u4e2d", MediaTracks.trackMenuStateDescription385(false))
        // 既有回归：第366批行首勾与内嵌有效勾口径不变
        assertTrue(MediaTracks.embeddedTextMenuChecked(MediaTracks.TrackInfo(kind = MediaTracks.KIND_TEXT, groupIndex = 0, trackIndex = 0, language = "zh", label = "", roleFlags = 0, channelCount = 2, sampleMimeType = "", isExternal = false, isSelected = true, isSupported = true), SubtitleSourceMode.MODE_EMBEDDED))
    }
}
