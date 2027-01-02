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

    // 第262批：菜单类设置项摘要去重纯逻辑。静态摘要若逐字包含某个候选值标签，
    // 与简单摘要提供的当前值同屏双显（如安装包默认动作摘要列举全部选项），应去掉静态摘要只留当前值；
    // 说明性摘要不含候选标签则保留。空白摘要与空白标签不参与判定。
    fun summaryDuplicatesEntryValues(staticSummary: String?, entryValues: List<String>): Boolean {
        val summary = staticSummary?.trim().orEmpty()
        if (summary.isEmpty()) return false
        return entryValues.any { label ->
            val value = label.trim()
            value.isNotEmpty() && summary.contains(value, ignoreCase = true)
        }
    }

    // 第262批：长摘要绑定省略纯逻辑。摘要文本非空才设单行省略，长路径摘要不再多行挤高设置行。
    fun shouldEllipsizeSummary(summaryText: String?): Boolean = !summaryText.isNullOrEmpty()

    // 第311批：设置已存值类型错位回退纯判定。SharedPreferences 中同键被写成另一类型（旧备份还原或外部改持久化）
    // 时 typed getter 抛 ClassCastException 会中断整个设置加载，故各 LiveData 读取先经此判定：键不存在或类型不符
    // 一律走默认回退。入参只传布尔与期望类型名纯枚举化字符串，不触 Android，可单测。
    fun shouldFallbackForStoredType(keyPresent: Boolean, storedTypeName: String?, expectedTypeName: String): Boolean =
        !keyPresent || storedTypeName == null || storedTypeName != expectedTypeName

    fun storedTypeNameOf(value: Any?): String? = when (value) {
        is String -> "string"
        is Int -> "int"
        is Long -> "long"
        is Float -> "float"
        is Boolean -> "boolean"
        is Set<*> -> "stringSet"
        null -> "null"
        else -> "other"
    }

    // 第411批：外观设置行当前值摘要纯逻辑（无 Android 依赖，可单测）——
    // 主题色行在 Material3 开启时被 dependency 禁用、且色块预览取冻结初始值，与已存生效值可能不一致；
    // 此口径摘要只报已存生效值（经序数回退校验），不报冻结预览，避免预览与实际生效不一致误导。
    fun themeColorSummary411(storedOrdinalText: String?, colorCount: Int, material3Enabled: Boolean): String {
        // Material3 开启时主题色不生效（走默认 Material3 配色），摘要明示未生效而非报已存旧值
        if (material3Enabled) return "Material 3 界面下使用默认配色"
        val ordinal = restoreEnumOrdinal(storedOrdinalText, 0, colorCount.coerceAtLeast(1))
        return "当前颜色序号 " + ordinal
    }

    // 第411批：黑色夜间摘要生效态纯逻辑——夜间关闭时开关虽已禁用（第239批），摘要仍显启用文案与实际不一致；
    // 此口径关闭态摘要明示当前不生效，开启态沿用既有资源文案由调用方拼，本函数只做分支判定。
    fun blackNightEffective411(nightModeName: String?): Boolean = blackNightSwitchEnabled(nightModeName)

    // 第411批：摘要行省略门控复用既有 shouldEllipsizeSummary 口径（入口统一供外观行绑定调用，避免各行自判）。
    fun shouldEllipsize411(summaryText: String?): Boolean = shouldEllipsizeSummary(summaryText)

    // B433_AUTO_LOCK_SUMMARY433: pure logic for the vault auto lock setting row summary.
    // The row uses a custom SummaryProvider in SettingsPreferenceFragment so every tier shows the
    // same full sentence wording including the risk note for the never tier; the provider renders
    // this text verbatim and falls back to the entry label logic only for null. Invalid stored
    // values normalize to the 60s tier exactly like PasscodeInputRules.autoLockSummary420.
    fun autoLockSummary433(storedSecText: String?): String {
        val sec433 = storedSecText?.trim()?.toLongOrNull() ?: 60L
        val normalized433 = if (sec433 in listOf(60L, 300L, 900L, 0L)) sec433 else 60L
        return when (normalized433) {
            0L -> "从不自动上锁（保险箱将一直保持解锁，隐私风险自担）"
            60L -> "离开保险箱界面 1 分钟后自动上锁"
            300L -> "离开保险箱界面 5 分钟后自动上锁"
            900L -> "离开保险箱界面 15 分钟后自动上锁"
            else -> "离开保险箱界面 1 分钟后自动上锁"
        }
    }

    fun shouldEllipsize433(summaryText: String?): Boolean = shouldEllipsizeSummary(summaryText)

    // 第504批：设置行摘要与真实偏好同源纯逻辑（无 Android 依赖，可单测）。
    // (1) 主题色摘要：静态摘要仅说明用途、行内色块取冻结初始值，故摘要须报当前生效色名（序数经 restoreEnumOrdinal 回退校验），
    //     Material3 开启时与 411 既有口径一致明示默认配色；色名为空/空白回退序号避免空摘要。
    fun themeColorSummary504(storedOrdinalText: String?, colorCount: Int, material3Enabled: Boolean, colorName: String?): String {
        if (material3Enabled) return "Material 3 界面下使用默认配色"
        val ordinal504 = restoreEnumOrdinal(storedOrdinalText, 0, colorCount.coerceAtLeast(1))
        val name504 = colorName?.trim().orEmpty()
        return if (name504.isNotEmpty()) name504 else "当前颜色序号 " + ordinal504
    }

    // (2) 摘要与当前值同义重复谓词：静态摘要逐字含当前值标签时双显，应只留当前值（去摘要）；说明摘要不含时保留。
    fun shouldHideStaticSummary504(staticSummary: String?, currentEntryLabel: String?): Boolean =
        summaryDuplicatesEntryValues(staticSummary, listOf(currentEntryLabel.orEmpty()))

    // (3) 编码类当前值摘要：已存编码名经 charsetOrUtf8 规范化（空白/未知回退 UTF-8），行摘要报规范名与实际生效编码一致。
    fun charsetSummary504(storedCharsetName: String?): String = charsetOrUtf8(storedCharsetName).name()

    // (4) 整屏单行省略门控：设置行标题与摘要均须省略（411 起只走外观刷新与 onResume 两条触发路径，
    //     列表项重绑后长路径可绕过；504 在视图创建后对整屏子树统一走此门控）。
    // 第541批：设置行整句读屏纯逻辑——411/504 起标题与摘要单行省略，长路径/长摘要行视觉截断且 Preference 行无整句读屏；
    // 此口径按「标题，摘要」拼读屏（各自 trim，单侧空只回另一侧、双空回空串），视觉省略不变（与 525/540 省略行补整句同分工）。
    fun rowContentDescription541(title: String?, summary: String?): String {
        val t541 = title?.trim().orEmpty()
        val s541 = summary?.trim().orEmpty()
        return when {
            t541.isEmpty() && s541.isEmpty() -> ""
            t541.isEmpty() -> s541
            s541.isEmpty() -> t541
            else -> t541 + "，" + s541
        }
    }
    fun shouldEllipsizeRow504(text: String?): Boolean = shouldEllipsizeSummary(text)

    // 第584批：动态摘要行整句读屏纯逻辑——541 只在主设置屏遍历已显示行时给 title 与 summary 各自
    // 补单侧整值，多项动态摘要行（默认目录、存储、标准文件夹、书签、标准文件夹单行）绑定层只设单行省略、
    // 从未补 contentDescription，列表项重绑后长路径摘要读屏只剩可见尾；此口径与 541 同句式同 trim，
    // 仅供绑定层在设省略时同步设 summary 整值（标题由系统行承载不重复拼接），短值同样回整值：
    // 绑定层先经 shouldEllipsizeSummary 判非空才设省略、空值不设保原样。
    fun summaryRowContentDescription584(summary: String?): String = summary?.trim().orEmpty()

    // 第584批：禁用行状态读屏纯逻辑——主题色行依赖 M3 开关、黑色夜间行夜间关闭时均整行禁用，
    // 系统行禁用态仅靠变灰分辨，读屏聚焦只播标题摘要听不出当前不可用与原因（摘要已明示不生效但无状态词）；
    // 此口径在 541 整句后补当前不可用尾缀（主题色与黑色夜间两行共用同一尾缀由调用方资源传入，
    // 本函数只做拼接：整句空时只回尾缀、尾缀空时只回整句、负向不重复拼接由调用方保证入参非空互斥），
    // 启用态回整句原样不变。
    fun rowContentDescription584(title: String?, summary: String?, enabled: Boolean, disabledSuffix: String?): String {
        val base584 = rowContentDescription541(title, summary)
        if (enabled) return base584
        val suffix584 = disabledSuffix?.trim().orEmpty()
        return if (base584.isEmpty()) suffix584
        else if (suffix584.isEmpty()) base584
        else base584 + "，" + suffix584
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
