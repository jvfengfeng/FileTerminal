package me.zhanghai.android.files.util

/**
 * 文件名边界纯逻辑（第 93 批）：Linux/ext4 单文件名上限 255 字节（UTF-8 计）。
 * 超长名当前对话框放行后到 rename 才抛 ENAMETOOLONG 无明确提示；此处仅供对话框提前拦截，
 * 不改变既有特殊字符校验（slash/NUL）与重名校验口径。无 Android 依赖，便于单测。
 */
object FileNameRules {

    /** ext4 上限：单个文件名最多 255 字节。 */
    const val MAX_NAME_BYTES: Int = 255

    /** 名称 UTF-8 字节数（手工核算测试基准；空串为 0）。 */
    fun utf8ByteCount(name: String): Int = name.toByteArray(Charsets.UTF_8).size

    /** 第 109 批：保留名 "."/".."（经 trim 后）不合法；其余（首尾空格已由对话框 trim）按既有口径放行。
     *  第314批：尾随点号一并判保留处理（"."、".."、"a."、"a.."）：Windows 存储与部分挂载把尾点当扩展分隔
     *  剥掉后会与无点名撞名，本地对话框此前单点及以上均放行；此处在单名校验层一并拒绝，判定仍只看整名。 */
    fun isReservedName(name: String): Boolean = name == "." || name == ".." || name.endsWith('.')

    // 第314批：仅大小写变化的改名（a.txt 与 A.TXT 同文件系统视为同名）：本地对话框此前按此口径拦截，
    // 但保险箱单改与各批量重命名原按精确相等判重，大小写变体在不敏感卷上可绕过到存储层才失败；
    // 本组纯判定统一供各链路标记为冲突或视为未改动，两端取舍由调用方选（见各调用点）。
    fun isOnlyCaseChange(oldName: String, newName: String): Boolean =
        oldName != newName && oldName.lowercase(java.util.Locale.ROOT) == newName.lowercase(java.util.Locale.ROOT)

    /** 名称在忽略大小写下与任一已存名冲突：本地单名已存校验口径收口于此（不敏感卷判定）。 */
    fun hasCaseInsensitiveNameConflict(name: String, existingNames: Collection<String>): Boolean {
        val needle = name.lowercase(java.util.Locale.ROOT)
        return existingNames.any { it.lowercase(java.util.Locale.ROOT) == needle }
    }

    /** 合法单文件名：非空、非保留名、无 NUL、无 '/'。控制字符（除 NUL）与既有 asFileNameOrNull 口径一致放行，
     *  仅路径分隔与保留名在此拦截，避免误杀编辑器等合法控制字符名。 */
    // 第220批：反斜杠与斜杠同为路径分隔拦截（与保险箱及本地批量重命名口径一致，原本地单名校验只拦斜杠、反斜杠名直达 Job）；全角空格归一为半角后判定，纯全角空格归一为空不再当非空名放行
    fun isValidSingleName(name: String): Boolean {
        val unified = name.replace('\u3000', ' ')
        return unified.isNotEmpty() && unified.trim() != "" && !isReservedName(unified) && !unified.contains('\u0000') && !unified.contains('/') && !unified.contains('\\')
    }

    // 第220批：超长名按 UTF-8 字节截断（纯逻辑）。原粘贴归一按字符截 255，三字节字符 255 字 = 765 字节仍超 ext4 上限到 Job 才失败；按字节截断且不切断多字节字符，保留扩展名口径不变（纯截尾）。
    fun truncateToMaxBytes(name: String, maxBytes: Int = MAX_NAME_BYTES): String {
        val limit = maxBytes.coerceAtLeast(0)
        if (utf8ByteCount(name) <= limit) return name
        val sb = StringBuilder()
        var used = 0
        for (ch in name) {
            val b = ch.toString().toByteArray(Charsets.UTF_8).size
            if (used + b > limit) break
            sb.append(ch)
            used += b
        }
        return sb.toString()
    }

    /** 是否在 255 字节内。空名不在此处判（对话框空名另有提示），本判定空名返回 false 与整体校验一致。 */
    fun isWithinMaxBytes(name: String): Boolean = name.isNotEmpty() && utf8ByteCount(name) <= MAX_NAME_BYTES

    /** 是否过长（>255 字节）。超长纯由字节数判定，与字符个数无关（中英混排以字节为准）。 */
    fun isTooLong(name: String): Boolean = utf8ByteCount(name) > MAX_NAME_BYTES

