package me.zhanghai.android.files.provider.archive

import java.io.IOException
import java.util.Locale

/** 第149批：归档浏览边界纯逻辑（条目上限与条目名归一判定的无依赖部分）。
 *  说明：本对象只承载与具体归档实现无关的纯判定，归档读取侧（ArchiveReader）据此
 *  在建索引前拦截条目数超限；条目名归一（点实名段折叠、防穿越根目录校验）在
 *  ArchiveReader 内对已解析路径完成，本对象提供段级判定口径供单测手工复算对账，
 *  不改变正常条目（单点段忽略、父引用段回退一层）的既有展示口径。 */
object ArchiveLimits {

    /** 归档条目总数上限：超过即停止建索引并抛明确错误，避免条目数爆炸时
     *  内存索引与目录树无限增长（既有 zip 含图判定等路径另有各自上限，本限只管浏览索引）。 */
    const val MAX_ENTRY_COUNT: Int = 50000

    /** 条目数是否超限：计数已达上限且再增一条即超限（等于上限本身不超限）。
     *  入参为已接受条目计数，调用方在每接受一条新条目后以新计数复判。 */
    fun exceedsEntryLimit(acceptedCount: Int): Boolean = acceptedCount > MAX_ENTRY_COUNT

    /** 单个条目名段是否为父引用段（两点段）：归一化时应回退上层目录；
     *  在归一后若父引用使路径逃出归档根目录（根无上层可回退），该条目按穿越处理丢弃。 */
    fun isParentRefSegment(segment: String): Boolean = segment == ".."

    /** 条目名是否为纯父引用链（归一后落到归档根的条目）：例如两个父引用段直接以根为基底，
     *  归一后无剩余名段即落根，非目录条目与目录条目均丢弃（既有 ArchiveReader 口径：
     *  不允许路径只因归一而成为根目录）。入参为归一后的剩余名段数。 */
    fun isRootAfterNormalize(remainingNameCount: Int): Boolean = remainingNameCount == 0

    /** 归一后路径是否仍在归档根之下（纯段判定）：剩余段自根起逐段入栈，
     *  父引用段回退栈顶且栈空时即逃出根之下，返回 false；单点段忽略。
     *  ArchiveReader 以已解析 Path 的归一结果为准，本判定仅为段级口径对账与单测复算。 */
    fun staysUnderRoot(segments: List<String>): Boolean {
        var depth = 0
        for (segment in segments) {
            when {
                segment.isEmpty() || segment == "." -> Unit
                isParentRefSegment(segment) -> {
                    if (depth == 0) return false
                    depth--
                }
                else -> depth++
            }
        }
        return true
    }

    // 第212批：原始条目名（分隔符统一后分段）是否在归档根之下：父引用逃出根即穿越，浏览侧丢弃该条目；
    // 绝对条目名以空段开头按单点段忽略后判定，与既有归一口径一致（例：根加穿越加文件返回假）。
    fun entryNameStaysUnderRoot(rawName: String): Boolean =
        staysUnderRoot(rawName.replace('\\', '/').split('/'))

    // 第243批：归档浏览条目展示纯逻辑。条目名只显示末段（归档内相对路径全量在行内截断不可读）；
    // 加密条目在描述行追加标记字使与普通条目可分（此前仅小锁图标一角，加密与否仅靠图标分辨）；
    // 文件条目描述为时间加大小、目录条目为子项计数口径由调用方传入已算计数，本对象只定文案拼接。
    fun displayEntryName(entryName: String?): String {
        val raw = entryName.orEmpty().replace('\\', '/').trimEnd('/')
        if (raw.isEmpty()) return ""
        val last = raw.substringAfterLast('/')
        return last.ifEmpty { raw }
    }

    /** 条目名手动截断（行内单行）：超上限时以省略号开头截断并保留短扩展名，与编辑器标题口径同源。 */
    fun truncateEntryName(displayName: String?, maxChars: Int): String {
        val name = displayName?.trim().orEmpty()
        val cap = maxChars.coerceAtLeast(6)
        if (name.length <= cap) return name
        val dotIndex = name.lastIndexOf('.')
        val extLength = if (dotIndex > 0) name.length - dotIndex else 0
        val keepExt = if (extLength in 1..9) extLength else 0
        val headBudget = cap - 1 - keepExt
        val head = if (headBudget > 0) name.substring(0, headBudget) else ""
        val ext = if (keepExt > 0) name.substring(name.length - keepExt) else ""
        val cut = '\u2026' + head + ext
        return if (cut.length > cap) (name.substring(0, cap - 1) + '\u2026') else cut
    }

    // 第338批：归档列表行展示名纯逻辑——末段名再走既有单行截断，长条目名在固定高两行行内省略号开头保短扩展名，不再以整名撑开与副行重叠；短名与目录尾段口径不变。
    const val LIST_ENTRY_NAME_MAX_CHARS: Int = 48

    fun displayListEntryName338(entryName: String?): String =
        truncateEntryName(displayEntryName(entryName), LIST_ENTRY_NAME_MAX_CHARS)

    /** 描述行尾加密标记文本：加密条目返回标记字（含既有锁形图标并行），普通条目为空串。 */
    fun encryptedSuffix(isEncrypted: Boolean): String = if (isEncrypted) " · 加密" else ""

