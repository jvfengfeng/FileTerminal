/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filejob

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

    fun runOn(service: FileJobService) {
        this.service = service
        try {
            run()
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
            service.notificationManager.cancel(id)
        }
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
