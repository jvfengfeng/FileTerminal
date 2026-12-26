package me.zhanghai.android.files.ui.player

/** 视频倍速档位与恢复钳制（纯逻辑，无 Android 依赖）。 */
object PlaybackSpeed {
    val SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
    const val DEFAULT_SPEED = 1.0f
    const val PREF_KEY = "__playback_speed__"

    /** 把任意存量值恢复为最近的合法档位：非有限数回退默认，超出范围钳到最近端点档位。 */
    fun restore(raw: Float): Float {
        if (!raw.isFinite()) return DEFAULT_SPEED
        var best = SPEEDS[0]
        var bestDiff = Float.MAX_VALUE
        for (s in SPEEDS) {
            val d = kotlin.math.abs(s - raw)
            if (d < bestDiff) { bestDiff = d; best = s }
        }
        return best
    }

    fun isValid(value: Float): Boolean = SPEEDS.any { kotlin.math.abs(it - value) < 0.0001f }
}
