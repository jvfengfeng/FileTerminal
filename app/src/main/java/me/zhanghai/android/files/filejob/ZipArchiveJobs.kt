/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filejob

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import android.os.SystemClock
import me.zhanghai.android.files.R
import me.zhanghai.android.files.file.loadFileItem
import me.zhanghai.android.files.file.asFileSize
import me.zhanghai.android.files.provider.common.exists
import me.zhanghai.android.files.provider.common.isDirectory
import java8.nio.file.Files
import java8.nio.file.LinkOption
import java8.nio.file.Path

/** 本地文件压缩为 ZIP（第 67 批）：tmp 写盘 + 完成后 rename，失败/取消删 tmp；符号链接跳过。
 *  第 162 批：进程被杀时 finally 不执行，.tmp67. 半成品残留在用户目录；启动清理见 AppInitializers。 */
class ZipCompressFileJob(
    private val sources: List<Path>,
    private val archiveFile: Path
) : FileJob() {
    // 第 158 批：压缩进度通知节流（此前每写 512KB 与每条目无节流刷一发通知栏）
    private var lastZipNotifyMillis = 0L

    @Throws(IOException::class)
    override fun run() {
        val parent = archiveFile.parent ?: throw IOException("archive has no parent")
        // 第 111 批：tmp 名带唯一 nonce，避免同一目标并发压缩时两个 Job 共用同一 tmp 互相截断/rename 冲突
        val tmpFile = parent.resolve(ZipArchiveRules.uniqueTmpName(archiveFile.fileName.toString(), System.nanoTime())).toFile()
        var successful = false
        try {
            val inputs = mutableListOf<ZipArchiveRules.PlanEntry>()
            val scanned = mutableListOf<Pair<Path, ZipArchiveRules.PlanEntry>>()
            for (source in sources) {
                val rootName = source.fileName.toString()
                collectInputs(source, rootName, inputs, scanned)
                throwIfInterrupted67()
            }
            val plan = ZipArchiveRules.buildPlan(inputs)
            // buildPlan 按输入顺序保留条目（仅无符号链接/不安全路径被剔除，
            // 而 scanned 本就不含符号链接），故按下标一一对应，重名条目已在清单内编号。
            val kept = scanned
            val totalSize = plan.totalBytes.coerceAtLeast(1L)
            var transferred = 0L
            var fileIdx = 0
            ZipOutputStream(FileOutputStream(tmpFile)).use { zip ->
                for ((index, entry) in plan.entries.withIndex()) {
                    throwIfInterrupted67()
                    if (index >= kept.size) break
                    val match = kept[index]
                    val srcFile = match.first.toFile()
                    fileIdx++
                    postZipNotification67(entry.relativePath, archiveFile, transferred, totalSize, fileIdx)
                    if (entry.kind == ZipArchiveRules.EntryKind.DIRECTORY) {
                        val ze = ZipEntry(entry.relativePath)
                        ze.time = srcFile.lastModified()
                        zip.putNextEntry(ze)
                        zip.closeEntry()
                    } else {
                        val ze = ZipEntry(entry.relativePath)
                        ze.time = srcFile.lastModified()
                        zip.putNextEntry(ze)
                        FileInputStream(srcFile).use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                throwIfInterrupted67()
                                val n = input.read(buffer)
                                if (n < 0) break
                                zip.write(buffer, 0, n)
                                transferred += n
                                if (transferred % (512 * 1024) < n) {
                                    postZipNotification67(entry.relativePath, archiveFile, transferred, totalSize, fileIdx)
                                }
                            }
                        }
                        zip.closeEntry()
                    }
                }
            }
            throwIfInterrupted67()
            // 同卷 rename 原子替换；目标已存在时（并发创建）自动编号
            var target = archiveFile
            if (target.exists(LinkOption.NOFOLLOW_LINKS)) {
                val name = ZipArchiveRules.uniqueArchiveFileName(archiveFile.fileName.toString()) { candidate ->
                    parent.resolve(candidate).exists(LinkOption.NOFOLLOW_LINKS)
                }
                target = parent.resolve(name)
            }
            if (!tmpFile.renameTo(target.toFile())) {
                throw IOException("rename zip tmp failed")
            }
            successful = true
        } finally {
            if (!successful) {
                try { tmpFile.delete() } catch (e: Exception) { e.printStackTrace() }
            }
        }
    }

    private fun postZipNotification67(current: String, target: Path, transferred: Long, total: Long, idx: Int) {
        // 第 158 批：节流 + 大总量等比缩放（此前总量超 2GB 时进度钳顶误导完成度）
        // 第230批：节流走单调钟与通用路径同口径（原墙钟在改系统时间/省电冻结下可绕节流狂发或永不发）。
        val nowMillis = SystemClock.elapsedRealtime()
        if (!FileJobNotificationRules.shouldPostZipNotificationMonotonic(
                lastZipNotifyMillis, nowMillis, FileJobNotificationRules.ZIP_NOTIFICATION_INTERVAL_MILLIS
            )
        ) {
            return
        }
        lastZipNotifyMillis = nowMillis
        val curFile = File(current)
        val shown = FileJobNotificationRules.displaySourceName(curFile.name.ifEmpty { current })
        val scaled = FileJobNotificationRules.scaledProgress(total, transferred)
        postNotification(
            getString(R.string.file_job_archive_notification_title_one_format, shown, FileJobNotificationRules.displaySourceName(target.fileName.toString())),
            getString(R.string.file_job_transfer_size_notification_text_one_format, transferred.asFileSize().formatHumanReadable(service), total.asFileSize().formatHumanReadable(service)),
            null, null,
            scaled.first,
            scaled.second,
            false, true
        )
    }

    private fun collectInputs(source: Path, prefix: String, inputs: MutableList<ZipArchiveRules.PlanEntry>, scanned: MutableList<Pair<Path, ZipArchiveRules.PlanEntry>>) {
        val attrs = Files.readAttributes(source, java8.nio.file.attribute.BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        if (attrs.isSymbolicLink) {
            inputs.add(ZipArchiveRules.PlanEntry(prefix, ZipArchiveRules.EntryKind.SYMLINK_SKIP, 0L))
            return
        }
        if (attrs.isDirectory) {
            val dirEntry = ZipArchiveRules.PlanEntry(prefix, ZipArchiveRules.EntryKind.DIRECTORY, 0L)
            inputs.add(dirEntry); scanned.add(source to dirEntry)
            val stream = Files.newDirectoryStream(source)
            try {
                for (child in stream) {
                    collectInputs(child, prefix + "/" + child.fileName.toString(), inputs, scanned)
                }
            } finally { stream.close() }
        } else {
            val fileEntry = ZipArchiveRules.PlanEntry(prefix, ZipArchiveRules.EntryKind.FILE, attrs.size())
            inputs.add(fileEntry); scanned.add(source to fileEntry)
        }
    }

    private fun throwIfInterrupted67() {
        if (Thread.interrupted()) throw InterruptedIOException()
    }
}

