/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filejob

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.annotation.MainThread
import java8.nio.file.Path
import me.zhanghai.android.files.file.MimeType
import me.zhanghai.android.files.provider.common.PosixFileModeBit
import me.zhanghai.android.files.provider.common.PosixGroup
import me.zhanghai.android.files.provider.common.PosixUser
import me.zhanghai.android.files.util.ForegroundNotificationManager
import me.zhanghai.android.files.util.WakeWifiLock
import me.zhanghai.android.files.util.removeFirst
import java.util.concurrent.Executors
import java.util.concurrent.Future

class FileJobService : Service() {
    private lateinit var wakeWifiLock: WakeWifiLock

    internal lateinit var notificationManager: ForegroundNotificationManager
        private set

    private val executorService = Executors.newCachedThreadPool()

    private val runningJobs = mutableMapOf<FileJob, Future<*>>()

    override fun onCreate() {
        super.onCreate()

        wakeWifiLock = WakeWifiLock(FileJobService::class.java.simpleName)
        notificationManager = ForegroundNotificationManager(this)
        instance = this

        while (pendingJobs.isNotEmpty()) {
            startJob(pendingJobs.removeFirst())
        }
    }

    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 第185批：空意图重建且无在跑任务不粘性拉起（防后台被杀后空服务反复耗电）；有明确启动意图或有任务保持粘性续跑。
        val mode = BackgroundPowerRules.restartedServiceMode(intent != null, jobCount)
        return if (mode == 1) START_STICKY else START_NOT_STICKY
    }

    private val jobCount: Int
        get() = synchronized(runningJobs) { runningJobs.size }

    private fun startJob(job: FileJob) {
        // Synchronize on runningJobs to prevent a job from removing itself before being added.
        synchronized(runningJobs) {
            val future = executorService.submit {
                job.runOn(this)
                synchronized(runningJobs) {
                    runningJobs.remove(job)
                    updateWakeWifiLockLocked()
                    // 第185批：最后一个任务结束即停服务并释放前台通知，避免空服务与唤醒锁后台空转耗电（新增任务会重新拉起）。
                    if (runningJobs.isEmpty()) {
                        stopSelf()
                    }
                }
            }
            runningJobs[job] = future
            updateWakeWifiLockLocked()
        }
    }

    private fun cancelJob(id: Int) {
        synchronized(runningJobs) {
            // 第185批：取消必须在移除运行登记前先取消底层 Future（原先只摘登记未取消，任务实际继续跑且无法再取消，唤醒锁在无登记后误释放）。
            val removedEntry = runningJobs.entries.firstOrNull { it.key.id == id }
            if (removedEntry != null) {
                runningJobs.remove(removedEntry.key)
                removedEntry.value.cancel(true)
            }
            updateWakeWifiLockLocked()
            if (runningJobs.isEmpty()) {
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()

        instance = null

        synchronized(runningJobs) {
            while (runningJobs.isNotEmpty()) {
                runningJobs.removeFirst().value.cancel(true)
            }
            updateWakeWifiLockLocked()
        }
    }

    // Synchronize on runningJobs to avoid the potential race condition that the lock is
    // acquired after all jobs are finished in a very short time.
    private fun updateWakeWifiLockLocked() {
        wakeWifiLock.isAcquired = jobCount > 0
    }

    companion object {
        private var instance: FileJobService? = null

        private val pendingJobs = mutableListOf<FileJob>()

        val runningJobCount: Int
            @MainThread
            get() = instance?.jobCount ?: 0

        @MainThread
        private fun startJob(job: FileJob, context: Context) {
            val instance = instance
            if (instance != null) {
                instance.startJob(job)
            } else {
                pendingJobs.add(job)
                // 第230批：Android 8 起后台启动须走 startForegroundService 满足前台服务时限（原 startService 在
                // 后台会被系统拒绝 IllegalStateException）；此处 try 降级普通 startService 兜底老系统/已前台进程。
                // 通知权限拒绝时 startForeground 仍可发出，系统通知由系统吸收，任务照跑（降级口径见 FileJobNotificationRules）。
                try {
                    if (FileJobNotificationRules.shouldStartForegroundService(android.os.Build.VERSION.SDK_INT)) {
                        context.startForegroundService(Intent(context, FileJobService::class.java))
                    } else {
                        context.startService(Intent(context, FileJobService::class.java))
                    }
                } catch (e: Exception) {
                    runCatching { context.startService(Intent(context, FileJobService::class.java)) }
                }
            }
        }

        fun archive(
            sources: List<Path>,
            archiveFile: Path,
            format: Int,
            filter: Int,
            password: String?,
            context: Context
        ) {
            startJob(ArchiveFileJob(sources, archiveFile, format, filter, password), context)
        }

        /** 第 67 批：本地文件压缩为 ZIP（专用 Job，含进度/取消/重名编号）。 */
        fun compressToZip(sources: List<Path>, archiveFile: Path, context: Context) {
            startJob(ZipCompressFileJob(sources, archiveFile), context)
        }

        /** 第 67 批：解压 ZIP/CBZ 到当前目录（冲突处理 + zip slip 防护 + 取消清理）。 */
        fun extractZipHere(archiveFile: Path, targetDirectory: Path, context: Context) {
            startJob(ZipExtractFileJob(archiveFile, targetDirectory), context)
        }

        fun copy(sources: List<Path>, targetDirectory: Path, context: Context) {
            startJob(CopyFileJob(sources, targetDirectory), context)
        }

        fun create(path: Path, createDirectory: Boolean, context: Context) {
            startJob(CreateFileJob(path, createDirectory), context)
        }

        fun delete(paths: List<Path>, context: Context) {
            startJob(DeleteFileJob(paths), context)
        }

        /** 本地删除默认移入回收站（第 58 批）；非本地路径在 Job 内回退彻底删。 */
        fun trash(paths: List<Path>, context: Context) {
            startJob(TrashFileJob(paths), context)
        }

        fun move(sources: List<Path>, targetDirectory: Path, context: Context) {
            startJob(MoveFileJob(sources, targetDirectory), context)
        }

        fun installApk(file: Path, context: Context) {
            startJob(InstallApkJob(file), context)
        }

        fun open(file: Path, mimeType: MimeType, withChooser: Boolean, context: Context) {
            startJob(OpenFileJob(file, mimeType, withChooser), context)
        }

        fun rename(path: Path, newName: String, context: Context) {
            startJob(RenameFileJob(path, newName), context)
        }

        fun restoreSeLinuxContext(path: Path, recursive: Boolean, context: Context) {
            startJob(RestoreFileSeLinuxContextJob(path, recursive), context)
        }

        fun setGroup(path: Path, group: PosixGroup, recursive: Boolean, context: Context) {
            startJob(SetFileGroupJob(path, group, recursive), context)
        }

        fun setMode(
            path: Path,
            mode: Set<PosixFileModeBit>,
            recursive: Boolean,
            uppercaseX: Boolean,
            context: Context
        ) {
            startJob(SetFileModeJob(path, mode, recursive, uppercaseX), context)
        }

        fun setOwner(path: Path, owner: PosixUser, recursive: Boolean, context: Context) {
            startJob(SetFileOwnerJob(path, owner, recursive), context)
        }

        fun setSeLinuxContext(
            path: Path,
            seLinuxContext: String,
            recursive: Boolean,
            context: Context
        ) {
            startJob(SetFileSeLinuxContextJob(path, seLinuxContext, recursive), context)
        }

        fun write(
            file: Path,
            content: ByteArray,
            context: Context,
            listener: ((Boolean) -> Unit)?
        ) {
            startJob(WriteFileJob(file, content, listener), context)
        }

        @MainThread
        fun cancelJob(id: Int) {
            pendingJobs.removeFirst { it.id == id }
            instance?.cancelJob(id)
        }
    }
}
