package me.zhanghai.android.files.filejob

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import me.zhanghai.android.files.library.TrashRules

/** 应用私有回收站存储：filesDir/trash/<时间戳-唯一id>/ 下放原名条目与 meta.json。
 *  元数据读取容错（损坏条目当过期清理）；恢复/彻底删成功后删整个条目目录。 */
object TrashStore {

    private fun trashRoot(context: Context): File = File(context.filesDir, "trash").apply {
        if (!exists()) mkdirs()
    }

    private fun entryDir(context: Context, e: TrashRules.Entry): File = File(trashRoot(context), e.dirName)

    private fun payloadFile(context: Context, e: TrashRules.Entry): File = File(entryDir(context, e), e.name)

    fun newEntryId(): String = UUID.randomUUID().toString().replace("-", "")

    fun listEntries(context: Context): List<TrashRules.Entry> {
        val root = trashRoot(context)
        val dirs = root.listFiles { f -> f.isDirectory } ?: return emptyList()
        val out = ArrayList<TrashRules.Entry>()
        for (d in dirs) {
            val meta = File(d, "meta.json")
            val entry = try {
                if (meta.isFile) TrashRules.parseJson(meta.readText(Charsets.UTF_8)) else null
            } catch (e: Exception) {
                null
            }
            if (entry != null) {
                // 目录名与元数据 dirName 不一致（被改过）时仍以元数据为准，但删除按实际目录
                out.add(entry)
            }
        }
        return out.sortedByDescending { it.deletedAt }
    }

    /** 打开回收站时调用：清理已过期（>30 天）与元数据损坏的条目目录，返回清理条目数。 */
    fun purgeExpired(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        val root = trashRoot(context)
        val dirs = root.listFiles { f -> f.isDirectory } ?: return 0
        var removed = 0
        for (d in dirs) {
            val meta = File(d, "meta.json")
            val entry = try {
                if (meta.isFile) TrashRules.parseJson(meta.readText(Charsets.UTF_8)) else null
            } catch (e: Exception) {
                null
            }
            var payloadMissing = false
            var payloadUnusable = false
            if (entry != null) {
                val payload = payloadFile(context, entry)
                payloadMissing = !payload.exists()
                payloadUnusable = !TrashRules.isUsable(entry, payload.exists(), payload.isDirectory)
            }
            val expired = entry == null || TrashRules.isExpired(entry.deletedAt, nowMs) || payloadMissing || payloadUnusable
            if (expired) {
                deleteRecursively(d)
                removed++
            }
        }
        return removed
    }

    fun writeMeta(context: Context, e: TrashRules.Entry) {
        val dir = entryDir(context, e)
        if (!dir.exists()) dir.mkdirs()
        val meta = File(dir, "meta.json")
        val tmp = File(dir, "meta.json.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(TrashRules.toJson(e).toByteArray(Charsets.UTF_8))
            out.flush()
            try { out.fd.sync() } catch (e: Exception) { /* 部分文件系统不支持 sync，忽略 */ }
        }
        if (!tmp.renameTo(meta)) {
            // rename 失败回退直接写入目标
            FileOutputStream(meta).use { out ->
                out.write(TrashRules.toJson(e).toByteArray(Charsets.UTF_8))
                out.flush()
            }
            tmp.delete()
        }
    }

    fun payload(context: Context, e: TrashRules.Entry): File = payloadFile(context, e)

    /** 彻底删除单个回收站条目（删整目录），返回是否成功。 */
    fun deleteEntry(context: Context, e: TrashRules.Entry): Boolean {
        val dir = entryDir(context, e)
        return if (dir.exists()) deleteRecursively(dir) else true
    }

    /** 第196批：清空回收站返回（总条目数, 成功删除数），供界面区分全清与部分失败（失败项留回收站可重试）。 */
    fun clearAllOutcome(context: Context): Pair<Int, Int> {
        val root = trashRoot(context)
        val dirs = root.listFiles { f -> f.isDirectory } ?: return Pair(0, 0)
        var removed = 0
        for (d in dirs) {
            if (deleteRecursively(d)) removed++
        }
        return Pair(dirs.size, removed)
    }

    /** 第196批：容量上限淘汰接线（打开回收站与启动清理共用）：先解析现有条目计划，再逐个删淘汰目录。 */
    fun enforceCapacity(context: Context): Int {
        val entries = listEntries(context)
        val plan = TrashRules.planCapacityEviction(entries)
        var removed = 0
        for (e in plan) {
            if (deleteEntry(context, e)) removed++
        }
        return removed
    }

    fun deleteRecursively(file: File): Boolean {
        if (!file.exists()) return true
        var ok = true
        if (file.isDirectory) {
            file.listFiles()?.forEach { child -> if (!deleteRecursively(child)) ok = false }
        }
        ok = file.delete() && ok
        return ok
    }
}
