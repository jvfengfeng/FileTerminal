package me.zhanghai.android.files.ui.reader

/** 小说朗读播放守卫纯逻辑（第 171 批）：与 Android TTS 类型解耦，便于单测。
 *  覆盖三类真实边界：TTS 引擎不可用、音频焦点被抢、耳机拔出。调用方只把系统回调折算成这里枚举的事件，
 *  是否停朗读与提示文案全在纯逻辑里：停朗读口径单一（与既有手动停止同路径 stopSpeaking），
 *  不改变语速/音调/定时档位记忆，不新增设置项。 */
object TtsPlaybackGuard {

    /** 系统事件分类：由调用方映射进来（引擎初始化失败、焦点变化、音频设备断开、进入后台）。 */
    enum class Event { ENGINE_UNAVAILABLE, AUDIO_FOCUS_LOST, AUDIO_FOCUS_LOST_TRANSIENT, AUDIO_DEVICE_DISCONNECTED, APP_BACKGROUND }

    /** 决策结果：是否停当前朗读、是否给用户提示、提示文案 key 由 hintOf 给出。 */
    data class Decision(val shouldStop: Boolean, val showHint: Boolean, val hintKey: String)

    /** 停朗读判定：焦点丢失（永久或暂时）、耳机拔出、切后台均停；未在朗读时不重复动作。 */
    fun shouldStop(event: Event, speaking: Boolean): Boolean =
        speaking && event != Event.ENGINE_UNAVAILABLE

    /** 提示判定：只有用户正期待朗读时才打扰——不可用永提示（点听书时），焦点/拔出/后台在朗读中提示。 */
    fun shouldHint(event: Event, speaking: Boolean, attempted: Boolean): Boolean =
        when (event) {
            Event.ENGINE_UNAVAILABLE -> attempted
            Event.AUDIO_FOCUS_LOST, Event.AUDIO_FOCUS_LOST_TRANSIENT, Event.AUDIO_DEVICE_DISCONNECTED, Event.APP_BACKGROUND -> speaking
        }

    /** 提示文案：按事件区分语义；无提示时返回空串。保险箱小说与本地小说共用同一文案（不带章节正文）。 */
    fun hintOf(event: Event, speaking: Boolean, attempted: Boolean): String {
        if (!shouldHint(event, speaking, attempted)) return ""
        return when (event) {
            Event.ENGINE_UNAVAILABLE -> "系统朗读引擎不可用（未安装或初始化失败），无法听书。请在系统设置中检查文字转语音引擎。"
            Event.AUDIO_FOCUS_LOST -> "音频被其他应用占用，朗读已停止。"
            Event.AUDIO_FOCUS_LOST_TRANSIENT -> "来电或通知打断，朗读已停止。"
            Event.AUDIO_DEVICE_DISCONNECTED -> "耳机已拔出，朗读已停止。"
            Event.APP_BACKGROUND -> "切到后台，朗读已停止。"
        }
    }

    /** 决策聚合：停与提示同口径（有提示即说明已处理监听事件，避免静默停或静默无反应）。 */
    fun decide(event: Event, speaking: Boolean, attempted: Boolean): Decision =
        Decision(shouldStop(event, speaking), shouldHint(event, speaking, attempted), hintKeyOf(event))

    private fun hintKeyOf(event: Event): String = when (event) {
        Event.ENGINE_UNAVAILABLE -> "engine_unavailable"
        Event.AUDIO_FOCUS_LOST -> "focus_lost"
        Event.AUDIO_FOCUS_LOST_TRANSIENT -> "focus_lost_transient"
        Event.AUDIO_DEVICE_DISCONNECTED -> "device_disconnected"
        Event.APP_BACKGROUND -> "app_background"
    }

    /** 切章是否应停旧章朗读：章节序号变化即停（调用方以旧新序号不等折算），同章内滚动/设置不触发。 */
    fun shouldStopOnChapterChange(previousChapter: Int, currentChapter: Int, speaking: Boolean): Boolean =
        speaking && previousChapter != currentChapter

