package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第553批：文件任务通知与进度界面 UI 复查纯逻辑（手工核算）。
// 1) transferPercentText553：单文件正文尾百分比（四舍五入、总量非正 0%、超总量钳满、负已传归零）。
// 2) completion553/title553：成功发完成留痕、中断/异常不发、空种类不发、标题只含种类词不含文件名。
// 既有口径回归：250 多文件正文尾名去重、361 钳制/单调/标题总数、296 进度钳制、438 错误名截断、346 异常详情钳制。
class BmeBatch553FileJobNotifyUiTest {

    @Test fun transferPercentText553() {
        // 手工核算（四舍五入 (done*100+total/2)/total）：40/100=40%；1/3=33.33->33；2/3=66.67->67；1/8=12.5->13
        assertEquals("40%", FileJobNotificationRules.transferPercentText(100L, 40L))
        assertEquals("33%", FileJobNotificationRules.transferPercentText(3L, 1L))
        assertEquals("67%", FileJobNotificationRules.transferPercentText(3L, 2L))
        assertEquals("13%", FileJobNotificationRules.transferPercentText(8L, 1L))
        assertEquals("0%", FileJobNotificationRules.transferPercentText(100L, 0L))
        assertEquals("100%", FileJobNotificationRules.transferPercentText(100L, 100L))
        // 超总量钳满、负已传归零、总量非正回 0%（负总量/零总量，不除零）
        assertEquals("100%", FileJobNotificationRules.transferPercentText(100L, 150L))
        assertEquals("0%", FileJobNotificationRules.transferPercentText(100L, -3L))
        assertEquals("0%", FileJobNotificationRules.transferPercentText(0L, 0L))
        assertEquals("0%", FileJobNotificationRules.transferPercentText(0L, 50L))
        assertEquals("0%", FileJobNotificationRules.transferPercentText(-5L, 3L))
        // 大字节无溢出纳秒级：2GiB/4GiB=50%
        assertEquals("50%", FileJobNotificationRules.transferPercentText(4294967296L, 2147483648L))
    }

    @Test fun completion553() {
        // 成功+种类 -> Notify（标题「种类已完成」）；中断/异常(succeeded=false) -> None；空种类 -> None
        assertEquals(FileJobNotificationRules.Completion553.Notify("复制"), FileJobNotificationRules.completion553(true, "复制"))
        assertEquals("复制已完成", FileJobNotificationRules.completionTitle553(FileJobNotificationRules.completion553(true, "复制")))
        assertEquals(FileJobNotificationRules.Completion553.Notify("复制"), FileJobNotificationRules.completion553(true, "  复制  "))
        assertEquals(FileJobNotificationRules.Completion553.None, FileJobNotificationRules.completion553(false, "复制"))
        assertEquals(FileJobNotificationRules.Completion553.None, FileJobNotificationRules.completion553(true, ""))
        assertEquals(FileJobNotificationRules.Completion553.None, FileJobNotificationRules.completion553(true, null))
        assertEquals(FileJobNotificationRules.Completion553.None, FileJobNotificationRules.completion553(true, "   "))
        assertEquals("", FileJobNotificationRules.completionTitle553(FileJobNotificationRules.Completion553.None))
        // 标题只含种类词与完成词，不含任何文件名片段（锁屏 PRIVATE 亦不露名）
        val title553 = FileJobNotificationRules.completionTitle553(FileJobNotificationRules.completion553(true, "压缩"))
        assertEquals("压缩已完成", title553)
        assertTrue(title553.endsWith("已完成"))
    }

    @Test fun regression250_361_296_438_346() {
        // 250：多文件正文只报尾段名、单文件回空（553 百分比只加单文件字节正文，不改多文件口径）
        assertEquals("b.txt", FileJobNotificationRules.multiFileProgressText("dir/b.txt", 3, 1))
        assertEquals("", FileJobNotificationRules.multiFileProgressText("a.txt", 1, 0))
        // 361：已传钳制与计数/字节单调、标题总数防回退不变
        assertEquals(Pair(40L, 100L), FileJobNotificationRules.clampedByteText(100L, 40L))
        assertEquals(Pair(100, 50), FileJobNotificationRules.byteProgressMonotonic(100L, 40L, 50))
        assertEquals(Pair(100, 100), FileJobNotificationRules.byteProgressMonotonic(100L, 40L, 200))
        assertEquals(10, FileJobNotificationRules.transferTitleTotal(10, 9))
        assertEquals(10, FileJobNotificationRules.transferTitleTotal(9, 10))
        assertEquals(0, FileJobNotificationRules.transferTitleTotal(-1, -2))
        // 296：进度钳制不变
        assertEquals(Pair(100, 100), FileJobNotificationRules.clampedProgress(100L, 150L))
        assertEquals(50, FileJobNotificationRules.monotonicProgress(50, 30))
        // 438：错误对话框文件名二十八字截断保扩展不变
        assertEquals("a.txt", FileJobNotificationRules.errorDisplayName438("a.txt"))
        assertEquals("", FileJobNotificationRules.errorDisplayName438(null))
        // 346：异常详情 120 字首尾省略不变；结构化反馈判定不变（失败 Toast 口径）
        assertEquals(120, FileJobNotificationRules.jobErrorDetail346("x".repeat(200)).length)
        assertEquals("短串", FileJobNotificationRules.jobErrorDetail346("  短串  "))
        assertTrue(FileJobNotificationRules.isStructuredFeedback("文件任务失败，请稍后重试"))
    }
}
