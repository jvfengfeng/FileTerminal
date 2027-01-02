package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第526批：视频播放器倍速与画质选择弹窗 UI 复查纯逻辑（手工核算）。
// 画质：工程为本地/保险箱单文件播放、无清晰度/码率自适应轨选择面（MediaTracks 仅音轨/字幕轨），不虚构画质弹窗。
// 1) boostHint526：长按加速中央提示仅真实提速时显（原速>=2.0未提速回空串，防同值双报与误报）。
// 2) buttonStateDescription526：底栏倍速钮读屏带当前原速与加速中状态（与 394 菜单选中态、465 字幕钮同口径）。
// 既有口径回归：242 底栏按钮加速期不双报、340 后缀勾菜单、366 六菜单互斥、385 轨道关闭行、\n// 394 倍速/睡眠菜单选中态与单行省略、431 行首勾、465 字幕开关读屏、518 轨道行中段省略。
class BmeBatch526PlayerSpeedQualityUiTest {

    @Test fun boostHint526OnlyWhenBoosting() {
        // 真实提速：effective=max(base,2.0)，中央提示显加速中 2.0x（与旧口径同值逐字一致）
        assertEquals("加速中 2.0x", PlaybackSpeed.boostHint526(1.0f, LongPressSpeed.speedWhilePressed(1.0f)))
        assertEquals("加速中 2.0x", PlaybackSpeed.boostHint526(0.5f, LongPressSpeed.speedWhilePressed(0.5f)))
        assertEquals("加速中 2.0x", PlaybackSpeed.boostHint526(1.5f, LongPressSpeed.speedWhilePressed(1.5f)))
        assertTrue(LongPressSpeed.isBoosting(1.5f))
        // 未提速（原速已达加速档）：回空串不占中央位，底栏原速单显（防同值双报+误报）
        assertEquals("", PlaybackSpeed.boostHint526(2.0f, LongPressSpeed.speedWhilePressed(2.0f)))
        assertEquals("", PlaybackSpeed.boostHint526(3.0f, LongPressSpeed.speedWhilePressed(3.0f)))
        assertFalse(LongPressSpeed.isBoosting(2.0f))
        assertFalse(LongPressSpeed.isBoosting(3.0f))
        // 非有限原速回退默认档后按 1.0 提速口径
        assertEquals("加速中 2.0x", PlaybackSpeed.boostHint526(Float.NaN, LongPressSpeed.speedWhilePressed(Float.NaN)))
    }

    @Test fun buttonStateDescription526() {
        assertEquals("1.0x（正常）", PlaybackSpeed.buttonStateDescription526(1.0f, false))
        assertEquals("1.0x（正常），加速中", PlaybackSpeed.buttonStateDescription526(1.0f, true))
        assertEquals("1.5x", PlaybackSpeed.buttonStateDescription526(1.5f, false))
        assertEquals("1.5x，加速中", PlaybackSpeed.buttonStateDescription526(1.5f, true))
        assertEquals("3.0x", PlaybackSpeed.buttonStateDescription526(3.0f, false))
        // 非有限回退 1.0 正常口径
        assertEquals("1.0x（正常）", PlaybackSpeed.buttonStateDescription526(Float.POSITIVE_INFINITY, false))
    }

    private fun track(kind: Int, selected: Boolean, language: String = "zh", label: String = "") =
        MediaTracks.TrackInfo(kind = kind, groupIndex = 0, trackIndex = 0, language = language, label = label, roleFlags = 0, channelCount = 2, sampleMimeType = "", isExternal = false, isSelected = selected, isSupported = true)

    @Test fun regression242_340_366_385_394_431_465_518() {
        // 242：底栏按钮 1.0 显倍速、加速期显原速不双报
        assertEquals("倍速", PlaybackSpeed.buttonText(1.0f, false))
        assertEquals("倍速", PlaybackSpeed.buttonText(1.0f, true))
        assertEquals("1.5x", PlaybackSpeed.buttonText(1.5f, true))
        assertEquals("0.75", PlaybackSpeed.formatSpeedLabel(0.75f))
        assertEquals("1.5", PlaybackSpeed.formatSpeedLabel(1.5f))
        // 340：后缀勾旧菜单口径保留回归（行首勾 431 为现行，340 函数仅回归）
        assertEquals("1.0x（正常）  ✓", PlaybackSpeed.menuItemText340(1.0f, true))
        // 394/431：现行行首勾与选中态描述同源
        assertEquals("✓ 1.0x（正常）", PlaybackSpeed.menuText431(1.0f, true))
        assertEquals("1.5x", PlaybackSpeed.menuText431(1.5f, false))
        assertEquals("已选中", SleepTimer.menuStateDescription394(true))
        assertEquals("未选中", SleepTimer.menuStateDescription394(false))
        // 366：六菜单互斥判定
        assertTrue(PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_SPEED366, PlayerControlLayout.MENU_SPEED366))
        assertFalse(PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_SPEED366, PlayerControlLayout.MENU_TRACK366))
        assertEquals(PlayerControlLayout.MENU_NONE366, PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_SPEED366, PlayerControlLayout.MENU_SPEED366))
        // 385：关闭字幕行首勾与无轨恒可开、选中态描述
        assertEquals("✓ 关闭字幕", MediaTracks.closeMenuText385(SubtitleSourceMode.MODE_NONE))
        assertTrue(MediaTracks.isTrackMenuOpenable385(emptyList()))
        assertEquals("已选中", MediaTracks.trackMenuStateDescription385(true))
        // 465：字幕开关读屏描述
        assertEquals("已选中", SubtitleToggle.subtitleToggleStateDescription465(true))
        assertEquals("未选中", SubtitleToggle.subtitleToggleStateDescription465(false))
        // 518：轨道行首勾与选中底栏提示分工不变（短名逐字不变）
        assertEquals("✓ 音轨 zh · 双声道", MediaTracks.menuText518(track(MediaTracks.KIND_AUDIO, true), 0, true))
        assertEquals("音轨 zh · 双声道", MediaTracks.menuText518(track(MediaTracks.KIND_AUDIO, false), 0, false))
    }
}
