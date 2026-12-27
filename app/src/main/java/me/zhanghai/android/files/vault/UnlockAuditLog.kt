package me.zhanghai.android.files.vault

import java.util.Locale

/** 保险箱解锁安全记录纯逻辑（第 64 批）：只记录时间与结果（成功/失败类别），不存暗码任何信息；
 *  与节流（UnlockThrottle）独立并存，记录本身不影响节流判定。存储由 VaultManager 落盘
 *  unlock_log.json（应用私有目录、明文时间戳），旧版本无文件读为空表，向后兼容。 */
object UnlockAuditLog {
    /** 最近记录上限。 */
    const val MAX_RECORDS = 50

    const val RESULT_SUCCESS = "success"
    const val RESULT_WRONG_PASSCODE = "wrong_passcode"
    const val RESULT_TOO_MANY_ATTEMPTS = "too_many_attempts"
    const val RESULT_CORRUPTED = "corrupted"
    const val RESULT_UNSUPPORTED = "unsupported"
    const val RESULT_OUT_OF_MEMORY = "out_of_memory"

    data class Record(val atMs: Long, val result: String, val consecutiveFailures: Int)

    /** 是否为失败类结果（节流拒绝计入失败尝试，但异常提示聚焦于此）。 */
    fun isFailure(result: String): Boolean = result != RESULT_SUCCESS

    fun resultLabel(result: String): String = when (result) {
        RESULT_SUCCESS -> "解锁成功"
        RESULT_WRONG_PASSCODE -> "暗码错误"
        RESULT_TOO_MANY_ATTEMPTS -> "节流拒绝"
        RESULT_CORRUPTED -> "数据损坏"
        RESULT_UNSUPPORTED -> "版本不支持"
        RESULT_OUT_OF_MEMORY -> "内存不足"
        else -> "未知结果"
    }

    /** 追加一条并裁剪到最近 MAX_RECORDS 条（按时间升序存储，最新在末尾）。 */
    fun append(records: List<Record>, record: Record): List<Record> {
        val cleaned = sanitize(record.atMs, record.result, record.consecutiveFailures)
        val out = ArrayList<Record>(records.size + 1)
        out.addAll(records)
        out.add(cleaned)
        return trim(out)
    }

    /** 裁剪到上限：保留最近的 MAX_RECORDS 条。 */
    fun trim(records: List<Record>): List<Record> {
        if (records.size <= MAX_RECORDS) return records
        return records.subList(records.size - MAX_RECORDS, records.size)
    }

    /** 清除全部记录。 */
    fun cleared(): List<Record> = emptyList()

    /** 规范化单条：时间负数钳 0、未知结果归一为 corrupted 类别外的未知计数仍保留原文但标签走未知；失败次数钳制非负。 */
    fun sanitize(atMs: Long, result: String, consecutiveFailures: Int): Record {
        val r = if (result.isBlank()) RESULT_CORRUPTED else result.trim()
        return Record(atMs.coerceAtLeast(0L), r, consecutiveFailures.coerceAtLeast(0))
    }

    /** 自上次成功（含本次之前的最近成功）以来是否有失败尝试：从末尾回溯，遇成功即止。 */
    fun hasFailureSinceLastSuccess(records: List<Record>): Boolean {
        for (i in records.indices.reversed()) {
            val rec = records[i]
            if (!isFailure(rec.result)) return false
            if (isFailure(rec.result)) return true
        }
        return false
    }

    /** 自上次成功以来的失败次数（无成功记录时统计全部失败条数；本次成功不计入）。 */
    fun failuresSinceLastSuccess(records: List<Record>): Int {
        var count = 0
        for (i in records.indices.reversed()) {
            val rec = records[i]
            if (!isFailure(rec.result)) break
            count++
        }
        return count
    }

    /** 最近连续失败次数：末尾连续失败段长度（与 failuresSinceLastSuccess 同口径，保留作节流对照）。 */
    fun consecutiveFailures(records: List<Record>): Int = failuresSinceLastSuccess(records)

    /** 最近成功时间（无则 0）。 */
    fun lastSuccessAtMs(records: List<Record>): Long =
        records.lastOrNull { !isFailure(it.result) }?.atMs ?: 0L

    /** 最近尝试时间（无则 0）。 */
    fun lastAttemptAtMs(records: List<Record>): Long = records.lastOrNull()?.atMs ?: 0L

    /** 是否异常：自上次成功以来失败次数达到阈值（默认 3）即视为异常，界面提示。 */
    fun isAnomalous(records: List<Record>, threshold: Int = 3): Boolean =
        failuresSinceLastSuccess(records) >= threshold.coerceAtLeast(1)

    /** 异常提示文案：无异常返回空串。 */
    fun anomalyHint(records: List<Record>): String {
        val n = failuresSinceLastSuccess(records)
        if (n <= 0) return ""
        return String.format(Locale.ROOT, "上次成功解锁前有 %d 次失败尝试", n)
    }

    /** 记录行文案（不含暗码信息）。 */
    fun lineOf(record: Record): String =
        resultLabel(record.result) + " · 连续失败 " + record.consecutiveFailures + " 次"

    /** 由 VaultUnlockError 映射审计结果（节流拒绝单独一类，不混入暗码错误）。 */
    fun resultForError(error: VaultUnlockError): String = when (error) {
        VaultUnlockError.WRONG_PASSCODE -> RESULT_WRONG_PASSCODE
        VaultUnlockError.TOO_MANY_ATTEMPTS -> RESULT_TOO_MANY_ATTEMPTS
        VaultUnlockError.CORRUPTED -> RESULT_CORRUPTED
        VaultUnlockError.UNSUPPORTED -> RESULT_UNSUPPORTED
        VaultUnlockError.OUT_OF_MEMORY -> RESULT_OUT_OF_MEMORY
        VaultUnlockError.NONE -> RESULT_SUCCESS
    }
}