/** 解压 ZIP/CBZ 到当前目录（第 67 批）：跳过/覆盖/自动重命名（可应用全部），防 zip slip，取消清理半成品。 */
class ZipExtractFileJob(
    private val archiveFile: Path,
    private val targetDirectory: Path
) : FileJob() {
    // 第 158 批：解压进度通知节流（此前每条目无节流刷一发通知栏）
    private var lastExtractNotifyMillis = 0L
    // 第307批：空间复查的上次累计写入点（区间跨界判定用，初值 0）
    private var lastSpaceCheckTotal307 = 0L

    @Throws(IOException::class)
    override fun run() {
        val zipFileObj = archiveFile.toFile()
        val createdFiles = mutableListOf<File>()
        val overwrittenBackups = mutableListOf<Pair<File, File>>() // 目标 -> 备份
        var applyAll = ZipArchiveRules.ApplyAll.NONE
        var successful = false
        val backupDir = File(targetDirectory.toFile(), ".fileterminal_extract_backup_" + System.nanoTime())
        try {
            ZipFile(zipFileObj).use { zip ->
                val entries = zip.entries()
                var idx = 0
                var totalEntries = 0
                val entryList = mutableListOf<ZipEntry>()
                while (entries.hasMoreElements()) { entryList.add(entries.nextElement()); totalEntries++ }
                // 第139批：解压炸弹条目数上限（枚举阶段即拦截，不进逐条解压/冲突对话框）
                if (ZipArchiveRules.entryCountExceeded(totalEntries)) {
                    throw IOException("压缩包条目过多（超过 " + ZipArchiveRules.MAX_EXTRACT_ENTRIES + " 项），已中止解压")
                }
                var extracted = 0
                var skippedUnsafe = 0
                var writtenTotal = 0L
                for (entry in entryList) {
                    throwIfInterrupted67()
                    idx++
                    val raw = entry.name
                    val safe = ZipArchiveRules.safeExtractPath(raw)
                    if (safe == null) { skippedUnsafe++; continue }
                    val isDir = ZipArchiveRules.isDirectoryEntry(safe) || entry.isDirectory
                    val rel = safe.trim('/')
                    val targetFile = File(targetDirectory.toFile(), rel)
                    // zip slip 二次校验：规范路径必须在目标目录内
                    val canonTarget = targetFile.canonicalPath
                    val canonBase = targetDirectory.toFile().canonicalPath
                    if (!canonTarget.startsWith(canonBase + File.separator) && canonTarget != canonBase) { skippedUnsafe++; continue }
                    // 第 158 批：按 500ms 节流刷进度（此前每条目无节流，大量小条目时通知栏狂刷）
                    // 第230批：解压节流同步单调钟口径（同上）。
                    val nowMillis158 = SystemClock.elapsedRealtime()
                    if (FileJobNotificationRules.shouldPostZipNotificationMonotonic(
                            lastExtractNotifyMillis, nowMillis158, FileJobNotificationRules.ZIP_NOTIFICATION_INTERVAL_MILLIS
                        )
                    ) {
                        lastExtractNotifyMillis = nowMillis158
                        postNotification(
                            getString(R.string.file_job_extract_notification_title_one_format, FileJobNotificationRules.displaySourceName(archiveFile.fileName.toString()), FileJobNotificationRules.displaySourceName(targetDirectory.fileName.toString())),
                            FileJobNotificationRules.extractProgressText450(rel),
                            null, null, totalEntries, idx, false, true
                        )
                    }
                    if (isDir) {
                        if (!targetFile.exists()) { targetFile.mkdirs(); createdFiles.add(targetFile) }
                        continue
                    }
                    var dest = targetFile
                    val exists = dest.exists()
                    if (exists) {
                        fun diskExists(candidateRel: String): Boolean =
                            File(targetDirectory.toFile(), candidateRel.trim('/')).exists()
                        var action = ZipArchiveRules.conflictFor(rel, { diskExists(it) }, applyAll)
                        if (applyAll == ZipArchiveRules.ApplyAll.NONE) {
                            // 冲突对话框（既有 FileJobConflict 三按钮：替换/跳过/取消 + 改名 + 应用全部勾选）
                            val sourceItem = try { archiveFile.loadFileItem() } catch (e: Exception) { null }
                            val targetItem = try { targetDirectory.resolve(dest.relativeTo(targetDirectory.toFile()).path).loadFileItem() } catch (e: Exception) { null }
                            if (sourceItem != null && targetItem != null) {
                                val result = showConflictDialog(sourceItem, targetItem, CopyMoveType.EXTRACT)
                                action = when (result.action) {
                                    FileJobConflictAction.MERGE_OR_REPLACE -> ZipArchiveRules.ConflictAction.REPLACE
                                    FileJobConflictAction.SKIP -> ZipArchiveRules.ConflictAction.SKIP
                                    FileJobConflictAction.RENAME -> ZipArchiveRules.ConflictAction.RENAME
                                    FileJobConflictAction.CANCELED -> ZipArchiveRules.ConflictAction.SKIP
                                    FileJobConflictAction.CANCEL -> throw InterruptedIOException()
                                }
                                if (result.action == FileJobConflictAction.RENAME) {
                                    // 第212批：解压冲突改名原直接拼 result.name，含分隔符或穿越段可逃出目标目录，改走同口径净化后单级名
                                    val safeRenameName = extractRenameName(result.name, dest.name)
                                    if (safeRenameName != dest.name) {
                                        dest = File(dest.parentFile, safeRenameName)
                                    }
                                    // 第 109 批：改名后仍冲突须循环编号至磁盘空闲位；原实现只编号一次且未复查磁盘，可能覆盖已有文件。
                                    if (dest.exists()) {
                                        val parentDir = dest.parentFile
                                        val freeName = ZipArchiveRules.firstFreeName(dest.name) { candidate -> File(parentDir, candidate).exists() }
                                        dest = File(parentDir, freeName)
                                    }
                                }
                                if (result.isAll) {
                                    applyAll = ZipArchiveRules.applyAllFor(action, true)
                                }
                            }
                        }
                        when (action) {
                            ZipArchiveRules.ConflictAction.SKIP -> continue
                            ZipArchiveRules.ConflictAction.REPLACE -> {
                                if (!backupDir.exists()) backupDir.mkdirs()
                                val backup = File(backupDir, rel.replace('/', '_') + "_" + idx)
                                dest.copyTo(backup, overwrite = true)
                                overwrittenBackups.add(dest to backup)
                            }
                            ZipArchiveRules.ConflictAction.RENAME -> {
                                if (dest == targetFile) {
                                    // 第 109 批：统一首个空闲名（避开已创建集与磁盘已有），编号不累积、不跳过未占用编号
                                    val createdRel = takenFilesOf(targetDirectory, createdFiles)
                                    val freeRel = ZipArchiveRules.firstFreeName(rel) { candidate -> candidate in createdRel || File(targetDirectory.toFile(), candidate.trim('/')).exists() }
                                    dest = File(targetDirectory.toFile(), freeRel)
                                }
                            }
                            ZipArchiveRules.ConflictAction.NONE -> Unit
                        }
                    }
                    val parentFile = dest.parentFile
                    if (parentFile != null && !parentFile.exists()) {
                        // 记录将创建的中间目录以便取消清理
                        var p = parentFile
                        val stack = mutableListOf<File>()
                        while (p != null && !p.exists()) { stack.add(p); p = p.parentFile }
                        parentFile.mkdirs()
                        createdFiles.addAll(stack)
                    }
                    // 第212批：冲突改名后再次核规范路径仍在目标目录内（净化只保证单级语义，此为纵深复核，逃出则跳过该条目）
                    val canonDest212 = dest.canonicalPath
                    if (!canonDest212.startsWith(canonBase + File.separator) && canonDest212 != canonBase) { skippedUnsafe++; continue }
                    val isNew = !dest.exists()
                    // 第 173 批：新建目标在开写前即登记，写到一半空间不足/上限中止时由外层 catch 的 cleanupCreated 一并删除半成品（源压缩包只读不删）
                    // 第212批：改名目标为新建文件亦在此登记，中止时与半成品一并回滚删除
                    if (isNew) createdFiles.add(dest)
                    // 第307批：单条目实际写入计数（不信条目头声明），超单条上限整包中止并回滚
                    var entryWritten307 = 0L
                    zip.getInputStream(entry).use { input ->
                        val fos = FileOutputStream(dest)
                        try {
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                throwIfInterrupted67()
                                val n = input.read(buffer)
                                if (n < 0) break
                                // 第139批：按实际写入字节累计总量，超上限整包中止并回滚已解出内容（不信条目头声明）
                                entryWritten307 += n.toLong()
                                if (ZipArchiveRules.singleExceedsLimit(entryWritten307)) {
                                    throw IOException(ZipArchiveRules.extractSingleLimitMessage())
                                }
                                writtenTotal += n.toLong()
                                if (ZipArchiveRules.totalExceedsLimit(writtenTotal)) {
                                    throw IOException(ZipArchiveRules.extractTotalLimitMessage())
                                }
                                // 第 173 批：解压无整包预检（条目头大小不可信），写流中按目标卷实际可用空间中止；可用未知（负数）不判。不另做半成品清理:外层 catch 统一回滚
                                if (ZipArchiveRules.shouldCheckSpace(lastSpaceCheckTotal307, writtenTotal, ZipArchiveRules.SPACE_CHECK_INTERVAL_BYTES)) {
                                    lastSpaceCheckTotal307 = writtenTotal
                                    val avail307 = try { targetDirectory.toFile().usableSpace } catch (e: Exception) { -1L }
                                    if (FileJobSpaceRules.isSpaceInsufficient(1L, avail307)) {
                                        throw IOException(FileJobSpaceRules.insufficientSpaceMessage(writtenTotal, avail307.coerceAtLeast(0L)))
                                    }
                                }
                                fos.write(buffer, 0, n)
                            }
                        } finally { fos.close() }
                    }
                    extracted++
                    // 覆盖时已备份；成功后在整体成功时丢弃备份
                    @Suppress("UNUSED_VARIABLE") val x = idx
                }
                // 第139批：空包/全部路径不安全时整包失败并回滚（可能解出的中间目录一并清掉），
                // 避免原实现「0 项解出仍报成功」的静默假成功；用户主动跳过冲突不算失败
                // （须在 use 闭包内判定：entryList/计数器作用域为闭包内）
                val emptyMessage = ZipArchiveRules.extractEmptyMessage(totalEntries, extracted, skippedUnsafe)
                if (emptyMessage != null) {
                    throw IOException(emptyMessage)
                }
            }
            successful = true
        } catch (e: InterruptedIOException) {
            // 取消：清理本次新建文件 + 还原覆盖备份
            cleanupCreated(createdFiles)
            restoreBackups(overwrittenBackups)
            throw e
        } catch (e: IOException) {
            cleanupCreated(createdFiles)
            restoreBackups(overwrittenBackups)
            throw e
        } catch (e: Exception) {
            // 第285批：非 IO 异常（坏包 ZipException 等已归 IO，此处为运行时坏包/库异常）亦须回滚已建文件并还原备份，避免半成品残留
            cleanupCreated(createdFiles)
            restoreBackups(overwrittenBackups)
            if (e is InterruptedException) Thread.currentThread().interrupt()
            throw IOException(e.message ?: "解压失败", e)
        } finally {
            // 第212批：失败或取消时已还原备份、备份目录必须一并清理，否则覆盖恢复后的备份副本残留在目标目录（含被覆盖原件明文副本）
            try { deleteRecursively67(backupDir) } catch (e: Exception) { e.printStackTrace() }
        }
    }

    // 第212批：解压冲突改名净化委托纯逻辑入口（便于单测复算），合法单级名原样、空回退原名
    private fun extractRenameName(rawName: String?, fallbackName: String): String =
        ZipArchiveRules.safeRenameName(rawName, fallbackName)

    private fun takenFilesOf(base: Path, created: List<File>): Set<String> {
        val baseFile = base.toFile()
        val taken = mutableSetOf<String>()
        for (f in created) {
            try { taken.add(f.relativeTo(baseFile).path.replace('\\', '/')) } catch (e: Exception) { }
        }
        return taken
    }

    private fun cleanupCreated(files: List<File>) {
        // 逆序删除新建文件/目录（目录仅当为空时删除）
        for (f in files.asReversed()) {
            try {
                if (f.isDirectory) {
                    val children = f.list()
                    if (children == null || children.isEmpty()) f.delete()
                } else {
                    f.delete()
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    private fun restoreBackups(pairs: List<Pair<File, File>>) {
        for ((target, backup) in pairs.asReversed()) {
            try {
                if (backup.exists()) backup.copyTo(target, overwrite = true)
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    private fun deleteRecursively67(f: File) {
        if (!f.exists()) return
        if (f.isDirectory) {
            val children = f.listFiles()
            if (children != null) for (c in children) deleteRecursively67(c)
        }
        f.delete()
    }

    private fun throwIfInterrupted67() {
        if (Thread.interrupted()) throw InterruptedIOException()
    }
}