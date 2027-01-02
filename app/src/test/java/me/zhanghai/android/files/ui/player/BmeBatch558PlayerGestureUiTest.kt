
package me.zhanghai.android.files.ui.player

import me.zhanghai.android.files.vault.PasscodeInputRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 第558批：视频播放器手势提示与锁定界面 UI 复查纯逻辑（手工核算）。
// 1) PasscodeInputRules.playerLockedToast558：播放器锁定退出 Toast 真实三参（曾解锁/从未解锁/本地/未锁定）。
// 2) PlayerControlLayout.centerHintText558/centerHintContentDescription558：中央提示 40 字收口与读屏整行。
// 既有口径回归：420 锁定句三闸、501 锁定标题、369 竖滑提示归属、526 长按加速提示、238/413 中央钮门控。
class BmeBatch558PlayerGestureUiTest {

    @Test fun playerLockedToast558() {
        // 曾解锁后上锁回自动上锁句；从未解锁回已上锁句（与 lockedTitle501 同词）；本地/未锁定恒空
        assertEquals("保险箱已自动上锁", PasscodeInputRules.playerLockedToast558(true, true, true))
        assertEquals("保险箱已上锁", PasscodeInputRules.playerLockedToast558(true, false, true))
        assertEquals("", PasscodeInputRules.playerLockedToast558(false, true, true))
        assertEquals("", PasscodeInputRules.playerLockedToast558(false, false, true))
        assertEquals("", PasscodeInputRules.playerLockedToast558(true, true, false))
        assertEquals("", PasscodeInputRules.playerLockedToast558(true, false, false))
    }

    @Test fun centerHint558() {
        // 短提示原样（亮度/音量/加速中）；恰 40 字原样；41 字尾截 39+省略号共 40；null/空回空
        assertEquals("亮度 60%", PlayerControlLayout.centerHintText558("亮度 60%"))
        assertEquals("加速中 2.0x", PlayerControlLayout.centerHintText558("加速中 2.0x"))
        val s40 = "提示".repeat(20)
        assertEquals(s40, PlayerControlLayout.centerHintText558(s40))
        val s41 = s40 + "尾"
        assertEquals(s40.take(39) + "…", PlayerControlLayout.centerHintText558(s41))
        assertEquals("", PlayerControlLayout.centerHintText558(null))
        assertEquals("", PlayerControlLayout.centerHintText558(""))
        // 队列移除长串（21字）原样不截
        assertEquals("已从队列移除，当前集播完后跳到队列中的下一集", PlayerControlLayout.centerHintText558("已从队列移除，当前集播完后跳到队列中的下一集"))
        // 读屏整行：未截断原样、控制字符折空格、首尾 trim、null/空回空
        assertEquals("已从队列移除，当前集播完后跳到队列中的下一集", PlayerControlLayout.centerHintContentDescription558("已从队列移除，当前集播完后跳到队列中的下一集"))
        assertEquals("a b c", PlayerControlLayout.centerHintContentDescription558("a\nb\tc"))
        assertEquals("提示", PlayerControlLayout.centerHintContentDescription558("  提示  "))
        assertEquals("", PlayerControlLayout.centerHintContentDescription558(null))
        assertEquals("", PlayerControlLayout.centerHintContentDescription558(""))
    }

    @Test fun regression420_501_369_526_238_413() {
        // 420：三闸全真才回自动上锁句，558 新增口径不改此函数
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedToastText420(true, true, true))
        assertEquals("", PasscodeInputRules.lockedToastText420(true, false, true))
        assertEquals("", PasscodeInputRules.lockedToastText420(false, true, true))
        assertEquals("", PasscodeInputRules.lockedToastText420(true, true, false))
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedNoticeLine420(true, true))
        assertEquals("", PasscodeInputRules.lockedNoticeLine420(false, true))
        // 501：锁定标题曾解锁/从未解锁两词，558 播放器 Toast 与之同词
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedTitle501(true))
        assertEquals("保险箱已上锁", PasscodeInputRules.lockedTitle501(false))
        // 369：竖滑松手只清亮度/音量自身提示，他归属保留
        assertNull(PlayerControlLayout.hintAfterVerticalDrag369("亮度 60%"))
        assertNull(PlayerControlLayout.hintAfterVerticalDrag369("音量 40%"))
        assertEquals("加速中 2.0x", PlayerControlLayout.hintAfterVerticalDrag369("加速中 2.0x"))
        assertNull(PlayerControlLayout.hintAfterVerticalDrag369(null))
        // 526：长按加速提示仅加速态非空
        assertEquals("加速中 2.0x", PlaybackSpeed.boostHint526(1.0f, 2.0f))
        assertEquals("", PlaybackSpeed.boostHint526(2.0f, 2.0f))
        // 238/413：中央钮门控不变（提示在显隐藏、PiP 全隐）
        assertTrue(!PlayerControlLayout.shouldShowCenterPlayButton(true, false, false))
        assertTrue(PlayerControlLayout.shouldShowCenterPlayButton(false, false, false))
        assertTrue(!PlayerControlLayout.shouldShowCenterPlayButton413(false, false, false, true))
        assertTrue(!PlayerControlLayout.shouldShowBottomBar413(true))
    }
}
