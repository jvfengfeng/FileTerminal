
package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第562批：音频播放器均衡器与音效界面 UI 复查纯逻辑（手工核算）。
// 注：本应用无独立均衡器/音效面板（图谱与源码均无 Equalizer/BassBoost 入口），不虚构新面板；
// 音效面即底栏倍速/睡眠等钮的开关态读屏与纯音频封面曲名行。
// 1) AudioPlaybackGuard.audioCoverTitleVisibleText562：纯音频曲名可见行未截断读屏（折空格、trim、空回空）。
// 2) AudioPlaybackGuard.sleepButtonStateDescription562：睡眠钮开关态（分钟档/播完本集已选中、关闭未选中）。
// 既有口径回归：465 封面占位与容器描述、526 倍速钮状态、394 睡眠菜单选中态、152 锁定时判定。
class BmeBatch562AudioFxUiTest {

    @Test fun audioCoverTitle562() {
        // 空/null/纯空白回空；短名原样；首尾trim；控制字符折单行空格
        assertEquals("", AudioPlaybackGuard.audioCoverTitleVisibleText562(null))
        assertEquals("", AudioPlaybackGuard.audioCoverTitleVisibleText562(""))
        assertEquals("", AudioPlaybackGuard.audioCoverTitleVisibleText562("   "))
        assertEquals("夜曲", AudioPlaybackGuard.audioCoverTitleVisibleText562("夜曲"))
        assertEquals("夜曲", AudioPlaybackGuard.audioCoverTitleVisibleText562("  夜曲  "))
        assertEquals("a b c", AudioPlaybackGuard.audioCoverTitleVisibleText562("a\nb\tc"))
        // 长曲名读屏整行不截断（可见行尾截口径不变）
        val long = "很长的歌曲标题".repeat(6)
        assertEquals(long, AudioPlaybackGuard.audioCoverTitleVisibleText562(long))
    }

    @Test fun sleepButtonState562() {
        // 分钟档与播完本集已选中；关闭与未知档未选中（label 未知回定时关同口径）
        assertEquals("已选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.MIN_15))
        assertEquals("已选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.MIN_30))
        assertEquals("已选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.MIN_60))
        assertEquals("已选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.END_OF_EPISODE))
        assertEquals("未选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.OFF))
        assertEquals("未选中", AudioPlaybackGuard.sleepButtonStateDescription562(99))
        assertEquals("未选中", AudioPlaybackGuard.sleepButtonStateDescription562(-99))
    }

    @Test fun regression465_526_394_152() {
        // 465：无视频轨才显封面占位，容器描述空名退纯句、非空拼曲名不变（562只补行内读屏不改容器）
        assertTrue(AudioPlaybackGuard.shouldShowAudioCover465(false))
        assertFalse(AudioPlaybackGuard.shouldShowAudioCover465(true))
        assertEquals("音频播放中", AudioPlaybackGuard.audioCoverContentDescription465(null))
        assertEquals("音频播放中", AudioPlaybackGuard.audioCoverContentDescription465("  "))
        assertEquals("音频播放中：夜曲", AudioPlaybackGuard.audioCoverContentDescription465(" 夜曲 "))
        // 526：倍速钮状态描述不变（562睡眠钮与其同分工）
        assertEquals("1.0x（正常）", PlaybackSpeed.buttonStateDescription526(1.0f, false))
        assertEquals("1.5x，加速中", PlaybackSpeed.buttonStateDescription526(1.5f, true))
        assertEquals("倍速", PlaybackSpeed.buttonText(1.0f, false))
        assertEquals("1.5x", PlaybackSpeed.buttonText(1.5f, true))
        // 394：睡眠菜单行选中态描述不变，562钮态与之同词（已选中/未选中）
        assertEquals("已选中", SleepTimer.menuStateDescription394(true))
        assertEquals("未选中", SleepTimer.menuStateDescription394(false))
        // 睡眠文案本体不变（钮文案报剩余/关闭，562只补开关态）
        assertEquals("定时", SleepTimer.buttonText(SleepTimer.OFF, -1L))
        assertEquals("播完本集", SleepTimer.buttonText(SleepTimer.END_OF_EPISODE, -1L))
        // 152：保险箱锁定暂停/释放判定不变
        assertTrue(AudioPlaybackGuard.shouldPauseWhenLocked(true, false))
        assertTrue(AudioPlaybackGuard.shouldReleaseWhenLocked(true, false))
        assertFalse(AudioPlaybackGuard.shouldPauseWhenLocked(false, false))
        assertFalse(AudioPlaybackGuard.shouldPauseWhenLocked(true, true))
    }
}