    // 第370批：语速与音调数值区分纯逻辑——二者同走纯数值倍率格式时在设置面板同行并排难分归属；
    // 此口径语速值带语速前缀、音调值带音调前缀，数值格式本身（两位小数加 x）不变，仅前缀区分同行两值归属。
    fun speechRateLabel370(rate: Float): String = "语速 " + String.format(java.util.Locale.ROOT, "%.2fx", rate)

    fun pitchLabel370(pitch: Float): String = "音调 " + String.format(java.util.Locale.ROOT, "%.2fx", pitch)

    /** 朗读按钮不可用判定：引擎未就绪（初始化中或失败）且尚未尝试朗读时按钮置灰；尝试过后由提示说明原因不静默。 */
    fun isSpeakButtonEnabled(engineReady: Boolean, speaking: Boolean): Boolean = engineReady || speaking

    /** 听书点击口径：未在朗读且引擎未就绪 → 触发不可用提示事件；已在朗读 → 停；就绪 → 正常朗读。 */
    enum class SpeakAction { START, STOP, ENGINE_UNAVAILABLE }

    fun speakAction(engineReady: Boolean, speaking: Boolean): SpeakAction = when {
        speaking -> SpeakAction.STOP
        !engineReady -> SpeakAction.ENGINE_UNAVAILABLE
        else -> SpeakAction.START
    }

    // 第446批：听书钮无障碍描述纯逻辑——旧口径朗读中与未朗读同图标只靠 tint 区分，读屏与窄屏下分不清当前是听书还是停止、也看不出在读哪章；此口径带一基显示章号，章号小于一时钳到一章，文案不带正文。
    fun speakButtonDescription446(speaking: Boolean, chapterNumber: Int): String {
        val shownChapter446 = chapterNumber.coerceAtLeast(1)
        return if (speaking) "停止朗读（第" + shownChapter446 + "章）" else "听书（第" + shownChapter446 + "章）"
    }

    // 第446批：听书钮朗读状态纯逻辑——在读时为朗读中、引擎就绪未读时为未朗读、未就绪时为引擎未就绪，与第370批按钮可用门控同源但只描述状态不改门控。
    fun speakStateDescription446(speaking: Boolean, engineReady: Boolean): String = when {
        speaking -> "朗读中"
        engineReady -> "未朗读"
        else -> "引擎未就绪"
    }

    // 第446批：朗读启动失败提示纯逻辑——旧口径本章切分为空或首块 speak 未成功时 speaking 恒假且无任何提示，界面看似点了听书无反应；此口径空章与启动失败分开提示，调用方后置到 hintText 浮条。
    fun startFailureHint446(emptyChapter: Boolean): String =
        if (emptyChapter) "本章无可朗读内容" else "朗读启动失败，请重试"

    // 第565批：语速/音调步进钮讲解名纯逻辑——四钮此前 TextButton 无 contentDescription，读屏只播单字钮文案（慢/快/低/高），
    // 在同行并排时归属全靠视觉邻接；此口径拼参数名加动作加当前值（值与同行 speechRateLabel370/pitchLabel370 同格式），
    // 可见单字文案与 559 端点禁用不变（与 519 步进钮讲解、565 中央提示读屏同为钮/浮条缺口补法）。
    fun speechRateStepDescription565(decrease: Boolean, rate: Float): String =
        (if (decrease) "调慢语速，当前 " else "调快语速，当前 ") + speechRateLabel370(rate)

    fun pitchStepDescription565(decrease: Boolean, pitch: Float): String =
        (if (decrease) "调低音调，当前 " else "调高音调，当前 ") + pitchLabel370(pitch)

    // 第565批：中央短提示浮条读屏纯逻辑——底部 hintText 浮条此前为纯展示 Text 无 semantics，朗读启动失败（446）/
    // 引擎不可用（171）等关键提示只靠视觉单行尾截，长句读屏不可达且不可播报；此口径回未截断整行
    // （控制字符折单行空格、trim、空回空不渲染），与可见单行省略和 2.5 秒自清不变；文案均为程序固定句不含正文/文件名。
    fun hintContentDescription565(text: String?): String =
        (text ?: "").replace(Regex("[\\r\\n\\t\\u0000-\\u001F\\u007F]+"), " ").trim()

}
