package me.zhanghai.android.files.viewer.text

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * 文本编辑器编码识别纯逻辑（第 151 批）：本地阅读器 decodeText 的同口径子集，
 * 供编辑器打开时定初始编码并按所选编码回写，避免 GBK 文件被当作 UTF-8 替换字符解码后
 * 再以 UTF-8 静默改编码保存。仅依赖 java.nio/java.charset，可单测。
 * 顺序：BOM（UTF-8/UTF-16LE/UTF-16BE）-> 纯 ASCII 的无 BOM UTF-16 先行拦截
 * （其 NUL 字节能通过严格 UTF-8）-> 严格 UTF-8 -> 汉字 UTF-16 端序兜底 -> GBK。
 */
object TextEncodingRules {

    const val UTF8_NAME: String = "UTF-8"
    const val UTF16LE_NAME: String = "UTF-16LE"
    const val UTF16BE_NAME: String = "UTF-16BE"
    const val GBK_NAME: String = "GBK"

    // 第225批：保存回写编码名须与菜单项标题同口径。Charset.forName 的规范名各实现大体一致，
    // 但个别别名（如 cp932 的规范名）与打开识别名可能不一致；菜单勾选按规范名查找，
    // 故保存侧统一经 canonicalCharsetName 归一（规范名），避免勾选找不到而崩溃或错勾。
    fun canonicalCharsetName(charsetName: String): String = charsetOrDefault(charsetName).name()

    // 第225批：大文件拒绝打开的提示文案（纯逻辑）。原仅以英文 IOException 上屏，
    // 用户看不懂且不知上限；统一给出中文含上限数值，与既有 1 MiB 门槛同口径（不截断打开，仍拒绝）。
    fun tooLargeMessage(sizeBytes: Long, maxBytes: Long): String =
        "文件过大（" + sizeBytes + " 字节），超过编辑上限 " + maxBytes + " 字节，无法打开编辑"

    // 第241批：顶栏标题手动截断纯逻辑（MaterialToolbar 无省略属性）。
    // updateTitle 原以完整文件名（含未改星号维度）设标题，长名折行挤压右侧保存按钮；
    // 此口径在超上限时保留后缀（扩展名优先）并以省略号开头截断，短名原样；上限与标题区可视宽同量级。
    fun displayTitle(fileName: String?, changed: Boolean): String {
        val name = fileName?.trim().orEmpty()
        val prefix = if (changed) "*" else ""
        if (name.isEmpty()) return prefix
        val maxChars = 28
        if (prefix.length + name.length <= maxChars) return prefix + name
        val dotIndex = name.lastIndexOf('.')
        val extLength = if (dotIndex > 0) name.length - dotIndex else 0
        val keepExt = if (extLength in 1..9) extLength else 0
        val headBudget = maxChars - prefix.length - 1 - keepExt
        if (headBudget <= 0) {
            val squeezed = (prefix + name).substring(0, maxChars - 1)
            return squeezed + '…'
        }
        val head = name.substring(0, headBudget)
        val ext = if (keepExt > 0) name.substring(name.length - keepExt) else ""
        return prefix + '…' + head + ext
    }

    // 第241批：工具栏副标题编码行纯逻辑。编码原仅在溢出子菜单勾选可见，
    // 打开 GBK/UTF-16 文件时用户不知当前编码易误以默认编码保存改编码；
    // 此口径把当前规范编码名作副标题单行显示，与子菜单勾选同源（canonical name），不另设编码入口。
    fun subtitleLine(charsetName: String?): String {
        val name = canonicalCharsetName(charsetName ?: "")
        return name
    }

    // 第390批：编辑器状态行纯逻辑——副标题原只报编码名，保存中与失败时状态无处承载，
    // 用户须靠顶栏保存图标灰化猜进度；此口径在编码名后以中点分隔追加状态短语，
    // 就绪与成功回纯编码名（成功已有保存成功 Toast，分时不双报），长编码名由工具栏单行省略承载。
    fun subtitleStateLine390(charsetName: String?, writeState: String?): String {
        val base = subtitleLine(charsetName)
        return when (writeState) {
            "running" -> base + " · 正在保存"
            "error" -> base + " · 保存失败"
            else -> base
        }
    }

    // 第390批：保存按钮状态描述纯逻辑——按钮禁用有就绪外三因（保存中防重、成功收尾、失败待改），
    // 仅靠图标灰化屏幕阅读器读不出原因；此口径三态各报一短语，与 isReady 闸同源，
    // 成功与就绪同报可点击（成功瞬间按钮随即回就绪，文案不引入新状态名）。
    fun saveButtonStateDescription390(isReady: Boolean, isRunning: Boolean): String = when {
        isRunning -> "正在保存"
        isReady -> "可点击"
        else -> "请稍候"
    }

