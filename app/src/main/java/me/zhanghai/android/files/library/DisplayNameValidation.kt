package me.zhanghai.android.files.library

/** 媒体库条目显示名校验的纯逻辑：trim 后非空、长度上限钳制；不限制字符种类（显示名不参与路径）。
 *  显示名只改媒体库记录（本地明文 titles、保险箱经主密钥加密 titleEnc），永不改源文件；保险箱条目未解锁时由调用方拒绝改名（见 MediaLibrary.renameDisplayName）。 */
object DisplayNameValidation {
    const val MAX_LENGTH = 80

    enum class Status { OK, EMPTY }

    data class Result(val status: Status, val normalizedName: String = "")

    fun normalize(rawName: String?): String =
        rawName?.trim().orEmpty().let { if (it.length > MAX_LENGTH) it.take(MAX_LENGTH) else it }

    fun validate(rawName: String?): Result {
        val normalized = normalize(rawName)
        return if (normalized.isEmpty()) Result(Status.EMPTY) else Result(Status.OK, normalized)
    }

    /** 是否可改名：条目存在、校验通过；保险箱条目额外要求已解锁（未解锁不得写入任何明文/密文变更）。 */
    fun canRename(entryExists: Boolean, isVaultKey: Boolean, vaultUnlocked: Boolean, rawName: String?): Boolean =
        entryExists && validate(rawName).status == Status.OK && (!isVaultKey || vaultUnlocked)
}
