package me.zhanghai.android.files.ui.reader

import androidx.compose.ui.text.font.FontWeight

/** 小说字体粗细档位纯逻辑：细/常规/中粗/粗四档映射 Compose FontWeight（Light/Normal/Medium/Bold）。
 *  默认常规（Normal，保持旧版无字重设置时的行为）；非法档位回退默认档，step 钳制不回绕。
 *  正文与标题同步应用：正文取本档位字重；标题恒取不高于正文一档的字重（标题字重为正文档位索引-1 与
 *  常规之间的下限钳制结果，见 titleWeightOf），避免标题在粗体正文上再叠加更粗而喧宾夺主——即口径为
 *  「标题字重不超过正文字重，至少常规」。档位由调用方持久化到 reader_prefs 的新可选键 font_weight
 *  （旧数据回退默认常规），纯内存计算，不影响排版、进度与字号。 */
object NovelFontWeight {
    const val PREF_KEY = "font_weight"
    val LABELS = listOf("细", "常规", "中粗", "粗")
    const val DEFAULT_INDEX = 1
    val WEIGHTS: List<FontWeight> = listOf(FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.Bold)

    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX

    fun weightOf(index: Int): FontWeight = WEIGHTS[restoreIndex(index)]

    /** 标题字重：不高于正文一档（索引-1），下限钳到常规；正文为细/常规时标题同为常规。 */
    fun titleWeightOf(index: Int): FontWeight {
        val body = restoreIndex(index)
        val titleIdx = (body - 1).coerceAtLeast(DEFAULT_INDEX)
        return WEIGHTS[titleIdx]
    }

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)

    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
