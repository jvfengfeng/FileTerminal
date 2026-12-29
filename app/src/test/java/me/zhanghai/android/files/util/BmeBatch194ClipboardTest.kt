package me.zhanghai.android.files.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第194批：敏感标记判定纯逻辑（ClipboardPasteRules），口径与剪贴板接线一致。 */
class BmeBatch194ClipboardTest {

    @Test fun sensitiveFlagBySource() {
        // 手工核算：保险箱来源敏感为真，本地来源为假。
        assertTrue(ClipboardPasteRules.shouldMarkSensitive(fromVault = true))
        assertFalse(ClipboardPasteRules.shouldMarkSensitive(fromVault = false))
    }

    @Test fun sensitiveExtraOnlyOnApi33Plus() {
        // 手工核算：仅 sdk>=33 且敏感才写标记；API32 与本地在 API33 均不写。
        assertTrue(ClipboardPasteRules.shouldWriteSensitiveExtra(33, fromVault = true))
        assertTrue(ClipboardPasteRules.shouldWriteSensitiveExtra(34, fromVault = true))
        assertFalse(ClipboardPasteRules.shouldWriteSensitiveExtra(32, fromVault = true))
        assertFalse(ClipboardPasteRules.shouldWriteSensitiveExtra(21, fromVault = true))
        assertFalse(ClipboardPasteRules.shouldWriteSensitiveExtra(33, fromVault = false))
        assertFalse(ClipboardPasteRules.shouldWriteSensitiveExtra(34, fromVault = false))
    }
}
