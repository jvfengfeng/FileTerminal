package me.zhanghai.android.files.ui.reader

/** 小说听书语速与音调的持久化纯逻辑：档位钳制，避免非法存量值传给系统 TTS。 */
object TtsSettings {
    const val PREF_SPEECH_RATE = "tts_speech_rate"
    const val PREF_PITCH = "tts_pitch"

    const val DEFAULT_SPEECH_RATE = 1.0f
    const val DEFAULT_PITCH = 1.0f
    const val MIN_SPEECH_RATE = 0.5f
    const val MAX_SPEECH_RATE = 2.0f
    const val MIN_PITCH = 0.5f
    const val MAX_PITCH = 1.5f

    /** 语速档位（相对系统默认 1.0）与音调档位，钳到合法区间；非有限数回退默认值。 */
    val SPEECH_RATES: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    val PITCHES: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f)

    private fun clampTo(v: Float, min: Float, max: Float, fallback: Float): Float =
        if (v.isNaN() || v.isInfinite()) fallback else v.coerceIn(min, max)

    fun speechRate(v: Float): Float = clampTo(v, MIN_SPEECH_RATE, MAX_SPEECH_RATE, DEFAULT_SPEECH_RATE)
    fun pitch(v: Float): Float = clampTo(v, MIN_PITCH, MAX_PITCH, DEFAULT_PITCH)

    /** 把任意存量值恢复到最近的合法档位（与倍速记忆同一策略，超界钳端点）。 */
    fun restoreSpeechRate(v: Float): Float {
        val c = speechRate(v)
        return SPEECH_RATES.minByOrNull { kotlin.math.abs(it - c) } ?: DEFAULT_SPEECH_RATE
    }

    fun restorePitch(v: Float): Float {
        val c = pitch(v)
        return PITCHES.minByOrNull { kotlin.math.abs(it - c) } ?: DEFAULT_PITCH
    }

    fun isValidSpeechRate(v: Float): Boolean = SPEECH_RATES.any { it == v }
    fun isValidPitch(v: Float): Boolean = PITCHES.any { it == v }
}