    // 第405批：新建弹窗名称问题分类（纯逻辑）——此前本地链把非法名与控制字符同归无效文件名一词，
    // 用户分不清要删斜杠还是删不可见字符；压缩弹窗又绕过整段本地校验只判空。
    // 本分类供本地与压缩弹窗分词提示、保险箱弹窗内联提示共用，判定顺序与既有链路一致：
    // 空、控制字符、分隔符与保留名、过长；重名判定仍由调用方既有 exists 链负责，不在此重复。
    enum class NameProblem405 { EMPTY, CONTROL_CHAR, SEPARATOR_OR_RESERVED, TOO_LONG }

    fun problem405(name: String): NameProblem405? {
        if (name.isBlank()) return NameProblem405.EMPTY
        if (FileNameConflict.hasControlChar(name)) return NameProblem405.CONTROL_CHAR
        if (!isValidSingleName(name)) return NameProblem405.SEPARATOR_OR_RESERVED
        if (isTooLong(name)) return NameProblem405.TOO_LONG
        return null
    }

    // 第405批：归档与压缩弹窗的扩展名后缀提示（纯逻辑）——输入框只填主名、后缀静默追加，
    // 用户看不到最终文件名才发现多了点zip。此处供 TextInputLayout 后缀位显示最终后缀，与落盘拼接共源。
    fun archiveSuffix405(extension: String): String {
        val ext = extension.trim().trimStart('.')
        return if (ext.isEmpty()) "" else ".$ext"
    }

    // 第405批：主名拼接后缀（纯逻辑）——空主名保持空串，使对话框空名拦截在拼接后仍生效；
    // 此前空主名拼成纯点zip会绕过判空直接落盘。非空时按既有口径末尾拼后缀（调用方已去重时自行跳过）。
    fun withArchiveSuffix405(base: String, extension: String): String {
        if (base.isEmpty()) return base
        val suffix = archiveSuffix405(extension)
        return if (suffix.isEmpty()) base else base + suffix
    }

    // 第409批：归档弹窗手动带入已知归档后缀时先剥离再拼接目标后缀（纯逻辑）——此前用户输入主名自带点zip
    // 再选 zip 类型会叠成点zip点zip，与压缩弹窗去重口径不一致；切换类型时旧后缀残留同理一并剥离。
    // 仅剥离末尾已知归档后缀且剥离后非空，普通扩展名如点jpg与点tar不在已知表内保持原样按既有口径拼接。
    private val knownArchiveSuffixes409 = listOf(".tar.xz", ".tar.gz", ".tgz", ".zip", ".7z", ".xz", ".gz")

    fun stripKnownArchiveSuffix409(base: String): String {
        val lower = base.lowercase(java.util.Locale.ROOT)
        for (suffix in knownArchiveSuffixes409) {
            if (lower.endsWith(suffix) && base.length > suffix.length) return base.dropLast(suffix.length)
        }
        return base
    }

    fun withArchiveSuffix409(base: String, extension: String): String {
        if (base.isEmpty()) return base
        val stripped = stripKnownArchiveSuffix409(base)
        val suffix = archiveSuffix405(extension)
        return if (suffix.isEmpty()) stripped else stripped + suffix
    }

    // 第409批：加密密码与确认密码一致判定（纯逻辑）——两者逐字相等才算一致（含皆空走不加密）；
    // 仅密码非空而确认空或不同、或仅确认非空皆判不一致，调用方在确认框就地提示且不提交。
    fun archivePasswordMismatch409(password: String, confirm: String?): Boolean =
        password != (confirm ?: "")

    // 第441批：归档与压缩弹窗后缀位有效后缀纯逻辑——目标后缀位原恒显目标扩展名，但用户已带已知归档后缀时
    // 实际名经 409 剥离后拼目标后缀（结果与冻结口径仍为目标后缀），此前后缀位文案与输入文本叠看像双后缀重复；
    // 此口径按实际落盘名（剥离已知后缀加目标后缀，空主名保持空）求后缀段：已知后缀输入恒回目标后缀、
    // 普通名回目标后缀、纯后缀整体输入（落盘保持原样）回原输入后缀段，与 409 拼接共源不改结果判定。
    fun effectiveArchiveSuffix441(typedName: String?, targetExtension: String?): String {
        val typed441 = typedName.orEmpty()
        val final441 = withArchiveSuffix409(typed441, targetExtension.orEmpty())
        if (final441.isEmpty()) return ""
        val stripped441 = stripKnownArchiveSuffix409(typed441)
        if (stripped441.isNotEmpty() && final441.startsWith(stripped441)) return final441.substring(stripped441.length)
        return archiveSuffix405(targetExtension.orEmpty())
    }

