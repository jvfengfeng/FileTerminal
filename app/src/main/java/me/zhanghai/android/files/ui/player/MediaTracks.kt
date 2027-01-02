package me.zhanghai.android.files.ui.player

/** 音轨/字幕轨描述与选择口径的纯逻辑（第 63 批）：与 Media3 类型解耦，便于单测。
 *  kind：音频=1（C.TRACK_TYPE_AUDIO）、字幕=3（C.TRACK_TYPE_TEXT），视频不列入。
 *  source：外挂字幕与内嵌字幕互斥口径见 SubtitleSourceMode；轨道选择状态由调用方映射进来。 */
object MediaTracks {
    const val KIND_AUDIO = 1
    const val KIND_TEXT = 3

    const val ROLE_DESCRIBES_VIDEO = 1 shl 9
    const val ROLE_CAPTION = 1 shl 6
    const val ROLE_FORCED = 1 shl 1

    data class TrackInfo(
        val kind: Int,
        val groupIndex: Int,
        val trackIndex: Int,
        val language: String,
        val label: String,
        val roleFlags: Int,
        val channelCount: Int,
        val sampleMimeType: String,
        val isExternal: Boolean,
        val isSelected: Boolean,
        val isSupported: Boolean
    ) {
        fun id(): String = kind.toString() + ":" + groupIndex + ":" + trackIndex
    }

    fun channelText(channelCount: Int): String = when (channelCount) {
        1 -> "单声道"
        2 -> "双声道"
        in 3..16 -> channelCount.toString() + " 声道"
        else -> ""
    }

    fun describe(t: TrackInfo, fallbackIndex: Int): String {
        val parts = ArrayList<String>()
        val lang = t.language.trim()
        if (lang.isNotEmpty()) parts.add(lang)
        val lab = t.label.trim()
        if (lab.isNotEmpty() && lab != lang) parts.add(lab)
        if (t.kind == KIND_AUDIO) {
            val ch = channelText(t.channelCount)
            if (ch.isNotEmpty()) parts.add(ch)
        }
        if ((t.roleFlags and ROLE_DESCRIBES_VIDEO) != 0) parts.add("解说")
        if ((t.roleFlags and ROLE_CAPTION) != 0) parts.add("听障字幕")
        if ((t.roleFlags and ROLE_FORCED) != 0) parts.add("强制")
        if (t.isExternal) parts.add("外挂")
        val prefix = if (t.kind == KIND_AUDIO) "音轨" else "字幕轨"
        val suffix = if (parts.isEmpty()) ("#" + (fallbackIndex + 1)) else parts.joinToString(" · ")
        return prefix + " " + suffix
    }

    fun audioTracks(tracks: List<TrackInfo>): List<TrackInfo> = tracks.filter { it.kind == KIND_AUDIO }

    fun textTracks(tracks: List<TrackInfo>): List<TrackInfo> = tracks.filter { it.kind == KIND_TEXT }

    fun embeddedTextTracks(tracks: List<TrackInfo>): List<TrackInfo> =
        tracks.filter { it.kind == KIND_TEXT && !it.isExternal }

    fun externalTextTracks(tracks: List<TrackInfo>): List<TrackInfo> =
        tracks.filter { it.kind == KIND_TEXT && it.isExternal }

    fun hasMultipleTracks(tracks: List<TrackInfo>): Boolean =
        audioTracks(tracks).size > 1 || embeddedTextTracks(tracks).isNotEmpty()

    /** 第 170 批：轨道按钮可用口径——只要当前条目存在任一音轨或内嵌字幕轨就可点开菜单查看当前轨与关闭字幕入口；
     *  无任何轨（含单音轨无字幕）时菜单只显示提示行。旧口径 hasMultipleTracks 把单音轨视频的轨道按钮一并置灰，
     *  用户无法确认当前音轨语言/声道，且与菜单内已有的提示行重复。hasMultipleTracks 保留为可切换口径供提示行使用。 */
    fun isTrackMenuEnabled(tracks: List<TrackInfo>): Boolean =
        audioTracks(tracks).isNotEmpty() || embeddedTextTracks(tracks).isNotEmpty()

    fun menuHint(tracks: List<TrackInfo>): String =
        if (isTrackMenuEnabled(tracks)) "" else "当前视频没有音轨/字幕轨可显示"

