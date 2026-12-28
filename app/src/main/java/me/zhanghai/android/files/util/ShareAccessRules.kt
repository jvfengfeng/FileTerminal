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
}
