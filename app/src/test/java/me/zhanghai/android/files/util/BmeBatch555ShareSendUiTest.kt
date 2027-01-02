package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第555批：文件分享与发送弹窗 UI 复查纯逻辑（手工核算）。
// 1) attemptedShareCount555：实际尝试数与全量分离（截断后件数），失败行不带计数不伪成功。
// 2) shareFeedbackLine555：截断行与结果行合并一行（先后不互盖），空项原样通过。
// 既有口径回归：219 结果行与保留选择、315 截断上限、292/344/443 标题、404 选择器标题、148 只读、554 打开方式标记。
class BmeBatch555ShareSendUiTest {

    @Test fun attemptedShareCount555() {
        // 手工核算：上限 100——0/1/99/100 原样，101 与 250 钳为实际尝试的 100，负数归零
        assertEquals(0, ShareAccessRules.attemptedShareCount(0))
        assertEquals(1, ShareAccessRules.attemptedShareCount(1))
        assertEquals(99, ShareAccessRules.attemptedShareCount(99))
        assertEquals(100, ShareAccessRules.attemptedShareCount(100))
        assertEquals(100, ShareAccessRules.attemptedShareCount(101))
        assertEquals(100, ShareAccessRules.attemptedShareCount(250))
        assertEquals(0, ShareAccessRules.attemptedShareCount(-5))
    }

    @Test fun feedbackLine555() {
        val truncated = "文件过多，已先分享前 100 个，另有 150 个未分享"
        val failed = "分享失败，未找到可打开的应用"
        val wildcard = "已打开分享（100 个文件，含多种类型）"
        // 双非空拼一行：截断原因在前、结果在后、单个空格不断行（不被后弹 Toast 盖住）
        assertEquals(truncated + " " + failed, ShareAccessRules.shareFeedbackLine555(truncated, failed))
        assertEquals(truncated + " " + wildcard, ShareAccessRules.shareFeedbackLine555(truncated, wildcard))
        // 单项原样通过、不悬空分隔；皆空回空（外层据此不弹空 Toast）
        assertEquals(failed, ShareAccessRules.shareFeedbackLine555("", failed))
        assertEquals(truncated, ShareAccessRules.shareFeedbackLine555(truncated, ""))
        assertEquals("", ShareAccessRules.shareFeedbackLine555("", ""))
        assertEquals("", ShareAccessRules.shareFeedbackLine555(null, null))
        // 空白行 trim 后按空处理
        assertEquals(failed, ShareAccessRules.shareFeedbackLine555("   ", "  " + failed + "  "))
    }

    @Test fun regression219_315_292_148_554() {
        // 219：失败固定句不带计数（555 计数只进成功/通配行，失败行逐字不变）、通配与成功行计数入参为实际尝试数
        assertEquals("分享失败，未找到可打开的应用", ShareAccessRules.shareResultLine(ShareAccessRules.ShareOutcome.FAILED, 250))
        assertEquals("已打开分享（3 个文件，含多种类型）", ShareAccessRules.shareResultLine(ShareAccessRules.ShareOutcome.WILDCARD_SUCCESS, 3))
        assertEquals("已打开分享（100 个文件，含多种类型）", ShareAccessRules.shareResultLine(ShareAccessRules.ShareOutcome.WILDCARD_SUCCESS, ShareAccessRules.attemptedShareCount(250)))
        assertTrue(ShareAccessRules.shouldKeepSelection(ShareAccessRules.ShareOutcome.FAILED))
        assertFalse(ShareAccessRules.shouldKeepSelection(ShareAccessRules.ShareOutcome.SUCCESS))
        // 315：截断上限与余数不变（555 只改计数取数与提示合并，不改上限）
        assertEquals(100, ShareAccessRules.MAX_SHARE_FILES)
        assertEquals("文件过多，已先分享前 100 个，另有 150 个未分享", ShareAccessRules.shareTruncatedLine(250))
        assertFalse(ShareAccessRules.shouldTruncateShare(100))
        assertTrue(ShareAccessRules.shouldTruncateShare(101))
        // 292/344/443：分享标题单/多文件保扩展与二十四字上限不变
        assertEquals("photo.jpg", ShareAccessRules.shareTitle("photo.jpg", 1))
        assertEquals("photo.jpg 等3 个文件", ShareAccessRules.shareTitle("photo.jpg", 3))
        assertEquals(24, ShareAccessRules.shareTitle("x".repeat(40) + ".jpg", 1).length)
        assertTrue(ShareAccessRules.shareTitle("x".repeat(40) + ".jpg", 3).endsWith(".jpg 等3 个文件"))
        // 404：选择器标题空名回退不变
        assertEquals("打开方式", ShareAccessRules.chooserTitle404(null, 1))
        // 148：查看只读、编辑授写不变
        assertFalse(ShareAccessRules.shouldGrantWrite(false))
        assertTrue(ShareAccessRules.shouldGrantWrite(true))
        // 554：打开方式当前类型折算与标记不变
        assertEquals(1, ShareAccessRules.openAsCurrentIndex554("image/png", false))
        assertEquals("图片（当前类型）", ShareAccessRules.openAsItemLabel554("图片", 1, 1))
    }
}
