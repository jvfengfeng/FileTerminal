package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch458ImportScanUiTest {

    @Test fun scanProgressLine458Rules() {
        // 扫描中：沿用第410批口径（含 0 首批）
        assertEquals(
            "正在查找小说文件… 已扫描 0 个目录，找到 0 项",
            DialogText.scanProgressLine458("小说", 0, 0, loading = true, cancelled = false)
        )
        assertEquals(
            "正在查找漫画文件… 已扫描 150 个目录，找到 12 项",
            DialogText.scanProgressLine458("漫画", 150, 12, loading = true, cancelled = false)
        )
        // 结束未取消：只报已扫描与找到项，不报正在查找
        assertEquals(
            "已扫描 150 个目录，找到 12 项",
            DialogText.scanProgressLine458("漫画", 150, 12, loading = false, cancelled = false)
        )
        // 结束未取消且无计数：回空串不占行（空态与列表态由既有文案承载）
        assertEquals(
            "",
            DialogText.scanProgressLine458("小说", 0, 0, loading = false, cancelled = false)
        )
        // 取消后结束：进度行回空，与已取消状态行不双报
        assertEquals(
            "",
            DialogText.scanProgressLine458("小说", 40, 3, loading = false, cancelled = true)
        )
        // 负值钳零：扫描中负目录归零，结束全零归空串
        assertEquals(
            "正在查找视频文件… 已扫描 0 个目录，找到 0 项",
            DialogText.scanProgressLine458("视频", -5, -1, loading = true, cancelled = false)
        )
        assertEquals(
            "",
            DialogText.scanProgressLine458("视频", -5, -1, loading = false, cancelled = false)
        )
    }

    @Test fun importSelectedLine458Rules() {
        assertEquals("已选 3 / 10 项", DialogText.importSelectedLine458(3, 10))
        assertEquals("已选 0 / 10 项", DialogText.importSelectedLine458(0, 10))
        assertEquals("已选 10 / 10 项", DialogText.importSelectedLine458(99, 10))
        assertEquals("已选 0 / 10 项", DialogText.importSelectedLine458(-2, 10))
        assertEquals("", DialogText.importSelectedLine458(0, 0))
        assertEquals("", DialogText.importSelectedLine458(5, -3))
    }

    @Test fun importResultLine458Rules() {
        assertEquals("新建 3 项，跳过已存在 2 项", DialogText.importResultLine458(3, 2))
        assertEquals("新建 3 项", DialogText.importResultLine458(3, 0))
        assertEquals("跳过已存在 2 项", DialogText.importResultLine458(0, 2))
        assertEquals("未加入任何项", DialogText.importResultLine458(0, 0))
        assertEquals("未加入任何项", DialogText.importResultLine458(-1, -2))
    }
}
