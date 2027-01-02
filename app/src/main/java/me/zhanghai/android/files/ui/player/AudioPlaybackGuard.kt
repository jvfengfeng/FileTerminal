package me.zhanghai.android.files.ui.player

/**
 * 音频播放边界纯逻辑（第 152 批）：进度拖动钳制与保险箱锁定时暂停判定，不触 Android，便于单测。
 * 音频焦点与耳机拔出由 PlayerActivity 的 Media3/系统广播链处理（见该文件第 152 批注释），
 * 此处仅集中可复算的数值与状态口径。
 */
object AudioPlaybackGuard {

    /**
     * 进度滑杆拖动目标钳制（纯逻辑）：
     * 时长未知（totalMs 小于等于 0）时恒返回当前播放位置（不产生越界 seek），调用方据此不调用 seekTo；
     * 时长已知时把目标钳到 0..totalMs（复用 PlayerSeekScrub 同口径的区间钳制）。
     * 入参 currentMs 为拖动前播放器位置（已由调用方钳非负），targetMs 为滑杆值转 Long。
     */
    fun seekTargetMs(targetMs: Long, totalMs: Long, currentMs: Long): Long {
        if (totalMs <= 0L) return currentMs.coerceAtLeast(0L)
        return targetMs.coerceIn(0L, totalMs)
    }

    /** 时长未知时滑杆是否可交互（纯判定）：未知时长下拖动无意义且会越界，返回 false 禁用。 */
    fun isSeekEnabled(totalMs: Long): Boolean = totalMs > 0L

    /**
     * 锁定时是否应暂停（保险箱播放专用，纯判定）：保险箱条目在锁定时不应继续出声，
     * 故 isVault 且未解锁时返回 true 示意暂停；本地条目与解锁态均返回 false 不干预播放。
     */
    fun shouldPauseWhenLocked(isVault: Boolean, unlocked: Boolean): Boolean =
        isVault && !unlocked

    // 保险箱锁定时是否应释放播放器（纯判定）：命中锁定时暂停的保险箱条目除暂停外释放播放器，
    // 使明文块引用随播放器一并释放、界面随上锁退出；本地条目与解锁态不释放。
    fun shouldReleaseWhenLocked(isVault: Boolean, unlocked: Boolean): Boolean =
        shouldPauseWhenLocked(isVault, unlocked)

    // 第224批：播完写「已播完」进度前的完成判定（纯逻辑）。收口 saveProgress 与 STATE_ENDED
    // 两段口径：时长未知或零时长损坏不写（避免未知总长误标已读完）；位置在结尾 1 秒内或已 ENDED
    // 视为完成（saveProgress 不再把已播完条目写回中间进度）。从头不存门槛仍在 saveProgress 处保留。
    fun isCompletedForProgress(positionMs: Long, durationMs: Long, playbackStateEnded: Boolean): Boolean {
        if (playbackStateEnded) return true
        if (durationMs <= 0L) return false
        return positionMs >= durationMs - 1000L
    }

    // 第288批：自动续播落点钳制纯逻辑。切集与队列重建沿用各集保存位置时，旧文件被替换为
    // 更短版本后保存位置可超过新总长，ExoPlayer seek 超界落 POSITION_AT_END 直接 ENDED 被误标已播完；
    // 此口径在已知总长时钳到总长减 END_MARGIN（与 ResumePrompt 同口径尾距），总长未知时仅钳非负，
    // 负保存归零。调用方以 player.duration 或存储总长（setProgress 落盘的 dur）作已知总长传入。
    fun clampResumeSeekMs(savedPositionMs: Long, durationMs: Long): Long {
        val pos = savedPositionMs.coerceAtLeast(0L)
        if (durationMs <= 0L) return pos
        if (durationMs <= 1000L) return 0L
        return pos.coerceAtMost(durationMs - 1000L)
    }

    // 第288批：切集后保存位置是否可直接落点纯判定。总长已知且保存位置已到或超过总长减尾距时
    // 视为该集已播完残留进度，不应以切集 seek 触发 ENDED 误标，调用方改落 0 从头（与播完清零口径一致）。
    fun savedPositionIsCompleted(savedPositionMs: Long, durationMs: Long): Boolean {
        if (durationMs <= 0L) return false
        if (savedPositionMs <= 0L) return false
        return savedPositionMs >= durationMs - 1000L
    }

    // 第300批：无玩家总长时仍要落媒体库进度（调用方传入的已存总长）：已存总长已知且保存位置已到尾距内时视为已播完残留，不直接落点，应回零从头；总长未知（落盘 0）按保存原值钳非负续播；保存非正恒回零。仅纯判定，不触播放器与存储。
    fun residualResumeSeekMs(savedPositionMs: Long, knownTotalMs: Long): Long {
        val pos = savedPositionMs.coerceAtLeast(0L)
        if (pos <= 0L) return 0L
        if (knownTotalMs <= 0L) return pos
        if (savedPositionIsCompleted(pos, knownTotalMs)) return 0L
        return clampResumeSeekMs(pos, knownTotalMs)
    }

