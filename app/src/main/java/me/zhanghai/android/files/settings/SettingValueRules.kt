package me.zhanghai.android.files.settings

import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/** 第213批：设置坏值回退纯逻辑（无 Android 依赖，可单测）。
 *  枚举序数与编码名是仅有的两类可被备份还原或手改持久化写坏的设置值：
 *  序数非数字或越界回退默认序数，编码名未知回退 UTF-8，与各 LiveData 既有回退口径一致。 */
object SettingValueRules {

    const val DEFAULT_CHARSET_NAME: String = "UTF-8"

    /** 枚举序数恢复：文本非数字或不在 0 until count 返回默认序数，默认序数本身越界则钳回 0。 */
    fun restoreEnumOrdinal(rawText: String?, defaultOrdinal: Int, count: Int): Int {
        val safeDefault = if (defaultOrdinal in 0 until count) defaultOrdinal else 0
        if (count <= 0) return safeDefault
        val parsed = rawText?.toIntOrNull() ?: return safeDefault
        return if (parsed in 0 until count) parsed else safeDefault
    }

    // 第239批：黑色夜间开关可用性纯逻辑。黑色夜间仅夜间模式开启时生效（摘要同口径），
    // 夜间模式为 OFF（关闭）时切换黑色开关界面无任何变化属失效入口，故关闭态禁用该开关；
    // 其余模式（跟随系统、开启、按时间、省电）夜间时段可能生效，保持可用。入参传 NightMode 枚举名以避 Android 依赖。
    fun blackNightSwitchEnabled(nightModeName: String?): Boolean {
        return !nightModeName.equals("OFF", ignoreCase = true)
    }

    /** 编码名转 Charset：空白或未知或非法名回退 UTF-8（与文本阅读器 charsetOrDefault 同口径）。 */
    fun charsetOrUtf8(charsetName: String?): Charset {
        val trimmed = charsetName?.trim().orEmpty()
        if (trimmed.isEmpty()) return StandardCharsets.UTF_8
        return try {
            Charset.forName(trimmed)
        } catch (e: Exception) {
            StandardCharsets.UTF_8
        }
    }
}
