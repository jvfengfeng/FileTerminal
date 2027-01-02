package me.zhanghai.android.files.ui.player

import java.util.Locale

/**
 * Video A-B segment loop pure logic (batch 60).
 * A/B are millisecond positions within the current item only (never persisted,
 * cleared on item switch / queue rebuild / exit). Loop is active only when both
 * points are set and B > A. The poller seeks back to A once playback reaches B.
 * Coexists with speed / resume progress / intro-outro skip: loop check runs in the
 * existing 250ms position poller; seeking back to A is a normal seek, so progress
 * saving keeps saving the in-segment position.
 */
object VideoSegmentLoop {

    data class Segment(val aMs: Long, val bMs: Long)

    const val UNSET = -1L

    fun isValidSegment(aMs: Long, bMs: Long): Boolean = aMs >= 0L && bMs > aMs

    fun activeSegment(aMs: Long, bMs: Long): Segment? =
        if (isValidSegment(aMs, bMs)) Segment(aMs, bMs) else null

    fun isActive(aMs: Long, bMs: Long): Boolean = activeSegment(aMs, bMs) != null

    /** Playback reached B (poll granularity 250ms, so >= B counts as reached). */
    fun reachedEnd(positionMs: Long, segment: Segment?): Boolean =
        segment != null && positionMs >= segment.bMs

    /** Position strictly inside [A, B): at B the loop fires, before A it is outside. */
    fun inside(positionMs: Long, segment: Segment?): Boolean =
        segment != null && positionMs >= segment.aMs && positionMs < segment.bMs

    /** Should the poller seek back to A now? Requires playing, not user-seeking,
     *  *  an active segment and position at/past B (caller passes those flags in). */
    fun shouldLoopBack(positionMs: Long, segment: Segment?, isPlaying: Boolean, userSeeking: Boolean): Boolean =
        segment != null && isPlaying && !userSeeking && reachedEnd(positionMs, segment)

    /** Seek target when looping back: A itself. */
    fun loopBackTarget(segment: Segment?): Long = segment?.aMs ?: 0L

    fun durationMs(segment: Segment?): Long = segment?.let { (it.bMs - it.aMs).coerceAtLeast(0L) } ?: 0L

    /** Setting A after B was set: if A >= B the old B is invalidated (returns UNSET)
     *  *  so the user must set B again; setting A with no B keeps B unset. */
    fun bAfterSettingA(newAMs: Long, currentBMs: Long): Long =
        if (newAMs >= 0L && currentBMs != UNSET && bMsNotAfterA(newAMs, currentBMs)) UNSET else currentBMs

    private fun bMsNotAfterA(aMs: Long, bMs: Long): Boolean = bMs <= aMs

    /** Setting B when A is unset or B <= A is rejected: returns UNSET (no loop). */
    fun acceptedB(aMs: Long, requestedBMs: Long): Long =
        if (aMs >= 0L && requestedBMs > aMs) requestedBMs else UNSET

    // 第127批：A/B 超出总时长钳制——旧口径 B>duration 时轮询位置永达不到 B，片段静默失效却仍显示 loop on。
    // durationMs<=0（时长未就绪/TIME_UNSET）不钳制；钳后 B<=A 视为无效由调用方清 B。
    fun clampABToDuration(aMs: Long, bMs: Long, durationMs: Long): Pair<Long, Long> {
        if (durationMs <= 0L) return aMs to bMs
        val ca = if (aMs >= 0L) minOf(aMs, durationMs) else aMs
        val cb = if (bMs >= 0L) minOf(bMs, durationMs) else bMs
        return ca to cb
    }

    /** 设定 B 时的时长感知接受：A 未设或钳后 B<=A 回 UNSET，否则回钳制后的 B。 */
    fun acceptedBInDuration(aMs: Long, requestedBMs: Long, durationMs: Long): Long {
        if (aMs < 0L) return UNSET
        val (_, cb) = clampABToDuration(aMs, requestedBMs, durationMs)
        return if (cb > aMs) cb else UNSET
    }

    fun segmentLabel(aMs: Long, bMs: Long, formatTime: (Long) -> String): String {
        val seg = activeSegment(aMs, bMs)
        return when {
            seg != null -> String.format(Locale.ROOT, "AB %s-%s", formatTime(seg.aMs), formatTime(seg.bMs))
            aMs >= 0L -> String.format(Locale.ROOT, "A %s", formatTime(aMs))
            bMs >= 0L -> String.format(Locale.ROOT, "B %s", formatTime(bMs))
            else -> "AB off"
        }
    }

    // 第566批：AB 循环底栏钮读屏纯逻辑——设A/设B 两钮此前仅靠文字+tint（蓝=已设/白=未设）区分状态，无 contentDescription/stateDescription，
    // 读屏只播「设A」「设B」两字分不清点已设与否（设B 在 A 未设时点下只回提示）；清除行同理仅播当前片段标签不知是清除动作。
    // 此口径讲解名带动作与当前点位时间（分钟/秒口径同 formatPlayTime 的 "%02d:%02d" 秒级折算），
    // 状态描述回已设/未设两态（与 562 睡眠钮、565 步进钮讲解同分工：讲解报动作与值、状态报开关态）。时间口径在此自持与播放器 formatPlayTime 同源，改秒格式时须同步。
    fun setPointDescription566(isA: Boolean, set: Boolean, pointMs: Long, formatTime: (Long) -> String): String =
        (if (isA) "设A点" else "设B点") + "，当前" + (if (set) formatTime(pointMs) else "未设")

    fun pointStateDescription566(set: Boolean): String = if (set) "已设" else "未设"

    // 第566批：底栏清除行讲解名纯逻辑——行文案 segmentLabel 只报当前片段（AB x-y/A x/B x/AB off），读屏不知点击是清除该片段；
    // 此口径在片段标签前加动作前缀「清除片段，」，未设片段（off）时点击本为无操作亦同(prefix)不伪造已清除结果（与报文案本体 segmentLabel 不变）。
    fun clearSegmentDescription566(aMs: Long, bMs: Long, formatTime: (Long) -> String): String =
        "清除片段，" + segmentLabel(aMs, bMs, formatTime)

    // 第566批：睡眠定时钮完整读屏纯逻辑——562 已补 stateDescription 开关态，钮讲解名此前仅播 buttonText（关闭时为「定时」，
    // 与分钟档首字同形）且无参数归属；此口径讲解名回「睡眠定时，<buttonText>」与 394 菜单 label 同源（分钟档报剩余由 buttonText 承载），
    // stateDescription（562）与菜单选中态（394）不变。
    fun sleepButtonDescription566(value: Int): String = "睡眠定时，" + SleepTimer.buttonText(value, -1L)

    fun statusLabel(aMs: Long, bMs: Long): String = when {
        isActive(aMs, bMs) -> "loop on"
        aMs >= 0L || bMs >= 0L -> "partial"
        else -> "loop off"
    }
}
