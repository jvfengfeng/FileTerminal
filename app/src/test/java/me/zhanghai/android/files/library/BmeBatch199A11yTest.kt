package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

/** 第199批：开关与进度条状态朗读纯逻辑（A11yLabels 第199批新增函数），与两处 Switch、两处进度弹窗接线同源。 */
class BmeBatch199A11yTest {

    @Test fun switchStateLabelRules() {
        // 手工复算：标签加逗号加状态；空标签只读状态；空白标签同空；真已开启、假已关闭。
        assertEquals("显示暗码，已关闭", A11yLabels.switchStateLabel("显示暗码", false))
        assertEquals("显示暗码，已开启", A11yLabels.switchStateLabel("显示暗码", true))
        assertEquals("已开启", A11yLabels.switchStateLabel("", true))
        assertEquals("已关闭", A11yLabels.switchStateLabel("   ", false))
        assertEquals("包含扩展名参与替换，已关闭", A11yLabels.switchStateLabel("包含扩展名参与替换", false))
    }

    @Test fun progressStateLabelRules() {
        // 手工复算：0f 为 0%、0.5f 乘 100 为 50%、0.999f 乘 100 为 99.9 向下取整 99%、1f 为 100%、1.2f 钳 100%、负数钳 0%。
        assertEquals("已完成 0%", A11yLabels.progressStateLabel(0f, "不确定进度"))
        assertEquals("已完成 50%", A11yLabels.progressStateLabel(0.5f, "不确定进度"))
        assertEquals("已完成 99%", A11yLabels.progressStateLabel(0.999f, "不确定进度"))
        assertEquals("已完成 100%", A11yLabels.progressStateLabel(1f, "不确定进度"))
        assertEquals("已完成 100%", A11yLabels.progressStateLabel(1.2f, "不确定进度"))
        assertEquals("已完成 0%", A11yLabels.progressStateLabel(-0.5f, "不确定进度"))
        assertEquals("不确定进度", A11yLabels.progressStateLabel(null, "不确定进度"))
        assertEquals("不确定进度", A11yLabels.progressStateLabel(null, "  不确定进度  "))
        assertEquals("", A11yLabels.progressStateLabel(null, "  "))
    }
}