    // 第391批：归档目录条目描述纯逻辑——目录行原直接置空，加密目录与普通空目录描述同为空串、仅靠右下角小锁图标分辨，与加密文件行已有文字标记同类分工不一致。
    // 此口径仅加密目录返回加密标记（复用加密二字、深浅色走既有副行次要色不另定义色值），普通目录与非归档目录回空串保持既有自动隐藏口径；文件行仍走文件描述口径不经此函数。
    fun directoryDescription391(isEncrypted: Boolean): String = if (isEncrypted) "加密" else ""

    // 第391批：列表徽章无障碍描述纯逻辑——锁形与断链与符号链接三徽章此前仅靠小图分辨，屏幕阅读器读不出（文件行加密已有文字标记、目录行本批补文字后读屏可读行文）。
    // 损坏符号链接优先于可用符号链接（与图标选图顺序同源）、加密次之；皆非回空串使无徽章行不报误导状态，徽章图标选图口径不变。
    fun badgeStateDescription391(isDirectory: Boolean, isSymbolicLinkBroken: Boolean, isSymbolicLink: Boolean, isEncrypted: Boolean): String {
        val base391 = when {
            isSymbolicLinkBroken -> "损坏的符号链接"
            isSymbolicLink -> "符号链接"
            isEncrypted -> if (isDirectory) "加密目录" else "加密文件"
            else -> ""
        }
        return base391
    }

    /** 文件条目描述拼接纯逻辑：时间与大小以既有分隔符连接，加密时追加标记；两者皆空时为空串。 */
    fun fileDescription(lastModifiedText: String?, sizeText: String?, separator: String, isEncrypted: Boolean): String {
        val parts = listOfNotNull(
            lastModifiedText?.trim()?.ifEmpty { null },
            sizeText?.trim()?.ifEmpty { null }
        )
        val base = parts.joinToString(separator)
        return if (isEncrypted) {
            if (base.isEmpty()) "加密" else base + encryptedSuffix(true)
        } else base
    }

    /** 超限错误文案中的上限展示（Locale.ROOT 固定格式，防区域设置改数字分隔）。 */
    fun limitDescription(): String = String.format(Locale.ROOT, "条目数上限 %d", MAX_ENTRY_COUNT)

    // B428_ENTRY_COUNT_LINE
    fun entryCountLine428(entryCount: Int): String {
        val safe428 = entryCount.coerceAtLeast(0)
        return if (safe428 == 0) "空压缩包" else "共 " + safe428 + " 项"
    }

    // B428_ENTRY_SIZE_LINE
    fun entrySizeLine428(totalBytes: Long, sizeText: String?): String {
        val safeBytes428 = totalBytes.coerceAtLeast(0L)
        if (safeBytes428 <= 0L) return ""
        val text428 = sizeText?.trim().orEmpty()
        return if (text428.isEmpty()) "" else "大小 " + text428
    }

    // B428_ENTRY_KIND_MARK
    fun entryKindMark428(isDirectory: Boolean): String = if (isDirectory) "文件夹" else "文件"
    // 第511批：归档密码弹窗正文文件名截断纯逻辑——正文此前全量拼入归档文件名（getMessage 直传 fileName），
    // 长名使弹窗正文多行折行撑高密码输入区且与标题「需要密码」争高分辨不清。此口径经既有二十八字截断
    // 保短扩展名展示（与冲突弹窗标题同 displaySourceName 口径），短名与恰界原样，空名回空串；完整名在
    // 归档文件行与面包屑可查。纯逻辑供单测与弹窗同源。
    fun passwordDialogFileName511(fileName: String?): String =
        me.zhanghai.android.files.filejob.FileJobNotificationRules.displaySourceName(fileName)

    // 第511批：归档密码输入框提示文案纯逻辑——输入框此前布局无 hint（仅靠正文「受密码保护」一句），
    // 用户初见空框不知要输密码。此口径弹窗据此把「密码」短标签写为输入框 hint（与创建归档弹窗密码框
    // 的 hint 同类分工），正文句不变；标签是否为空由调用方非空资源保证，此函数只定归一口径供单测锁定。
    fun passwordInputHint511(label: String?): String = label?.trim().orEmpty()

    // 第583批：归档行名读屏纯逻辑——非搜索行此前 nameText.contentDescription 恒置空，归档长名经
    // displayListEntryName338 硬截为四十八字省略形后读屏只剩可见尾（五四二批整句口径仅搜索行走，
    // 普通归档浏览无此覆盖）；归档目录行副行普通态为空串，文件夹种类读屏不可达（加密目录已有加密标记、
    // 本口径只补种类不改副行视觉）。此口径仅归档路径调用方生效：截断时补完整名（末段原值）并接基础副行段，
    // 目录时补文件夹种类，短文件行回空串保持既有框内文本朗读，非归档回空串不变。空名回空串。
    fun archiveRowNameContentDescription583(fullName: String?, displayedName: String?, isArchivePath: Boolean, isDirectory: Boolean, baseDescription: String?): String {
        if (!isArchivePath) return ""
        val full583 = fullName?.trim().orEmpty()
        if (full583.isEmpty()) return ""
        val shown583 = displayedName?.trim().orEmpty()
        val truncated583 = shown583.isNotEmpty() && shown583 != full583
        if (!truncated583 && !isDirectory) return ""
        val parts583 = ArrayList<String>()
        parts583.add(full583)
        if (isDirectory) parts583.add(entryKindMark428(true))
        val base583 = baseDescription?.trim().orEmpty()
        if (base583.isNotEmpty()) parts583.add(base583)
        return parts583.joinToString("，")
    }
}

/** 超限异常：归档条目数超过浏览索引上限时抛出，经文件列表 Failure 走既有错误反馈链明确提示。 */
class ArchiveEntryLimitException(message: String) : IOException(message)
