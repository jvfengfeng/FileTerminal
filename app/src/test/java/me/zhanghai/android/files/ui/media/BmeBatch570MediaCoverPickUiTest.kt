
package me.zhanghai.android.files.ui.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import me.zhanghai.android.files.library.DialogText
import me.zhanghai.android.files.reader.ImageDecodeRules

// 第570批：媒体库封面选择与裁剪界面 UI 复查纯逻辑（手工核算）。
// 1) CoverCacheKeys.customCoverPickFailure570：选图三类失败短句分流（读不到/非图片/落盘）。
// 2) CoverCacheKeys.customCoverBusy570：选图处理忙态门（忙时两钮同禁用）。
// 既有口径回归：445 失败提示本体、281 采样像素预算、497 刷新键清除、393 封面描述、362/121 占位状态。
// 封面裁剪面核查：书架卡 ContentScale.Crop 为既定竖版裁剪口径（2:3），本批不改裁剪比例与圆角档。
class BmeBatch570MediaCoverPickUiTest {

    @Test fun pickFailure570() {
        // 读不到流与非图片各回固定短句（不带条目名、不带异常全串，与落盘类可操作区分）
        assertEquals("无法读取所选图片", CoverCacheKeys.customCoverPickFailure570("我的漫画", "unreadable"))
        assertEquals("无法读取所选图片", CoverCacheKeys.customCoverPickFailure570(null, "unreadable"))
        assertEquals("所选文件不是图片", CoverCacheKeys.customCoverPickFailure570("我的漫画", "notImage"))
        assertEquals("所选文件不是图片", CoverCacheKeys.customCoverPickFailure570("", "notImage"))
        // 落盘类回带短名固定句（同 445 短名口径，空名回固定句不拼空引号）
        assertEquals("封面保存失败：我的漫画", CoverCacheKeys.customCoverPickFailure570("我的漫画", "save"))
        assertEquals("保存封面失败", CoverCacheKeys.customCoverPickFailure570(null, "save"))
        assertEquals("保存封面失败", CoverCacheKeys.customCoverPickFailure570("   ", "save"))
        // 未知 kind 与落盘同口径（接线 else 分支）
        assertEquals("封面保存失败：我的漫画", CoverCacheKeys.customCoverPickFailure570("我的漫画", "other"))
    }

    @Test fun busy570() {
        // 忙时禁用、空闲可用（两钮共用此门防连点与中途关窗）
        assertTrue(CoverCacheKeys.customCoverBusy570(true))
        assertFalse(CoverCacheKeys.customCoverBusy570(false))
    }

    @Test fun regression445_281_497_393() {
        // 445：失败提示本体不变（570 为其三类分流超集，不改 445 带 detail 括号口径）
        assertEquals("封面保存失败：我的漫画", DialogText.customCoverFailure445("我的漫画", null))
        assertEquals("封面保存失败：我的漫画（无法读取图片）", DialogText.customCoverFailure445("我的漫画", "无法读取图片"))
        // 281：采样须同时满足最长边 420 与像素预算 200000（570 选图沿用 sampleSize 420 边口径不变）
        assertEquals(1, ImageDecodeRules.sampleSize(420, 280, ImageDecodeRules.MAX_THUMB_EDGE_PX))
        assertEquals(2, ImageDecodeRules.sampleSize(840, 560, ImageDecodeRules.MAX_THUMB_EDGE_PX))
        assertEquals(200_000L, ImageDecodeRules.MAX_THUMB_PIXELS)
        assertEquals(2, ImageDecodeRules.sampleSizeForThumb(840, 560, ImageDecodeRules.MAX_THUMB_EDGE_PX))
        // 497：刷新封面只清自动键、自定义键保留（570 忙态门不触缓存键口径）
        assertEquals(listOf(CoverCacheKeys.autoKey("v:1", "manga")), CoverCacheKeys.keysToInvalidateOnRefresh("v:1", "manga"))
        assertTrue(CoverCacheKeys.isCustomKey(CoverCacheKeys.customKey("v:1", "manga", "abc123"), "v:1", "manga"))
        assertFalse(CoverCacheKeys.isCustomKey(CoverCacheKeys.autoKey("v:1", "manga"), "v:1", "manga"))
        // 393：书架卡封面描述回空不双报、拼贴格回标题（570 不触封面描述口径）
        assertEquals(null, MediaCardInfoUi381.coverDescription393("标题", false))
        assertEquals("标题", MediaCardInfoUi381.coverDescription393("标题", true))
    }
}
