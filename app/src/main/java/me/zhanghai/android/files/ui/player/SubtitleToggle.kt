package me.zhanghai.android.files.ui.player

/** 视频字幕开关记忆的纯逻辑：缺键默认开（保持旧版有字幕即显示行为），有存量按值恢复。
 *  应用口径：仅当开关开且当前存在可选字幕轨时才显示字幕（经 SubtitleView 可见性）；
 *  本地与保险箱视频共用同一开关（保险箱视频当前无外挂字幕轨，仅记忆档位）。
 *  键 __subtitle_enabled__ 存 player_progress（可选新键），旧数据默认开。 */
object SubtitleToggle {
    const val PREF_KEY = "__subtitle_enabled__"
    const val LABEL_ON = "字幕开"
    const val LABEL_OFF = "字幕关"
    const val DEFAULT_ENABLED = true

    fun restore(hasValue: Boolean, stored: Boolean): Boolean = if (!hasValue) DEFAULT_ENABLED else stored

    fun next(enabled: Boolean): Boolean = !enabled

    fun label(enabled: Boolean): String = if (enabled) LABEL_ON else LABEL_OFF

    // 第465批：字幕开关钮读屏态纯逻辑——钮文案已切字幕开或关，但读屏仍只读字幕一词听不出当前态。
    // 此口径开回已选中、关回未选中，与倍速与睡眠菜单第394批 stateDescription 同词。
    fun subtitleToggleStateDescription465(enabled: Boolean): String = if (enabled) "已选中" else "未选中"

    /** 是否应显示字幕：开关开且有字幕轨；无字幕轨时恒 false，与开关记忆无关。 */
    fun shouldShow(enabled: Boolean, hasSubtitleTrack: Boolean): Boolean = enabled && hasSubtitleTrack

    /** 按钮可用性口径：无字幕轨时按钮禁用（置灰），避免误以为切换无效或误改记忆。 */
    fun isButtonEnabled(hasSubtitleTrack: Boolean): Boolean = hasSubtitleTrack

    /** 第300批：字幕开关生效口径——开关关时外挂与内嵌字幕均不显示（恢复时关不误显）；开关开才走来源模式判定。 */
    fun isEffective(enabled: Boolean): Boolean = enabled
}