    // 第329批：轨道菜单行文案纯逻辑——描述与选中勾同源：选中行追加双空格勾选标记（与倍速菜单同口径），未选中原样；
    // 长轨道名由菜单项 Text 单行省略承载，本函数只拼文案不截断。
    fun menuItemText(track: TrackInfo, fallbackIndex: Int): String =
        describe(track, fallbackIndex) + if (track.isSelected) "  ✓" else ""

    // 第329批：内嵌字幕菜单行有效选中判定纯逻辑——仅当外挂未激活且本轨被选中时标勾，
    // 外挂模式下内嵌轨 isSelected 与会话模式不一致时不误标（与选轨生效口径同源）。
    fun embeddedTextMenuChecked(track: TrackInfo, mode: Int): Boolean =
        track.isSelected && SubtitleSourceMode.isEmbeddedActive(mode)

    // 第366批：轨道菜单行文案纯逻辑——当前勾放行首（后缀勾在长轨名单行省略时被截不可见）；内嵌字幕行追加来源后缀与下方外挂行分清（同语言时此前仅靠字幕轨前缀与外挂字幕泛称难分来源）；
    // 音轨与外挂字幕行描述口径不变。checked 由调用方按有效选中口径传入（内嵌经 embeddedTextMenuChecked）。
    fun menuText366(track: TrackInfo, fallbackIndex: Int, checked: Boolean): String {
        val base = describe(track, fallbackIndex)
        val sourced = if (track.kind == KIND_TEXT && !track.isExternal) base + " \u00b7 \u5185\u5d4c" else base
        return if (checked) "\u2713 " + sourced else sourced
    }

    // 第366批：外挂字幕行文案纯逻辑——与内嵌行同走行首勾口径，外挂模式才标勾，余行原样。
    fun externalMenuText366(mode: Int): String =
        if (SubtitleSourceMode.isExternalActive(mode)) "\u2713 \u5916\u6302\u5b57\u5e55" else "\u5916\u6302\u5b57\u5e55"

    // 第518批：轨道菜单行长名中段省略纯逻辑——菜单行 Text 单行尾截（Ellipsis）对长轨名
    // （语言·标签·声道·角色·来源）只显开头，长标签与尾部声道/角色全截不可见，同语言多轨难分辨；
    // 此口径超限中段省略保首尾（与面包屑 373 行同界：上限 28 字，含省略号共 24 字内容区，
    // 行首勾由 menuText366 外加不计入截断），短名原样与 366 逐字一致。
    fun menuText518(track: TrackInfo, fallbackIndex: Int, checked: Boolean): String {
        val base518 = menuText366(track, fallbackIndex, checked)
        val prefix518 = if (checked) "✓ " else ""
        val body518 = if (checked) base518.removePrefix("✓ ") else base518
        val capped518 = if (body518.length <= 24) body518 else {
            val head518 = 11
            val tail518 = 12
            body518.take(head518) + "…" + body518.takeLast(tail518)
        }
        return prefix518 + capped518
    }

    // 第518批：选轨中央反馈同源行首勾纯逻辑——applyAudioTrackSelection 的 hint 仍走
    // 329 后缀勾 menuItemText（长名时勾在尾被中央提示单行截断不可见），与菜单行 366 行首勾分叉；
    // 此口径改走 menuText518 同源（勾恒行首、长名中段省略），短名与菜单行逐字一致。
    fun selectionHint518(track: TrackInfo): String = menuText518(track, track.trackIndex, true)
    // 第385批：关闭字幕行文案纯逻辑——外挂模式只关内嵌、其余关全部与现有调用方同源；模式为 NONE 时标行首勾与三路轨行同口径，免逐行看勾推断（此前关闭行无选中标记与列表混显）。
    fun closeMenuText385(mode: Int): String {
        val base = if (SubtitleSourceMode.isExternalActive(mode)) "关闭内嵌字幕（外挂继续）" else "关闭字幕"
        return if (mode == SubtitleSourceMode.MODE_NONE) "\u2713 " + base else base
    }

    // 第385批：轨道菜单无轨时可打开纯逻辑——按钮此前无轨时置灰整钮不可点、菜单内提示行成死代码且点轨道钮无反馈；此口径恒可开，有轨时行为不变。
    fun isTrackMenuOpenable385(tracks: List<TrackInfo>): Boolean = true

