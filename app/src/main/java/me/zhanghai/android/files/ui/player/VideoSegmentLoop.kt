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

    fun statusLabel(aMs: Long, bMs: Long): String = when {
        isActive(aMs, bMs) -> "loop on"
        aMs >= 0L || bMs >= 0L -> "partial"
        else -> "loop off"
    }
}