    // 拔出暂停判定（纯判定）：拔出事件到达且正在播放时暂停；未播放不干预（与无播时无异）。
    fun shouldPauseOnBecomingNoisy(isPlaying: Boolean, becameNoisy: Boolean): Boolean =
        becameNoisy && isPlaying

    // 第310批：同条目内倍速保持纯判定。切歌（同步切集 seek）不重建播放器，ExoPlayer 倍速是
    // 会话级属性而非条目级，切歌本身不改倍速；此口径仅供调用方与单测把「切歌期间原速不变、
    // 长按加速中不降速、被释放后不套用」三段语义对账：长按中保留有效倍速（忽略新原速套用），
    // 未按住时跟随菜单原速（经 PlaybackSpeed.restore 钳档后比较由调用方负责）。
    fun shouldKeepSpeedAcrossItemChange(pressed: Boolean, released: Boolean): Boolean =
        !released && pressed

    // 第310批：睡眠定时跨切歌重置判定纯逻辑。轮询按「媒体键变化」侦测切歌：首次观测（上次键为空）
    // 只记账不重置；键变化且分钟档启用时重置冻结剩余（新条目从全额剩余起算，旧集剩余不在新集
    // 继续走）；键变化但未启用分钟档时不干预。调用方在进度轮询开头调用。
    // Batch 320: queue rebuild (setMediaItems) may replace the item before the poll
    // loop ever observed its media key, so previous==null yet a deadline/frozen
    // remainder armed for the previous item still exists. In that case too the
    // timed sleep must restart from full duration for the new item. Only when no
    // deadline and no frozen remainder exist is the first observation a no-op.
    fun shouldResetSleepOnItemChangeUnobserved(
        previousMediaKey: String?,
        currentMediaKey: String?,
        sleepOption: Int,
        hasArmedSleep: Boolean
    ): Boolean =
        previousMediaKey == null && currentMediaKey != null && hasArmedSleep && SleepTimer.isTimedMinutes(sleepOption)

    fun shouldResetSleepOnItemChange(
        previousMediaKey: String?,
        currentMediaKey: String?,
        sleepOption: Int
    ): Boolean =
        previousMediaKey != null && currentMediaKey != null &&
            previousMediaKey != currentMediaKey && SleepTimer.isTimedMinutes(sleepOption)


    // 第465批：纯音频封面占位显隐纯逻辑——无视频轨时画面恒黑，用户看不出在播哪首。
    // 此口径仅无视频轨显示占位大图标加曲名（曲名由调用方传入已展示名，不落盘新字段），
    // 有视频轨恒不显防与视频画面同位叠放。
    fun shouldShowAudioCover465(hasVideoTrack: Boolean): Boolean = !hasVideoTrack

    // 第465批：音频封面占位读屏描述纯逻辑——占位区为非交互纯展示，图标与曲名拼一处供 contentDescription 消费。
    // 曲名空时退纯音频播放中句，名去首尾空格，不拼孤悬分隔。
    fun audioCoverContentDescription465(title: String?): String {
        val trimmed465 = title?.trim().orEmpty()
        return if (trimmed465.isEmpty()) "音频播放中" else "音频播放中：" + trimmed465
    }
    // 第562批：纯音频封面曲名可见行读屏纯逻辑——可见曲名行此前的 Text 无 contentDescription，mergeDescendants=true 的
    // 占位容器描述（465）只播一次「音频播放中：曲名」，长曲名可见行尾截后聚焦该行时读屏只剩截断尾；此口径与465容器描述同源取未截断整名，
    // 控制字符折单行空格、trim，空回空不渲染（调用方空名不画行不变）。保险箱曲名只读内存展示名、不落盘。
    fun audioCoverTitleVisibleText562(title: String?): String =
        (title ?: "").replace(Regex("[\\r\\n\\t\\u0000-\\u001F\\u007F]+"), " ").trim()

    // 第562批：睡眠定时钮状态读屏纯逻辑——钮文案 buttonText 已报剩余/关闭，钮本身此前无 stateDescription，读屏聚焦只听文案不知定时是否已开启；
    // 此口径开启回已选中、关闭回未选中（与倍速钮526、轨道行385同分工：文案报值、stateDescription报开关态）；未知值按钮文案回关闭句故同回未选中。
    fun sleepButtonStateDescription562(sleepOption: Int): String =
        if (SleepTimer.isTimedMinutes(sleepOption) || SleepTimer.isEndOfEpisode(sleepOption)) "已选中" else "未选中"

}
