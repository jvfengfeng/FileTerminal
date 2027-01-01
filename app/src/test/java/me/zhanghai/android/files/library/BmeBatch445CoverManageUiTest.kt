package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

/** 第445批 媒体库条目封面管理界面 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch445CoverManageUiTest {

    @Test fun customCoverFailureWithShortName() {
        // 短名带入：封面保存失败：ok.jpg（6字短名加前缀共13字）
        val line = DialogText.customCoverFailure445("ok.jpg", null)
        assertEquals("\u5c01\u9762\u4fdd\u5b58\u5931\u8d25\uff1aok.jpg", line)
        assertEquals(13, line.length)
    }

    @Test fun customCoverFailureLongNameTruncatesWithExtension() {
        // 长名截断28字同第337批口径：省略号加23个a加.jpg，整行35字
        val line = DialogText.customCoverFailure445("a".repeat(40) + ".jpg", null)
        val expected = "\u5c01\u9762\u4fdd\u5b58\u5931\u8d25\uff1a" + "\u2026" + "a".repeat(23) + ".jpg"
        assertEquals(expected, line)
        assertEquals(35, line.length)
    }

    @Test fun customCoverFailureEmptyAndDetail() {
        // 空名回固定句6字不拼空引号；带细节括在括号后拼，空白细节按无细节
        assertEquals("\u4fdd\u5b58\u5c01\u9762\u5931\u8d25", DialogText.customCoverFailure445("", null))
        assertEquals("\u4fdd\u5b58\u5c01\u9762\u5931\u8d25", DialogText.customCoverFailure445("  ", null))
        assertEquals(6, DialogText.customCoverFailure445("", null).length)
        val withDetail = DialogText.customCoverFailure445("ok.jpg", "\u78c1\u76d8\u5df2\u6ee1")
        assertEquals("\u5c01\u9762\u4fdd\u5b58\u5931\u8d25\uff1aok.jpg\uff08\u78c1\u76d8\u5df2\u6ee1\uff09", withDetail)
        assertEquals(19, withDetail.length)
        assertEquals("\u5c01\u9762\u4fdd\u5b58\u5931\u8d25\uff1aok.jpg", DialogText.customCoverFailure445("ok.jpg", "  "))
    }

    @Test fun confirmName337Regression() {
        // 第337批回归：短名原样与恰界原样
        assertEquals("ok.jpg", DialogText.confirmNameText337("ok.jpg"))
        assertEquals(28, DialogText.confirmNameText337("x".repeat(28)).length)
    }
}