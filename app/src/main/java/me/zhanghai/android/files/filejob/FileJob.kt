/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filejob

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import me.zhanghai.android.files.R
import me.zhanghai.android.files.library.ErrorMessageRules
import me.zhanghai.android.files.util.showToast
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.atomic.AtomicInteger

abstract class FileJob {
    // 第 158 批：序号原子递增分配任务编号（随机数概率撞号会让两任务共用同一通知 id 互相覆盖、取消误伤）
    val id = nextJobId()


    internal lateinit var service: FileJobService
        private set

    // 第553批：完成提醒任务种类标签（子类覆盖，默认空回不发完成留痕，见 FileJobNotificationRules.completion553）
    open val completionKindLabel553: String? = null

    fun runOn(service: FileJobService) {
        this.service = service
        var succeeded553 = false
        try {
            run()
            succeeded553 = true
            // TODO: Toast
        } catch (e: InterruptedIOException) {
            // TODO
            e.printStackTrace()
        } catch (e: Exception) {
            e.printStackTrace()
            // 第 158 批：失败走结构化中文口径（原直接弹裸英文异常串，且通知被拒时任务反馈只剩这一路径更须可读）
            val feedback = ErrorMessageRules.describeFailure("文件任务", null, e)
            service.showToast(if (FileJobNotificationRules.isStructuredFeedback(feedback)) feedback else "文件任务失败，请稍后重试")
        } finally {
            // 第553批：正常结束发可下滑关闭的完成通知留痕后再撤进度通知（中断/异常不发，失败仍走上方结构化 Toast）
            try {
                val completion553 = FileJobNotificationRules.completion553(succeeded553, completionKindLabel553)
                if (completion553 is FileJobNotificationRules.Completion553.Notify) {
                    postCompletionNotification553(FileJobNotificationRules.completionTitle553(completion553))
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            service.notificationManager.cancel(id)
        }
    }

    private fun postCompletionNotification553(title: String) {
        if (title.isBlank()) return
        val context553: Context = service
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel553 = NotificationChannel("file_job_done", "文件任务完成提醒", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            }
            runCatching {
                (context553.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel553)
            }
        }
        val notification553 = NotificationCompat.Builder(context553, "file_job_done").apply {
            setSmallIcon(R.drawable.notification_icon)
            setContentTitle(title)
            setContentText("任务已完成，可在通知栏下滑关闭")
            setOngoing(false)
            setAutoCancel(true)
            setCategory(NotificationCompat.CATEGORY_STATUS)
            priority = NotificationCompat.PRIORITY_LOW
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            }
        }.build()
        runCatching { NotificationManagerCompat.from(context553).notify(id + 100000, notification553) }
    }

    @Throws(IOException::class)
    protected abstract fun run()

    companion object {
        private val jobIdCounter = AtomicInteger(1)

        // 从 1 起递增、跳过 0（ForegroundNotificationManager 以 0 表示无前台任务），溢出后从 1 重绕
        private fun nextJobId(): Int {
            val candidate = jobIdCounter.getAndIncrement()
            return if (candidate > 0) candidate else {
                jobIdCounter.set(2)
                1
            }
        }
    }
}