    // 第385批：轨道菜单行选中态无障碍纯逻辑——供菜单项 stateDescription 共用（第383批漫画 OptionButton 同口径）。
    fun trackMenuStateDescription385(checked: Boolean): String = if (checked) "已选中" else "未选中"

    // B431_TRACK_BUTTON_HINT
    fun trackButtonHint431(tracks: List<TrackInfo>, mode: Int): String {
        val selectedText431 = tracks.firstOrNull { it.kind == KIND_TEXT && it.isSelected }
        if (selectedText431 != null && SubtitleSourceMode.isEmbeddedActive(mode)) return "字幕 " + selectedText431.language.trim().ifEmpty { "轨" }
        if (SubtitleSourceMode.isExternalActive(mode)) return "外挂字幕"
        val selectedAudio431 = tracks.firstOrNull { it.kind == KIND_AUDIO && it.isSelected }
        if (selectedAudio431 != null) return "音轨 " + selectedAudio431.language.trim().ifEmpty { "轨" }
        return "轨道"
    }

    fun selectedTextTrack(tracks: List<TrackInfo>): TrackInfo? =
        textTracks(tracks).firstOrNull { it.isSelected }

    fun selectedAudioTrack(tracks: List<TrackInfo>): TrackInfo? =
        audioTracks(tracks).firstOrNull { it.isSelected }
}

/** 字幕来源互斥纯逻辑（第 63 批）：选内嵌则停外挂、选外挂则停内嵌；关闭字幕两者皆停。
 *  mode 仅会话内存（不持久化），切集按新条目重新判定；外挂指已加载的本地外挂字幕轨。 */
object SubtitleSourceMode {
    const val MODE_NONE = 0
    const val MODE_EMBEDDED = 1
    const val MODE_EXTERNAL = 2

    fun modeForEmbeddedSelection(): Int = MODE_EMBEDDED
    fun modeForExternalSelection(): Int = MODE_EXTERNAL
    fun modeForClosed(): Int = MODE_NONE

    fun isEmbeddedActive(mode: Int): Boolean = mode == MODE_EMBEDDED
    fun isExternalActive(mode: Int): Boolean = mode == MODE_EXTERNAL

    /** 第 119 批：切集时轨道 override 统计量（纯逻辑）。override 绑定 (Media3 groupIndex,trackIndex) 位置而非语言/标签，切集不清空即把上一集选轨位置套到下一集同位置轨（串集）；调用方在过渡回调清 override 前以本口径判定并同步清会话模式/选中态。 */
    fun overrideCountOnSwitch(audioOverrides: Int, textOverrides: Int): Int = audioOverrides.coerceAtLeast(0) + textOverrides.coerceAtLeast(0)

    fun shouldSelect(mode: Int, isExternal: Boolean, isChosenTrack: Boolean): Boolean {
        if (!isChosenTrack) return false
        return if (isExternal) mode == MODE_EXTERNAL else mode == MODE_EMBEDDED
    }

    /** 第300批：选轨覆盖应用口径——纯判定；用户切集清覆盖后本函数只在当集会话内存判定，跨集不复用上集选轨下标。 */
    fun shouldClearOverridesOnTransition(reasonAuto: Boolean, pendingQueueSync: Boolean): Boolean = true

    fun label(mode: Int): String = when (mode) {
        MODE_EMBEDDED -> "内嵌字幕"
        MODE_EXTERNAL -> "外挂字幕"
        else -> "字幕关"
    }
    /** 第280批：关闭内嵌字幕入口的生效与模式口径——外挂模式下该入口只清内嵌不关外挂不改模式；非外挂模式下等同关字幕。hasSubtitleTrack 不参与判定。 */
    fun closeEmbeddedMode(currentMode: Int): Int =
        if (currentMode == MODE_EXTERNAL) MODE_EXTERNAL else MODE_NONE

    /** 第280批：延迟菜单可调口径——仅已加载外挂字幕时可调；仅有未加载候选不可调（调整会误建条目）。 */
    fun isDelayAdjustableExternalLoaded(externalLoaded: Boolean): Boolean = externalLoaded
}
