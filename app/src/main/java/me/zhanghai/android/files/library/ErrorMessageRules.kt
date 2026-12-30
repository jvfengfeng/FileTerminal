package me.zhanghai.android.files.library

import java.io.IOException
import java.util.Locale

/**
 * 错误反馈文案纯逻辑（第 94 批）：把原始异常（多为英文/类名串，如 java.io.IOException: No space left）
 * 映射为“哪个文件 + 什么原因 + 下一步”中文短句，供 Toast/Snackbar/errorText 共用同一口径。
 * 不含 Android 依赖（仅标准库异常类型），便于单测；originalDetail 保留作括号内补充（截断防超长）。
 */
object ErrorMessageRules {

    /** 技术细节在文案中最多保留的字符数（超出截断加省略号，避免长错误撑爆 Toast）。 */
    const val MAX_DETAIL_CHARS: Int = 60

    /** 空间不足类关键字（英文原串/中文已含）。 */
    private val SPACE_KEYWORDS = listOf("no space left", "enospc", "空间不足")

    /** 权限不足类关键字。 */
    private val PERMISSION_KEYWORDS = listOf("permission denied", "eacces", "eperm", "无权限")

    /** 文件不存在类关键字。 */
    private val NOT_FOUND_KEYWORDS = listOf("no such file", "enoent", "filenotfoundexception", "文件不存在")

    /** 已存在类关键字。 */
    private val EXISTS_KEYWORDS = listOf("filealreadyexists", "already exists", "eexist", "已存在")

    /** 文件损坏/格式无效类关键字。 */
    private val CORRUPT_KEYWORDS = listOf("zip", "corrupt", "invalid", "损坏", "格式")

    /** 只读类关键字。 */
    private val READONLY_KEYWORDS = listOf("read-only", "readonly", "只读")

    /** 第149批：归档密码类关键字（密码错误或缺失以下载侧为 libarchive 英文原串归一）。
     *  浏览目录读取加密归档时经此归类给出「密码不正确或缺失」明确提示，
     *  不再落到损坏类误报格式损坏；文件任务链的密码对话框入口保持不变。） */
    private val PASSWORD_KEYWORDS = listOf("passphrase", "incorrect password", "密码不正确", "密码错误", "需要密码", "encrypted", "decrypt")

    /**
     * 分类纯判定：按异常类型与消息关键字归类。
     * 优先级：空间不足 > 权限 > 不存在 > 已存在 > 只读 > 损坏 > 其他。
     * 空消息回退其他。大小写不敏感（Locale.ROOT 小写匹配英文关键字）。
     */
    fun classify(error: Throwable?): Category {
        if (error == null) return Category.UNKNOWN
        val raw = error.message ?: ""
        val lowered = raw.lowercase(Locale.ROOT)
        val typeName = error.javaClass.simpleName.lowercase(Locale.ROOT)
        if (SPACE_KEYWORDS.any { lowered.contains(it) }) return Category.NO_SPACE
        if (PERMISSION_KEYWORDS.any { lowered.contains(it) } || typeName.contains("security")) {
            return Category.PERMISSION
        }
        if (NOT_FOUND_KEYWORDS.any { lowered.contains(it) } || typeName.contains("filenotfound")
            || typeName.contains("nosuchfile")) {
            return Category.NOT_FOUND
        }
        if (EXISTS_KEYWORDS.any { lowered.contains(it) } || typeName.contains("alreadyexists")) {
            return Category.ALREADY_EXISTS
        }
        if (PASSWORD_KEYWORDS.any { lowered.contains(it) } || typeName.contains("password")) {
            return Category.PASSWORD
        }
        if (READONLY_KEYWORDS.any { lowered.contains(it) }) return Category.READ_ONLY
        if (CORRUPT_KEYWORDS.any { lowered.contains(it) } || typeName.contains("zip") || typeName.contains("invalid")) {
            return Category.CORRUPT
        }
        return Category.UNKNOWN
    }

    /** 错误类别（纯枚举，无 Android 依赖）。 */
    enum class Category { NO_SPACE, PERMISSION, NOT_FOUND, ALREADY_EXISTS, READ_ONLY, PASSWORD, CORRUPT, UNKNOWN }

    /**
     * 截断技术细节：超过 MAX_DETAIL_CHARS 时截断并加省略号；空白细节返回空串。
     * 换行/制表压成空格防 Toast 排版错乱；首尾空白裁掉。
     */
    fun truncateDetail(detail: String?): String {
        if (detail.isNullOrBlank()) return ""
        val flat = detail.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim()
        if (flat.length <= MAX_DETAIL_CHARS) return flat
        return flat.substring(0, MAX_DETAIL_CHARS) + "…"
    }

    /**
     * 拼装失败文案：givenName 为空时泛指；按类别选原因句并附“下一步”；技术细节截断后以括号附在末尾（非空才附）。
     * 例：NO_SPACE + “a.txt” + “No space left on device” -> “删除“a.txt”失败：存储空间不足。请先释放空间后重试。(No space left on device)”
     */
    fun describeFailure(action: String, fileName: String?, error: Throwable?): String {
        val safeAction = action.ifBlank { "操作" }
        val target = fileName?.trim().orEmpty()
        val head = if (target.isEmpty()) safeAction + "失败" else safeAction + "“" + target + "”失败"
        val advice = when (classify(error)) {
            Category.NO_SPACE -> "：存储空间不足，请先释放空间后重试"
            Category.PERMISSION -> "：没有权限，请检查文件所在目录的访问权限后重试"
            Category.NOT_FOUND -> "：文件不存在，可能已被移动或删除，请刷新后再试"
            Category.ALREADY_EXISTS -> "：同名文件已存在，请换个名称后重试"
            Category.READ_ONLY -> "：文件或存储为只读，请解除只读后重试"
            Category.PASSWORD -> "：密码不正确或缺失，请在可输入密码的入口（如解压）重试输入正确密码后浏览"
            Category.CORRUPT -> "：文件可能已损坏或格式不支持，请确认文件完整后重试"
            Category.UNKNOWN -> "：请稍后重试"
        }
        val detail = truncateDetail(error?.message)
        return if (detail.isEmpty()) head + advice else head + advice + "。(" + detail + ")"
    }

    /** 是否需要把消息视为“用户可读技术串”而非裸类名：去类名后空则不可读。纯判定供调用方决定是否走 describeFailure。 */
    fun isReadableMessage(error: Throwable?): Boolean {
        val msg = error?.message?.trim().orEmpty()
        if (msg.isEmpty()) return false
        // 纯类名串（如 java.io.IOException）无空格且含包点分隔且以 Exception 结尾视为不可读。
        val noSpace = !msg.contains(' ')
        val looksLikeClass = msg.contains('.') && (msg.endsWith("Exception") || msg.endsWith("Error"))
        return !(noSpace && looksLikeClass)
    }
}
