package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.MangaItemPrefs
import me.zhanghai.android.files.library.MangaItemPrefsLogic
import org.junit.Assert.assertEquals
import org.junit.Test

/** 第144批：设置恢复钳制纯逻辑单测（断言手工复算）。
 *  NovelReaderSettings：字号 12..32 默认 18，行距 1.2..2.4 默认 1.7，字体下标 0..count-1 默认 0（FONT_OPTIONS.size=3）；
 *  MangaItemPrefsLogic.normalizeMode：mode 钳 0..2。
 *  纯逻辑无 Android/org.json 依赖，无需 Robolectric。Float 断言以字面常量精确比较（钳制返回区间端点常量或原值）。 */
class BmeBatch144SettingsRestoreTest {

    @Test fun novelFontSizeRestoreClampsAndDefaults() {
        // 复算：18 合法原样；11.5->12 下限；32.5->32 上限；NaN/+Inf 回退默认 18；0->12（非默认，钳制口径）
        assertEquals(18f, NovelReaderSettings.restoreFontSize(18f), 0f)
        assertEquals(12f, NovelReaderSettings.restoreFontSize(11.5f), 0f)
        assertEquals(32f, NovelReaderSettings.restoreFontSize(32.5f), 0f)
        assertEquals(18f, NovelReaderSettings.restoreFontSize(Float.NaN), 0f)
        assertEquals(18f, NovelReaderSettings.restoreFontSize(Float.POSITIVE_INFINITY), 0f)
        assertEquals(12f, NovelReaderSettings.restoreFontSize(0f), 0f)
    }

    @Test fun novelLineSpacingRestoreClampsAndDefaults() {
        // 复算：1.7 合法原样；1.1->1.2 下限；9.9->2.4 上限；NaN 回退默认 1.7
        assertEquals(1.7f, NovelReaderSettings.restoreLineSpacing(1.7f), 0f)
        assertEquals(1.2f, NovelReaderSettings.restoreLineSpacing(1.1f), 0f)
        assertEquals(2.4f, NovelReaderSettings.restoreLineSpacing(9.9f), 0f)
        assertEquals(1.7f, NovelReaderSettings.restoreLineSpacing(Float.NaN), 0f)
        assertEquals(1.7f, NovelReaderSettings.restoreLineSpacing(Float.NEGATIVE_INFINITY), 0f)
    }

    @Test fun novelFontOptionRestoreBounds() {
        // 复算（optionCount=3，合法 0/1/2）：0/2 原样；3/-1 -> 默认 0；optionCount=0 时仅 0 合法（coerceAtLeast(1)）
        assertEquals(0, NovelReaderSettings.restoreFontOption(0, 3))
        assertEquals(2, NovelReaderSettings.restoreFontOption(2, 3))
        assertEquals(0, NovelReaderSettings.restoreFontOption(3, 3))
        assertEquals(0, NovelReaderSettings.restoreFontOption(-1, 3))
        assertEquals(0, NovelReaderSettings.restoreFontOption(0, 0))
        assertEquals(0, NovelReaderSettings.restoreFontOption(5, 0))
    }

    @Test fun mangaModeNormalizeBounds() {
        // 复算：0/1/2 原样；3->2 上限钳；-1->0 下限钳；resolve 对全局 mode=7 先 normalizeMode 再经 resolve 回退条目的 normalize 同口径
        assertEquals(0, MangaItemPrefsLogic.normalizeMode(0))
        assertEquals(1, MangaItemPrefsLogic.normalizeMode(1))
        assertEquals(2, MangaItemPrefsLogic.normalizeMode(2))
        assertEquals(2, MangaItemPrefsLogic.normalizeMode(3))
        assertEquals(0, MangaItemPrefsLogic.normalizeMode(-1))
        assertEquals(2, MangaItemPrefsLogic.resolve(null, MangaItemPrefs(mode = 7)).mode)
        assertEquals(1, MangaItemPrefsLogic.resolve(MangaItemPrefs(mode = 1), MangaItemPrefs(mode = 7)).mode)
    }
}
