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

    // 第555批：分享结果计数同源纯逻辑——启动失败在 250 件批量下此前外层以全量 paths.size 回报，
    // 与实际尝试的截断后 100 项对不上，用户不知到底失败在已试项还是未试项；此口径实际尝试数由调用方
    // 传入（截断后件数），全量件数仅在截断提示中出现，两处不混报。失败行仍不带计数（固定句）不伪成功。
    fun attemptedShareCount(totalCount: Int): Int {
        val total555 = totalCount.coerceAtLeast(0)
        return if (shouldTruncateShare(total555)) MAX_SHARE_FILES else total555
    }

    // 第555批：截断提示与结果提示先后合并纯逻辑——截断后启动失败时两行 Toast 先后弹出，后一条会把
    // 「另有 N 个未分享」盖掉，用户只看到失败误以为全量已试；此口径二者皆非空时拼成一行（截断原因在前，
    // 结果在后，中间一个空格不断行），仅一项时原样该项，皆空回空。通配成功若与截断同至亦同行合并。
    fun shareFeedbackLine555(truncatedLine: String?, resultLine: String?): String {
        val truncated555 = truncatedLine.orEmpty().trim()
        val result555 = resultLine.orEmpty().trim()
        return when {
            truncated555.isEmpty() -> result555
            result555.isEmpty() -> truncated555
            else -> truncated555 + " " + result555
        }
    }

    fun shareResultLine(outcome: ShareOutcome, fileCount: Int): String = when (outcome) {
        ShareOutcome.SUCCESS -> "已打开分享（" + fileCount.coerceAtLeast(0) + " 个文件）"
        ShareOutcome.WILDCARD_SUCCESS -> "已打开分享（" + fileCount.coerceAtLeast(0) + " 个文件，含多种类型）"
        ShareOutcome.FAILED -> "分享失败，未找到可打开的应用"
    }

    // 第315批：批量分享上限纯逻辑。系统跨进程 Intent 事务上限约 1MiB，单个 content URI 串约 120 字符，
    // 一次塞入数千项必多半 TransactionTooLarge 且分享面板无从挑选；上限取 100 项（与常见分享面容器上限同量级），
    // 超限时由调用方截断为前 N 项并提示余下未分享数，不静默丢弃也不假报全量成功。单项与未超限逐值不变。
    const val MAX_SHARE_FILES: Int = 100

    fun shareTruncatedCount(totalCount: Int): Int =
        (totalCount.coerceAtLeast(0) - MAX_SHARE_FILES).coerceAtLeast(0)

    fun shouldTruncateShare(totalCount: Int): Boolean = totalCount > MAX_SHARE_FILES

    fun shareTruncatedLine(totalCount: Int): String =
        "文件过多，已先分享前 " + MAX_SHARE_FILES + " 个，另有 " + shareTruncatedCount(totalCount) + " 个未分享"

    fun shouldKeepSelection(outcome: ShareOutcome): Boolean = outcome == ShareOutcome.FAILED


    // 第292批：分享标题截断与特殊字符纯逻辑。chooser 标题取首文件名为宜：单文件直接用文件名，
    // 多文件用首文件名加等 N 个文件，避免长路径或多文件全名挤压系统分享面板标题行；
    // 文件名含换行或控制字符时折为单行空格（标题不跨行），其余原样。长度沿用全应用 24 字截断口径
    // （ImageViewerRules.TITLE_MAX_LENGTH），超长保留前 23 字加省略号共 24 字，不引入第二套上限。
    const val SHARE_TITLE_MAX_CHARS: Int = 24
    fun shareTitle(firstName: String?, totalCount: Int): String {
        var base = firstName.orEmpty().map { ch ->
            val code = ch.code
            if (code < 32 || code == 127) ' ' else ch
        }.joinToString("")
        base = base.trim()
        val count = totalCount.coerceAtLeast(0)
        val full = if (count > 1) base + " 等" + count + " 个文件" else base
        // 第443批：多文件标题此前整串尾截（第344批仅单文件保扩展）丢首文件扩展名，接收方在多文件面板分不清首项类型；
        // 此口径多文件时先按「等N个文件」后缀预算截首名（预算至少六字才保扩展，短扩展名行同第344批单文件分支），
        // 无扩展名或过长扩展名或预算不足回退整串尾截；短名整串不超上限逐值不变。
        if (count > 1 && full.length > SHARE_TITLE_MAX_CHARS) {
            val suffix443 = " 等" + count + " 个文件"
            val budget443 = SHARE_TITLE_MAX_CHARS - suffix443.length
            if (budget443 >= 6 && base.length > budget443) {
                val dot443 = base.lastIndexOf('.')
                if (dot443 > 0) {
                    val ext443 = base.substring(dot443)
                    if (ext443.length <= 8 && ext443.length < budget443) {
                        val stemBudget443 = budget443 - ext443.length
                        return base.take(stemBudget443 - 1) + "…" + ext443 + suffix443
                    }
                }
            }
        }
        // 第344批：单文件分享标题超 24 字时此前尾截会丢扩展名、接收方难分辨类型；此口径短扩展名恒保留在尾部（名干截尾加省略号），
        // 无扩展名、隐藏名开头点与过长扩展名回退既有尾截，多文件标题口径不变
        if (count <= 1 && full.length > SHARE_TITLE_MAX_CHARS) {
            val dot = base.lastIndexOf('.')
            if (dot > 0) {
                val ext = base.substring(dot)
                if (ext.length <= 8 && ext.length < SHARE_TITLE_MAX_CHARS) {
                    val stemBudget = SHARE_TITLE_MAX_CHARS - ext.length
                    return base.take(stemBudget - 1) + "…" + ext
                }
            }
        }
        return shareTitleEllipsized(full)
    }

    // 第404批：系��选择器标题纯逻辑——打开方式与按类型打开此前均以空标题起选择器（仅显示系统默认打开方式字样），
    // 用户在选择器里看不到目标文件名，与分享标题（第292批取首文件名经 shareTitle 截断）口径不一致。
    // 本口径有文件名时走 shareTitle 单文件截断（保扩展名第344批），无名（空、空白、纯控制字符）回退系统默认文案「打开方式」共四字，不伪造文件名。
    fun chooserTitle404(firstName: String?, totalCount: Int): String {
        val title = shareTitle(firstName, totalCount)
        return title.ifEmpty { "打开方式" }
    }

    // 第554批：打开方式弹窗标题完整读屏纯逻辑——可见标题经 displaySourceName 二十八字截断保扩展（第252批），
    // 读屏只读到截断名分不清同名文件；此口径标题 TextView 的 contentDescription 用未截断原文件名拼
    // 「将“X”打开为」整句（可见文案与截断口径不变），空名回退可见「打开方式」不伪造。
    fun openAsTitleContentDescription554(fullName: String?): String {
        val name554 = fullName.orEmpty().map { ch ->
            val code554 = ch.code
            if (code554 < 32 || code554 == 127) ' ' else ch
        }.joinToString("").trim()
        return if (name554.isEmpty()) "打开方式" else "将“" + name554 + "”打开为"
    }

    // 第554批：打开方式六项与目标文件真实类型匹配纯逻辑——六项固定（文本/图片/音频/视频/文件夹/其他），
    // 此前皆同文无当前类型指示，用户无从知此文件系统认作哪类、哪项为常见打开。调用方先以 guessFromPath
    // 推断真实 MIME（目录走 isDirectory 直判），本口径把真实 MIME 折到六项之一：text/ 前缀归文本、
    // image/ 归图片、audio/ 归音频、video/ 归视频、目录 MIME 归文件夹，其余（含通配 *、application/*、
    // 未知/空入参）归其他；MimeType 折算在调用方完成，本函数只认已归一小写 MIME 串，不读 Android 类。
    fun openAsCurrentIndex554(mimeValue: String?, isDirectory: Boolean): Int {
        if (isDirectory) return 4
        val value554 = mimeValue.orEmpty().trim().lowercase(Locale.ROOT)
        return when {
            value554 == "vnd.android.document/directory" -> 4
            value554.startsWith("text/") -> 0
            value554.startsWith("image/") -> 1
            value554.startsWith("audio/") -> 2
            value554.startsWith("video/") -> 3
            else -> 5
        }
    }

    // 第554批：六项行文案纯逻辑——仅当前真实类型那一行尾加「（当前类型）」标记，其余原样。
    fun openAsItemLabel554(baseLabel: String?, index: Int, currentIndex: Int): String {
        val base554 = baseLabel.orEmpty()
        return if (index == currentIndex && base554.isNotEmpty()) base554 + "（当前类型）" else base554
    }

    /** 标题单行截断（纯）：不超上限原样，超长保留前 23 字加省略号共 24 字；空返空不伪造标题。 */
    fun shareTitleEllipsized(title: String?): String {
        val text = title.orEmpty()
        if (text.length <= SHARE_TITLE_MAX_CHARS) return text
        return text.take(SHARE_TITLE_MAX_CHARS - 1) + "…"
    }

}
