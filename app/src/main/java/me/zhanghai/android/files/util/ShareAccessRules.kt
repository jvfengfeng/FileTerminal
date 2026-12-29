package me.zhanghai.android.files.util

import java.util.Locale

/** 第148批：分享/外部打开授权面纯逻辑（URI 读授权与多文件分享完整性）。
 *  分享 Intent 由 ShareCompat 提升 ClipData 后系统只授读权限、写权限不随分享传播，
 *  故分享路径保持仅读；打开方式/编辑路径另以只读参数控制是否附加写权限（见 IntentExtensions）。
 *  多文件分享中 intentType 对混合类型集合收敛为星号/星号（MimeTypeConversionExtensions 既有口径），
 *  本处只判定「类型已收敛」这一可观测信号供提示文案复用，不改变系统选择器匹配口径。纯逻辑无 Android 依赖。 */
object ShareAccessRules {

    /** 外部打开是否应附加写 URI 权限：仅编辑意图（ACTION_EDIT）需要写，查看/打开方式一律只读。
     *  原查看路径无条件附加 WRITE：第三方查看器可经 Provider 写回原文件（越权面）；收紧后查看仅读、编辑另行带写。 */
    fun shouldGrantWrite(actionIsEdit: Boolean): Boolean = actionIsEdit

    /** 多文件分享类型是否已收敛为星号/星号通配（集合内类型跨大类时）。
     *  收敛时系统选择器按通配匹配全部应用，接收方可能无法按类型过滤——调用方据此提示「含多种类型」
     *  而非逐个失败误报；单一类型强类型时返回 false。入参为已归一的意图 MIME 串（见 MimeType.intentType）。 */
    fun isWildcardMimeType(intentMimeType: String): Boolean =
        intentMimeType.lowercase(Locale.ROOT).trim() == "*/*"

    // 拾取回传是否应授写权限（第178批纯判定）：调用方声明只读时仅授读；非只读的拾取才授写。
    // 该判定与 shouldGrantWrite 的查看授写口径同源（均为仅在明确需要时授写），供界面拾取回传复用。
    fun shouldGrantWriteOnPick(readOnlyPick: Boolean): Boolean = !readOnlyPick

    // 拾取回传是否应授持久化权限（第178批纯判定）：持久化仅与写权限同行（可写拾取才可持久保存授权），
    // 只读拾取不授持久化，避免调用方拿只读授权长期持有回写面。
    fun shouldGrantPersistableOnPick(readOnlyPick: Boolean): Boolean = !readOnlyPick

    // 拾取回传是否应授前缀权限（第178批纯判定）：前缀授权把目录下全部子项一并授予，仅目录拾取需要；
    // 文件拾取不授前缀，避免单文件授权外溢为整目录可读。
    fun shouldGrantPrefixOnPick(pickDirectory: Boolean): Boolean = pickDirectory

    // 第219批：多文件分享结果判定（纯逻辑）。选择器启动成功为真成功；未找到应用为全失败，调用方保留选择集并提示。
    enum class ShareOutcome { SUCCESS, WILDCARD_SUCCESS, FAILED }

    fun outcomeOf(started: Boolean, intentMimeType: String): ShareOutcome = when {
        !started -> ShareOutcome.FAILED
        isWildcardMimeType(intentMimeType) -> ShareOutcome.WILDCARD_SUCCESS
        else -> ShareOutcome.SUCCESS
    }

    fun shareResultLine(outcome: ShareOutcome, fileCount: Int): String = when (outcome) {
        ShareOutcome.SUCCESS -> "已打开分享（" + fileCount.coerceAtLeast(0) + " 个文件）"
        ShareOutcome.WILDCARD_SUCCESS -> "已打开分享（" + fileCount.coerceAtLeast(0) + " 个文件，含多种类型）"
        ShareOutcome.FAILED -> "分享失败，未找到可打开的应用"
    }

    fun shouldKeepSelection(outcome: ShareOutcome): Boolean = outcome == ShareOutcome.FAILED
}
