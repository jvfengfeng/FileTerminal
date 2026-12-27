package me.zhanghai.android.files.ui.player

/** 播放器设置行高档位纯逻辑：紧凑/标准/宽松三档最小行高 dp（36/44/52），默认标准 44dp 与旧版底部控制条按钮行自然高度量级接近。
 * 仅作用于底部控制条按钮行（倍速/画面比例/循环/字幕等 TextButton 行）与倍速菜单项的最小行高（按钮文案与切换口径不变）；进度条、顶栏标题与选集/书签弹窗不受本档影响。
 * 档位由调用方持久化到 player_progress 新可选键 __setting_row_height__，非法回退默认档，step 钳制不回绕；控制条按钮点击以 next 钳制切档（到顶停留宽松档）并经既有 hint 提示当前档位。 */
object PlayerSettingRowHeight {
    const val PREF_KEY = "__setting_row_height__"
    val LABELS = listOf("紧凑", "标准", "宽松")
    val DP_VALUES = listOf(36, 44, 52)
    const val DEFAULT_INDEX = 1
    val DEFAULT_DP: Int = DP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun dpOf(index: Int): Int = DP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun next(index: Int): Int = step(index, 1)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