    // 第390批：选区高亮对比度纯逻辑——主题 textColorHighlight 为不透明 colorPrimary，
    // 叠在次要文本色上深浅主题均可辨且为系统选区口径；此口径仅声明保留不透明高亮，
    // 禁止后续半透明高亮落盘（0.12f 半透底仅保险箱勾选背景用），编辑区走不透明主题色不变。
    const val HIGHLIGHT_ALPHA_390: Int = 255

    fun highlightUsesOpaque390(): Boolean = HIGHLIGHT_ALPHA_390 == 255

    // 第241批：加载错误短文案纯逻辑（与图片查看器第240批 errorShortText 同口径）。
    // errorText 原整串 throwable.toString() 上屏，长路径与堆摘要与顶栏信息重复且超长；
    // 此口径取首行、含斜杠只留末段、超 80 字截断、无消息只留简单类名、空回通用失败文案。
    fun errorShortText(throwable: Throwable?): String {
        if (throwable == null) return "文件打开失败"
        val message = throwable.message?.trim().orEmpty()
        val firstLine = message.lineSequence().firstOrNull()?.trim().orEmpty()
        if (firstLine.isEmpty()) {
            return throwable.javaClass.simpleName.ifEmpty { "文件打开失败" }
        }
        val lastSegment = firstLine.substringAfterLast('/').substringAfterLast('\\')
        val candidate = if (lastSegment.isNotEmpty() && lastSegment.length < firstLine.length) lastSegment else firstLine
        // B436：超 80 字硬切改为留省略标记（79 字加省略号共 80 字），截断处可辨而非像完整错误
        return if (candidate.length > 80) candidate.substring(0, 79) + '…' else candidate
    }
    /** 识别字节应使用的编码名（回退 GBK，与阅读器口径一致）。 */
    fun detectCharsetName(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return UTF8_NAME
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return UTF16LE_NAME
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return UTF16BE_NAME
        }
        if (hasAsciiUtf16ZeroPattern(bytes)) {
            val be = (bytes[0].toInt() and 0xFF) == 0
            return if (be) UTF16BE_NAME else UTF16LE_NAME
        }
        if (isStrictUtf8(bytes)) {
            return UTF8_NAME
        }
        val endianness = plausibleUtf16Endianness(bytes)
        if (endianness == 1) return UTF16LE_NAME
        if (endianness == -1) return UTF16BE_NAME
        return GBK_NAME
    }

    /** 按编码名解码并剥离与该编码匹配的 BOM（避免 BOM 字符进编辑区并被回写进文件）。 */
    fun decodeBytes(bytes: ByteArray, charsetName: String): String {
        val skip = when (charsetName) {
            UTF8_NAME -> if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
            ) {
                3
            } else {
                0
            }
            UTF16LE_NAME -> if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xFE.toByte()
            ) {
                2
            } else {
                0
            }
            UTF16BE_NAME -> if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() &&
                bytes[1] == 0xFF.toByte()
            ) {
                2
            } else {
                0
            }
            else -> 0
        }
        val charset = charsetOrDefault(charsetName)
        return String(bytes, skip, bytes.size - skip, charset)
    }

    // 第287批：编码保存不乱码纯逻辑。菜单可把当前 GBK 文件改为任意编码，ViewModel 原以
    // String.toByteArray(Charset) 静默替换不可映射字符为问号，含表情或特殊符号的内容保存后
    // 静默丢失且用户无感知；此口径编码前以严格编码器试编，含不可映射字符时返明确文案常量，
    // 调用方据此拒绝保存或提示，不落损坏文件。合法文本返空串。
    const val UNMAPPABLE_SAVE_MESSAGE: String = "当前内容含所选编码无法表示的字符，请切换为 UTF-8 后再保存"

    fun unmappableSaveMessage(text: String, charsetName: String): String {
        val charset = charsetOrDefault(charsetName)
        return try {
            val encoder = charset.newEncoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            encoder.encode(java.nio.CharBuffer.wrap(text))
            ""
        } catch (e: Exception) {
            UNMAPPABLE_SAVE_MESSAGE
        }
    }

    // 第287批：超大文本保存上限纯逻辑。打开上限 1 MiB 已拒，此口径管保存侧：编辑后内容
    // 编码字节超上限时返明确文案，避免用户以为已保存实际写超大文件或被 IO 截断；
    // 上限与打开上限同值（TextEditorViewModel.MAX_FILE_SIZE 1 MiB），字节计数走 Long。
    const val MAX_SAVE_BYTES: Long = 1024L * 1024L

    fun exceedsSaveLimit(byteCount: Long): Boolean = byteCount > MAX_SAVE_BYTES

    fun saveTooLargeMessage(byteCount: Long): String =
        "保存内容过大（" + byteCount + " 字节），超过编辑上限 " + MAX_SAVE_BYTES + " 字节，无法保存"

    /** 编码名转 Charset，未知或非法名回退 UTF-8（菜单选择项均来自可用编码表，正常不命中）。 */
    fun charsetOrDefault(charsetName: String): Charset =
        try {
            Charset.forName(charsetName)
        } catch (e: Exception) {
            Charsets.UTF_8
        }

    private fun isStrictUtf8(bytes: ByteArray): Boolean =
        try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
            true
        } catch (e: Exception) {
            false
        }

    private fun isPlausibleTextCodePoint(cp: Int): Boolean =
        cp in 0x20..0x7E || cp == 0x09 || cp == 0x0A || cp == 0x0D ||
            cp in 0x3000..0x303F || cp in 0x4E00..0x9FFF || cp in 0xFF00..0xFF65

    private fun hasAsciiUtf16ZeroPattern(bytes: ByteArray): Boolean {
        if (bytes.size < 8 || bytes.size % 2 != 0) return false
        val sample = minOf(bytes.size, 64)
        var le = 0
        var be = 0
        var i = 0
        while (i + 1 < sample) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = bytes[i + 1].toInt() and 0xFF
            if (b1 == 0 && b0 != 0) le++
            if (b0 == 0 && b1 != 0) be++
            i += 2
        }
        val pairs = sample / 2
        return pairs >= 4 && (le == pairs || be == pairs)
    }

    private fun plausibleUtf16Endianness(bytes: ByteArray): Int {
        if (bytes.size < 16 || bytes.size % 2 != 0) return 0
        val sample = minOf(bytes.size, 64)
        var leOk = true
        var beOk = true
        var i = 0
        while (i + 1 < sample) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = bytes[i + 1].toInt() and 0xFF
            if (!isPlausibleTextCodePoint(b0 or (b1 shl 8))) leOk = false
            if (!isPlausibleTextCodePoint((b0 shl 8) or b1)) beOk = false
            i += 2
        }
        return when {
            leOk && !beOk -> 1
            beOk && !leOk -> -1
            else -> 0
        }
    }

    // B421_LINE_COUNT
    fun lineCountLabel421(lineCount: Int): String {
        val n421 = lineCount.coerceAtLeast(1)
        return n421.toString() + " 行"
    }

    // B421_UNSAVED_WORD
    fun unsavedWord421(changed: Boolean): String = if (changed) "未保存" else ""

    // B421_TITLE_MARK
    fun titleMark421(changed: Boolean): String = if (changed) "*" else ""

    // B421_SUBTITLE_UNSAVED
    fun subtitleWithUnsaved421(charsetName: String?, writeState: String?, changed: Boolean): String {
        val base421 = subtitleStateLine390(charsetName, writeState)
        val word421 = unsavedWord421(changed)
        return if (word421.isEmpty()) base421 else base421 + " · " + word421
    }

    // B421_SAVE_SUCCESS_TOAST
    fun saveSuccessToast421(): String = "已保存"

    // B421_LINE_INDICATOR_VISIBLE
    fun lineIndicatorVisible421(hasText: Boolean): Boolean = hasText

    // B436_SUBTITLE_CAP：副标题超上限时保留状态尾段并以省略号开头截断编码名头段，
    // 工具栏单行省略从尾部切会先吃掉保存中/保存失败/未保存尾段，用户看不到状态本身。
    fun subtitleWithCap436(charsetName: String?, writeState: String?, changed: Boolean): String {
        val base436 = subtitleWithUnsaved421(charsetName, writeState, changed)
        val cap436 = 24
        if (base436.length <= cap436) return base436
        val suffix436 = when (writeState) {
            "running" -> " · 正在保存"
            "error" -> " · 保存失败"
            else -> ""
        } + if (changed) " · 未保存" else ""
        val headBudget436 = cap436 - suffix436.length - 1
        if (headBudget436 <= 0) return base436.substring(0, cap436 - 1) + '…'
        val head436 = subtitleLine(charsetName)
        return '…' + head436.takeLast(headBudget436) + suffix436
    }

    // B436_CURRENT_LINE_OF：当前光标行号（供行号槽当前行加重标记），无布局时回退负值表无当前行。
    fun currentLineOf436(cursorOffset: Int, lineStartOffsets: List<Int>): Int {
        if (lineStartOffsets.isEmpty()) return -1
        val offset436 = cursorOffset.coerceAtLeast(0)
        var current436 = 0
        for ((index436, start436) in lineStartOffsets.withIndex()) {
            if (start436 <= offset436) current436 = index436 else break
        }
        return current436
    }

    // B436_GUTTER_CURRENT_MARK：当前行行号文本加圆点标记，普通行原样（纯逻辑口径锁）。
    fun gutterLabel436(lineNumber: Int, isCurrent: Boolean): String =
        if (isCurrent) "● " + lineNumber else lineNumber.toString()

    // B436_SEARCH_NO_HIT：全文搜索无结果显示词上限（长关键词以省略号收尾，完整词仍在输入框内）。
    fun searchNoHitText436(keyword: String?): String {
        val kw436 = normalizeSearchKeyword436(keyword)
        val shown436 = if (kw436.length > 40) kw436.substring(0, 39) + '…' else kw436
        return "没有找到「" + shown436 + "」"
    }


    // 第510批：真实脏状态纯逻辑——编辑区 doAfterTextChanged 此前无条件置 isTextChanged=true，
    // 编辑后改回与已保存字节完全一致的内容（删掉刚输入的字、撤销到原文）仍报未保存，
    // 标题星号与「· 未保存」副标题、退出确认三处与真实内容不一致。口径：当前文本逐字等于
    // 已保存文本（解码后原文）回干净，任一字不同回脏；空与两侧空白保留原字面不归一。
    fun isDirtyVsSaved510(currentText: String?, savedText: String?): Boolean {
        val current510 = currentText ?: ""
        val saved510 = savedText ?: ""
        return current510 != saved510
    }

    // 第510批：保存成功提示纯逻辑——成功 Toast 此前恒显「已保存」（saveSuccessToast421），
    // 与副标题状态行（已改报纯编码名无状态尾段）分时不双报的 390 口径成立，但 Toast 与标题星号
    // 同帧切换时用户看不到是哪次保存生效。此口径成功句带截断文件名定位（与失败 Toast 的
    // displayTitle 同源截断、无星号），短名整句可读、长名经同一截断不撑长；与旧纯「已保存」句
    // 并存供既有回归锁定。
    fun saveSuccessToast510(fileName: String?): String {
        val name510 = displayTitle(fileName, false)
        return if (name510.isEmpty()) saveSuccessToast421() else "已保存「" + name510 + "」"
    }

    // 第510批：只读态与可编辑态可分纯逻辑——加载中/错误态编辑区整体淡出（fadeOut）与只读
    // 文本预览同形，用户在加载未完成时点编辑区无任何「不可编辑」解释。此口径界面据此把
    // 加载错误态编辑区标记为不可编辑并显错误短文案（241 收口不变）；就绪可编辑、其余态不可编辑。
    fun isEditable510(textState: String?): Boolean = textState == "success"

    // 第510批：行号指示显隐纯逻辑——左下角行数指示（word/行数）此前仅按「有无文本」判定，
    // 加载中与错误态编辑区已淡出时指示仍显旧行数与当前屏重复。此口径就绪且有文本才显行数，
    // 加载/错误/空文本均不显；行数标签本身走 lineCountLabel421 不变。
    fun lineIndicatorVisible510(textState: String?, hasText: Boolean): Boolean =
        isEditable510(textState) && hasText
    // 第579批：全文搜索字段清空钮显隐纯逻辑——小说全文搜索字段此前无尾部清空钮（同文件目录搜索字段已有），
    // 长词须逐字删、纯空白词回提示行却看不出字段非空；口径与目录字段同源：原文非空（含纯空白）即显钮。
    fun searchClearVisible579(fieldText: String?): Boolean = !fieldText.isNullOrEmpty()

    // 第579批：文本编辑区读屏讲解名纯逻辑——正文 EditText 此前无讲解名，读屏只停空白编辑框不知在编哪份文件；
    // 此口径回带截断文件名的「文本编辑区：name」，与显示标题 displayTitle 同源截断，空名回裸「文本编辑区」。
    fun editorBodyContentDescription579(fileName: String?): String {
        val name579 = displayTitle(fileName, false)
        return if (name579.isEmpty()) "文本编辑区" else "文本编辑区：" + name579
    }

    // 第579批：文本加载圈读屏讲解名纯逻辑——加载 ProgressBar 此前无讲解名，聚焦只听无名进度圈；
    // 此口径恒回「文本加载中」，与错误行短文案分工（失败时正文行报错，不再报加载文案）。
    fun loadingContentDescription579(): String = "文本加载中"

    fun normalizeSearchKeyword436(keyword: String?): String = (keyword ?: "").trim()
}
