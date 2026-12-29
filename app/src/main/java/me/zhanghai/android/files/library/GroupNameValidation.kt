package me.zhanghai.android.files.library

import java.util.Locale

/** 分组名校验的纯逻辑：归一化（trim）后判空、与同类型同作用域既有分组名重名（大小写不敏感）。
 *  校验只处理分组名本身，不触及任何条目标题；重命名时排除自身 id，允许仅改大小写或原名保存。 */
object GroupNameValidation {
    enum class Status { OK, EMPTY, DUPLICATE }

    data class Result(val status: Status, val normalizedName: String = "")

    // 第217批：全角空格与半角空格等价 trim，与标签归一同口径，防全角空格组名被当非空名建组
    fun normalize(rawName: String?): String = rawName?.replace('　', ' ')?.trim().orEmpty()

    fun isDuplicate(normalizedName: String, existingNames: Collection<String>): Boolean {
        val trimmed = normalize(normalizedName)
        if (trimmed.isEmpty()) return false
        // CI修复：待判定名与既有组名走同一 normalize（全角空格归一+trim）再小写比较，两侧对称，防带空格或全角输入漏判重名
        val target = trimmed.lowercase(Locale.ROOT)
        return existingNames.any { normalize(it).lowercase(Locale.ROOT) == target }
    }

    /** [existingNames] 应已排除当前分组自身（重命名场景）。 */
    fun validate(rawName: String?, existingNames: Collection<String>): Result {
        val normalized = normalize(rawName)
        if (normalized.isEmpty()) return Result(Status.EMPTY)
        if (isDuplicate(normalized, existingNames)) return Result(Status.DUPLICATE, normalized)
        return Result(Status.OK, normalized)
    }
}
