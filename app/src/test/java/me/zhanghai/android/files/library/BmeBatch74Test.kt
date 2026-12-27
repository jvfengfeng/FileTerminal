package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch74Test {

    private fun cand(path: String, name: String, size: Long) =
        LargeFileCleaner.Candidate(path, name, size, 0L)

    @Test fun typedCategoryClassification() {
        // 手工核算归类（判定顺序：安装包 -> 压缩包 -> 日志缓存扩展名 -> 截图 -> 下载大图 -> cache/log 路径段 -> 其他）
        assertEquals(TypedCleaner.Category.INSTALLER, TypedCleaner.categoryOf(cand("/sdcard/Download/app.apk", "app.apk", 10L)))
        assertEquals(TypedCleaner.Category.ARCHIVE, TypedCleaner.categoryOf(cand("/sdcard/Download/a.zip", "a.zip", 10L)))
        assertEquals(TypedCleaner.Category.ARCHIVE, TypedCleaner.categoryOf(cand("/sdcard/x.tar.gz", "x.tar.gz", 10L))) // ext=gz
        assertEquals(TypedCleaner.Category.LOG_CACHE, TypedCleaner.categoryOf(cand("/sdcard/app.log", "app.log", 10L)))
        // 截图：图片且路径含 Screenshots 段（不论大小）
        assertEquals(TypedCleaner.Category.SCREENSHOT, TypedCleaner.categoryOf(cand("/sdcard/Pictures/Screenshots/shot.png", "shot.png", 100L)))
        assertEquals(TypedCleaner.Category.SCREENSHOT, TypedCleaner.categoryOf(cand("/sdcard/Pictures/Screenshots/Screenshot_1.jpg", "Screenshot_1.jpg", 100L)))
        // 下载大图：图片 + Download 段 + >=2MiB（2*1024*1024=2097152）
        assertEquals(TypedCleaner.Category.LARGE_IMAGE, TypedCleaner.categoryOf(cand("/sdcard/Download/big.jpg", "big.jpg", 2097152L)))
        // 下载小图不归大图 -> OTHER
        assertEquals(TypedCleaner.Category.OTHER, TypedCleaner.categoryOf(cand("/sdcard/Download/small.jpg", "small.jpg", 1000L)))
        // 普通大图（非截图/下载目录）-> OTHER（分组层达阈值再改大文件组）
        assertEquals(TypedCleaner.Category.OTHER, TypedCleaner.categoryOf(cand("/sdcard/DCIM/photo.jpg", "photo.jpg", 5000000L)))
        // cache 路径段的非图片临时文件 -> 日志缓存
        assertEquals(TypedCleaner.Category.LOG_CACHE, TypedCleaner.categoryOf(cand("/sdcard/Android/cache/tempfile.bin", "tempfile.bin", 100L)))
        // 普通文件 -> OTHER；扩展名判定大小写不敏感（.APK）
        assertEquals(TypedCleaner.Category.OTHER, TypedCleaner.categoryOf(cand("/sdcard/Movies/video.mp4", "video.mp4", 100L)))
        assertEquals(TypedCleaner.Category.INSTALLER, TypedCleaner.categoryOf(cand("/sdcard/Download/APP.APK", "APP.APK", 10L)))
        // extensionOf：无点/首点/尾点 -> 空串；多点取末段
        assertEquals("", TypedCleaner.extensionOf("noext"))
        assertEquals("", TypedCleaner.extensionOf(".hidden"))
        assertEquals("", TypedCleaner.extensionOf("a."))
        assertEquals("gz", TypedCleaner.extensionOf("x.TAR.GZ"))
        assertTrue(TypedCleaner.isImageName("a.PNG"))
        assertFalse(TypedCleaner.isImageName("a.txt"))
    }

    @Test fun typedGroupsEmptyAndTotals() {
        // 手工核算分组：阈值 1000；组间按总大小降序
        // a.apk 5000(installer)；b.zip 3000(archive)+c.rar 2000(archive)=5000；d.mp4 4000(OTHER>=阈值->大文件)；e.bin 500(OTHER<阈值->其他组)
        val threshold = 1000L
        val cands = listOf(
            cand("/sdcard/Download/a.apk", "a.apk", 5000L),
            cand("/sdcard/Download/b.zip", "b.zip", 3000L),
            cand("/sdcard/x/c.rar", "c.rar", 2000L),
            cand("/sdcard/Movies/d.mp4", "d.mp4", 4000L),
            cand("/sdcard/x/e.bin", "e.bin", 500L)
        )
        val groups = TypedCleaner.groupsOf(cands, threshold)
        // 4 组：安装包5000 与 压缩包5000 同总大小按声明序（安装包在压缩包前）；大文件4000；其他500
        assertEquals(4, groups.size)
        assertEquals(TypedCleaner.Category.INSTALLER, groups[0].category)
        assertEquals(5000L, groups[0].totalBytes)
        assertEquals(TypedCleaner.Category.ARCHIVE, groups[1].category)
        assertEquals(5000L, groups[1].totalBytes)
        assertEquals(2, groups[1].count)
        assertEquals(TypedCleaner.Category.LARGE_FILE, groups[2].category)
        assertEquals(4000L, groups[2].totalBytes)
        assertEquals(TypedCleaner.Category.OTHER, groups[3].category)
        assertEquals(500L, groups[3].totalBytes)
        // 组内大小降序：压缩包 [b.zip3000, c.rar2000]
        assertEquals(listOf("b.zip", "c.rar"), groups[1].candidates.map { it.name })
        // 空组/空输入 -> 空列表
        assertEquals(emptyList<TypedCleaner.Group>(), TypedCleaner.groupsOf(emptyList(), threshold))
        // 选中总大小：仅统计候选内路径（缺失路径计 0、负 size 钳 0）
        val picked = setOf("/sdcard/Download/a.apk", "/sdcard/x/c.rar", "/missing")
        assertEquals(7000L, TypedCleaner.selectedTotal(cands, picked)) // 5000+2000
        assertEquals(0L, TypedCleaner.selectedTotal(cands, emptySet()))
        assertEquals(5000L, TypedCleaner.selectedTotal(cands, setOf("/sdcard/Download/a.apk")))
        // 整组路径：压缩包整组 = {b.zip 路径, c.rar 路径}
        assertEquals(setOf("/sdcard/Download/b.zip", "/sdcard/x/c.rar"), TypedCleaner.groupPaths(groups[1]))
        // 组摘要含类别名与计数；总览行含已选与共组数
        assertTrue(TypedCleaner.groupSummary(groups[1], picked).contains("压缩包"))
        assertTrue(TypedCleaner.summaryLine(groups, picked, cands).contains("已选 2 项"))
        assertTrue(TypedCleaner.summaryLine(groups, picked, cands).contains("共 4 组"))
    }

    @Test fun mangaSpeedZeroAndNormal() {
        // 手工核算（页速 = spentMs/1000/已读页，钳 [1,600]；剩余秒 = ceil(剩余页*页速）；剩余分钟向上取整）
        // 零页/无样本：已读 0 或 spent 0 -> 页速 null、摘要空串
        assertNull(MangaPageSpeed.secPerPageOf(60000L, 0L, 100L))
        assertNull(MangaPageSpeed.secPerPageOf(0L, 10L, 100L))
        assertEquals("", MangaPageSpeed.summaryLine(MangaPageSpeed.statsOf(60000L, 0L, 100L)))
        // total<=0：不可估算剩余、摘要空串、finished=false
        val noTotal = MangaPageSpeed.statsOf(60000L, 10L, 0L)
        assertEquals(0L, noTotal.remainingPages)
        assertNull(noTotal.remainingSeconds)
        assertFalse(noTotal.finished)
        assertEquals("", MangaPageSpeed.summaryLine(noTotal))
        // 正常：spent 120000ms(2分钟)、已读 10 页、总 110 页 -> 页速 120/10=12 秒/页；剩余 100 页 -> 1200 秒=20 分钟
        val stats = MangaPageSpeed.statsOf(120000L, 10L, 110L)
        assertEquals(12.0, stats.secPerPage ?: -1.0, 0.001)
        assertEquals(100L, stats.remainingPages)
        assertEquals(1200L, stats.remainingSeconds ?: -1L)
        val line = MangaPageSpeed.summaryLine(stats)
        assertTrue(line.contains("已读 2分钟"))
        assertTrue(line.contains("平均约 12 秒/页"))
        assertTrue(line.contains("预计剩余 约 20 分钟"))
        assertFalse(stats.finished)
        // spentLine：formatSpent 口径（秒<60「X秒」、<3600「X分钟」、余「X小时Y分」）；0 -> 空串
        assertEquals("", MangaPageSpeed.spentLine(0L))
        assertEquals("45秒", MangaPageSpeed.spentLine(45000L))
        assertEquals("2分钟", MangaPageSpeed.spentLine(120000L))
        assertEquals("1小时5分", MangaPageSpeed.spentLine(3900000L)) // 3900 秒 = 1 小时 5 分
        assertEquals("", MangaPageSpeed.speedLine(null))
        assertEquals("平均约 3 秒/页", MangaPageSpeed.speedLine(2.2)) // ceil 2.2 -> 3
    }

    @Test fun mangaSpeedFinishedAndClamps() {
        // 已读完：value>=total -> finished、剩余 0 秒、摘要「已读完」起头
        val done = MangaPageSpeed.statsOf(600000L, 110L, 110L)
        assertTrue(done.finished)
        assertEquals(0L, done.remainingPages)
        assertEquals(0L, done.remainingSeconds ?: -1L)
        assertTrue(MangaPageSpeed.summaryLine(done).startsWith("已读完"))
        assertTrue(MangaPageSpeed.summaryLine(done).contains("10分钟")) // 600000ms=600秒=10分钟
        // 超读钳制：已读 999 页钳到 total 110 -> 仍已读完
        assertEquals(110L, MangaPageSpeed.clampReadPages(999L, 110L))
        assertTrue(MangaPageSpeed.isFinished(999L, 110L))
        // 页速钳制下限：spent 1000ms、已读 100 页 -> 原始 0.01 秒/页 -> 钳 1.0
        assertEquals(1.0, MangaPageSpeed.secPerPageOf(1000L, 100L, 200L) ?: -1.0, 0.001)
        // 页速钳制上限：spent 3600000ms(1小时)、已读 1 页 -> 原始 3600 秒/页 -> 钳 600.0；剩余 199 页 -> ceil(199*600)=119400 秒
        assertEquals(600.0, MangaPageSpeed.secPerPageOf(3600000L, 1L, 200L) ?: -1.0, 0.001)
        assertEquals(119400L, MangaPageSpeed.remainingSecondsOf(3600000L, 1L, 200L) ?: -1L)
        // 负值钳制：负 spent -> 0 无样本；负已读 -> 0；负 total -> 0
        assertNull(MangaPageSpeed.secPerPageOf(-5000L, 10L, 100L))
        assertEquals(0L, MangaPageSpeed.clampReadPages(-3L, 100L))
        assertEquals(0L, MangaPageSpeed.clampTotal(-1L))
        assertEquals(0L, MangaPageSpeed.clampSpentMs(-1L))
        assertFalse(MangaPageSpeed.isFinished(0L, 0L))
        // 剩余向上取整（秒）：剩余 1 页、页速 12.0 -> 12 秒；剩余分钟 ceil(12/60)=1 分钟「约 1 分钟」
        val nearly = MangaPageSpeed.statsOf(120000L, 10L, 11L)
        assertEquals(1L, nearly.remainingPages)
        assertEquals(12L, nearly.remainingSeconds ?: -1L)
        assertTrue(MangaPageSpeed.summaryLine(nearly).contains("预计剩余 约 1 分钟"))
    }
}