    // 第441批：重命名弹窗扩展名后缀提示纯逻辑——输入框初值含完整扩展名且选区仅主名，扩展名段无明示锚点，
    // 用户改扩展名时分辨不清哪段是后缀；此口径按 FileName.extensions 共源取后缀段（双后缀如 tar.gz 一并算），
    // 无点或空扩展回空串（隐藏文件首点后段按既有 extensions 口径整段为扩展）。
    fun nameExtensionSuffix441(fileName: String?): String {
        val trimmed441 = fileName?.trim().orEmpty()
        if (trimmed441.isEmpty()) return ""
        val extension441 = FileName(trimmed441).extensions
        return if (extension441.isEmpty()) "" else ".$extension441"
    }

    // 第514批：固定 zip 弹窗后缀位有效后缀——与 441 同源委托 effectiveArchiveSuffix441(typed, "zip")，
    // 未带已知后缀回 ".zip"、已带 ".zip" 也回".zip"（落盘经 name 去重仍单后缀），空回空串走既有校验；
    // 此前固定 zip 弹窗仅在创建时恒赋 ".zip" 且无文本监听，手输后缀叠看双后缀、删空后后缀位仍悬空。
    fun fixedZipEffectiveSuffix514(typedName: String?): String =
        effectiveArchiveSuffix441(typedName, "zip")
    // 第592批：命名弹窗助手行与确认钮读屏纯逻辑——助手行显当前不可提交原因（空/非法/冲突/未改名），可提交或无问题回空串走既有扩展名提示面；
    // 此前新建文件夹无任何助手行、确认钮禁用时无原因回馈，键盘与读屏用户不知为何不可点。此口径与 nameDialogCanSubmit529 同源判定，仅映射文案档位，不改校验与提交。
    fun nameDialogHelperText592(typedName: String?, initialName: String? = null, hasConflict: Boolean = false): String = when {
        typedName.isNullOrBlank() -> "名称不能为空"
        hasConflict -> "已存在同名文件"
        initialName != null && ClipboardPasteRules.toSingleLineName(typedName.orEmpty()) == ClipboardPasteRules.toSingleLineName(initialName) -> "与原名相同"
        problem405(ClipboardPasteRules.toSingleLineName(typedName.orEmpty())) == NameProblem405.CONTROL_CHAR -> "名称包含不可见的控制字符"
        problem405(ClipboardPasteRules.toSingleLineName(typedName.orEmpty())) == NameProblem405.SEPARATOR_OR_RESERVED -> "名称无效"
        problem405(ClipboardPasteRules.toSingleLineName(typedName.orEmpty())) == NameProblem405.TOO_LONG -> "名称过长（最长 255 字节）"
        else -> ""
    }
    // 第529批：重命名/新建弹窗确认门纯逻辑——正按钮此前恒可点，空名/未改名/冲突名全靠点击后才报错关不关两说，
    // 与组弹窗零勾选假报分叉；此口径与对话框既有校验逐字同源（归一后名称判 problem405 分词加冲突回调结论，
    // 未改名与新建空名同判），冲突来自调用方既有 hasFileWithNameExcluding 链结论，本函数不查存储不改判定口径。
    fun nameDialogCanSubmit529(typedName: String?, initialName: String? = null, hasConflict: Boolean = false): Boolean {
        val normalized529 = ClipboardPasteRules.toSingleLineName(typedName.orEmpty())
        if (problem405(normalized529) != null) return false
        if (hasConflict) return false
        if (initialName != null && normalized529 == ClipboardPasteRules.toSingleLineName(initialName)) return false
        return true
    }
    // 第529批：重命名弹窗原名行纯逻辑——标题只显「重命名」三字，长原名在输入框首尾截断后看不到完整原名，改前无核对锚点；
    //，此口径仅供弹窗说明行展示完整原名（不截断、单行省略由调用方接线），与输入框回填值同源不改回填与选区。
    fun originalNameLine529(originalName: String?): String = originalName.orEmpty().trim()
    // 第405批：保险箱名称内联错误文案（纯逻辑，与 problem405 共源）——保险箱弹窗此前只判非空，
    // 非法名须提交后靠后端回滚加笼统失败提示才知晓；此处在输入时即分词提示，后端校验仍为最终闸口。
    fun vaultNameError405(name: String): String? = when (problem405(name)) {
        NameProblem405.EMPTY -> "名称不能为空"
        NameProblem405.CONTROL_CHAR -> "名称包含不可见的控制字符"
        NameProblem405.SEPARATOR_OR_RESERVED -> "名称无效：不能包含斜杠或以点号结尾"
        NameProblem405.TOO_LONG -> "名称过长（最长 255 字节）"
        null -> null
    }
}
