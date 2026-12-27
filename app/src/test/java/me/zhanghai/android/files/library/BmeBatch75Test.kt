package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.SubtitleSearch
import me.zhanghai.android.files.vault.VaultImportCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch75Test {

    @Test fun importUniqueNameNumbering() {
        // 手工核算编号（与 VaultIndex.uniqueName 同口径）：扩展名前追加 " (1)" 首个未用
        assertEquals("a.txt", VaultImportCheck.uniqueName("a.txt", emptySet()))
        assertEquals("a (1).txt", VaultImportCheck.uniqueName("a.txt", setOf("a.txt")))
        assertEquals("a (2).txt", VaultImportCheck.uniqueName("a.txt", setOf("a.txt", "a (1).txt")))
        // 无扩展名：整名作 base
        assertEquals("README (1)", VaultImportCheck.uniqueName("README", setOf("README")))
        // 首点文件（.hidden）：dot==0 不拆扩展名 -> 整名 + " (1)"
        assertEquals(".hidden (1)", VaultImportCheck.uniqueName(".hidden", setOf(".hidden")))
        // 多段名取末段扩展：archive.tar.gz -> archive.tar (1).gz
        assertEquals("archive.tar (1).gz", VaultImportCheck.uniqueName("archive.tar.gz", setOf("archive.tar.gz")))
    }

    @Test fun importCheckEmptyLargeUnsupported() {
        val existing = setOf("exists.txt", "dir1")
        // 空文件：普通文件 size==0 -> EMPTY_FILE 且跳过（两种策略一致、保留原名供展示）
        val empty = VaultImportCheck.Entry("zero.bin", 0L)
        val cEmpty = VaultImportCheck.checkAll(listOf(empty), existing, VaultImportCheck.Strategy.AUTO_RENAME).single()
        assertEquals(VaultImportCheck.Issue.EMPTY_FILE, cEmpty.issue)
        assertFalse(cEmpty.shouldImport)
        assertEquals("zero.bin", cEmpty.importName)
        // 超大：>2GiB(2147483648) 普通文件 -> TOO_LARGE 跳过；恰 2GiB 不判超大、2GiB+1 判超大
        val atLimit = VaultImportCheck.Entry("edge.bin", VaultImportCheck.MAX_FILE_BYTES)
        val over = VaultImportCheck.Entry("big.bin", VaultImportCheck.MAX_FILE_BYTES + 1L)
        assertEquals(VaultImportCheck.Issue.OK, VaultImportCheck.issueOf(atLimit, emptySet()))
        assertEquals(VaultImportCheck.Issue.TOO_LARGE, VaultImportCheck.issueOf(over, emptySet()))
        assertFalse(VaultImportCheck.checkAll(listOf(over), emptySet(), VaultImportCheck.Strategy.AUTO_RENAME).single().shouldImport)
        // 目录不判超大/空（size 给 0 亦然）；同名目录走同名策略
        val dir = VaultImportCheck.Entry("newdir", 0L, isDirectory = true)
        assertEquals(VaultImportCheck.Issue.OK, VaultImportCheck.issueOf(dir, existing))
        // 不支持：符号链接恒 UNSUPPORTED（优先于同名/超大）；空名恒 UNSUPPORTED
        val link = VaultImportCheck.Entry("exists.txt", 9999999999L, isSymlink = true)
        assertEquals(VaultImportCheck.Issue.UNSUPPORTED, VaultImportCheck.issueOf(link, existing))
        assertEquals(VaultImportCheck.Issue.UNSUPPORTED, VaultImportCheck.issueOf(VaultImportCheck.Entry("  ", 10L), emptySet()))
        // 负 size 钳 0 -> 空文件
        assertEquals(VaultImportCheck.Issue.EMPTY_FILE, VaultImportCheck.issueOf(VaultImportCheck.Entry("neg.bin", -5L), emptySet()))
        // 同名：跳过策略 importName=null 不导入；自动编号编号名导入
        val same = VaultImportCheck.Entry("exists.txt", 100L)
        val skipRes = VaultImportCheck.checkAll(listOf(same), existing, VaultImportCheck.Strategy.SKIP_SAME).single()
        assertEquals(VaultImportCheck.Issue.SAME_NAME, skipRes.issue)
        assertNull(skipRes.importName)
        assertFalse(skipRes.shouldImport)
        val autoRes = VaultImportCheck.checkAll(listOf(same), existing, VaultImportCheck.Strategy.AUTO_RENAME).single()
        assertEquals("exists (1).txt", autoRes.importName)
        assertTrue(autoRes.shouldImport)
    }

    @Test fun importMixedSummary() {
        // 手工核算混合批次：已有根名 {a.txt, b.txt}
        // 条目：a.txt(100) 同名、a.txt(200) 二次同名、c.txt(0) 空、new.bin(100) 正常、link 是符号链接不支持
        val existing = setOf("a.txt", "b.txt")
        val entries = listOf(
            VaultImportCheck.Entry("a.txt", 100L),
            VaultImportCheck.Entry("a.txt", 200L),
            VaultImportCheck.Entry("c.txt", 0L),
            VaultImportCheck.Entry("new.bin", 100L),
            VaultImportCheck.Entry("alias", 10L, isSymlink = true)
        )
        // 自动编号：a.txt->a (1).txt、第二次 a.txt->a (2).txt（同批占用推进）、c 跳过、new 导入、alias 跳过
        val auto = VaultImportCheck.checkAll(entries, existing, VaultImportCheck.Strategy.AUTO_RENAME)
        assertEquals(listOf("a (1).txt", "a (2).txt", "c.txt", "new.bin", "alias"), auto.map { it.importName })
        assertEquals(listOf(true, true, false, true, false), auto.map { it.shouldImport })
        // 跳过同名：两条 a.txt 皆跳过、c 空跳过、new 导入、alias 跳过 -> 仅 1 导入 4 跳过
        val skip = VaultImportCheck.checkAll(entries, existing, VaultImportCheck.Strategy.SKIP_SAME)
        assertEquals(listOf(false, false, false, true, false), skip.map { it.shouldImport })
        // 汇总：checkAll(自动编号) 预检跳过 2 项（c,alias）；执行 imported=2 failed=1 -> Summary(2,2,1)
        val summary = VaultImportCheck.summarize(auto, importedCount = 2, failedCount = 1)
        assertEquals(VaultImportCheck.Summary(2, 2, 1), summary)
        assertEquals("已移入 2 项；跳过 2 项；失败 1 项", summary.line())
        // 全成功无跳过失败时文案仅「已移入 N 项」
        assertEquals("已移入 3 项", VaultImportCheck.summarize(auto.filter { it.shouldImport }, 3, 0).line())
        // 空批次预检为空、汇总跳过 0
        assertEquals(emptyList<VaultImportCheck.Checked>(), VaultImportCheck.checkAll(emptyList(), existing, VaultImportCheck.Strategy.AUTO_RENAME))
        // lineOf 含问题标签与动作（展示口径）
        assertTrue(VaultImportCheck.lineOf(auto[0]).contains("同名冲突"))
        assertTrue(VaultImportCheck.lineOf(auto[2]).contains("空文件"))
    }

    @Test fun subtitleParseSearchAndBoundaries() {
        // 手工核算时间边界：SRT 00:01:02,500 = (1*60+2)*1000+500 = 62500ms；00:01:05,000 = 65000ms
        val srt = "1\n00:00:01,000 --> 00:00:04,000\nHello World\n\n2\n00:01:02,500 --> 00:01:05,000\n第二句 <b>Bold</b> 台词\n\n3\n00:02:00,000 --> 00:02:03,000\nHELLO again\n"
        val cues = SubtitleSearch.parseCues(srt, isVtt = false)
        assertEquals(3, cues.size)
        assertEquals(1000L, cues[0].startMs); assertEquals(4000L, cues[0].endMs)
        assertEquals(62500L, cues[1].startMs); assertEquals(65000L, cues[1].endMs)
        // 标签剥离：<b>Bold</b> -> Bold
        assertTrue(cues[1].text.contains("Bold"))
        assertFalse(cues[1].text.contains("<b>"))
        // 大小写不敏感包含：hello 命中 cue0(Hello World) 与 cue2(HELLO again)，不命中 cue1
        val hits = SubtitleSearch.search(cues, "hello")
        assertEquals(listOf(0, 2), hits.map { it.position })
        assertEquals(listOf(1000L, 120000L), hits.map { SubtitleSearch.seekTargetMs(it) })
        assertEquals("1:02", SubtitleSearch.formatTime(62500L))
        assertEquals("1:00:00", SubtitleSearch.formatTime(3600000L))
        assertEquals("0:00", SubtitleSearch.formatTime(0L))
        // 无结果与空关键词：均空列表
        assertEquals(emptyList<SubtitleSearch.Hit>(), SubtitleSearch.search(cues, "不存在"))
        assertEquals(emptyList<SubtitleSearch.Hit>(), SubtitleSearch.search(cues, ""))
        assertEquals(emptyList<SubtitleSearch.Hit>(), SubtitleSearch.search(cues, null))
        // 摘要：空关键词空串；有关键词含命中/总数
        assertEquals("", SubtitleSearch.resultSummary("", 0, 3))
        assertTrue(SubtitleSearch.resultSummary("hello", 2, 3).contains("命中 2/3"))
        // VTT：跳过 WEBVTT 头，MM:SS.t 与 HH:MM:SS.t 两种时间形态
        val vtt = "WEBVTT\n\n00:01.500 --> 00:04.000\nFirst line\n\n01:02:03.250 --> 01:02:05.000\nLast line\n"
        val vCues = SubtitleSearch.parseCues(vtt, isVtt = true)
        assertEquals(2, vCues.size)
        assertEquals(1500L, vCues[0].startMs) // 1*1000+500（无小时段按 MM:SS 口径：1分=60秒? 见下手工修正断言）
        // 上一断言手工复核：VTT '00:01.500' -> 分组5=00,6=01,7=500 -> 0*60+1 秒=1000+500=1500ms ✓
        assertEquals(3723250L, vCues[1].startMs) // 1*3600+2*60+3=3723秒 *1000+250
        // 不可解析时间行整块跳过、空文本空列表、无字幕判定
        assertEquals(emptyList<SubtitleSearch.Cue>(), SubtitleSearch.parseCues("", isVtt = false))
        assertFalse(SubtitleSearch.isSubtitleLoaded(""))
        assertFalse(SubtitleSearch.isSubtitleLoaded(null))
        assertTrue(SubtitleSearch.isSubtitleLoaded("x"))
        // 时间行边界：无 --> 返回 null；end<start 返回 null
        assertNull(SubtitleSearch.parseTimeLine("no arrow here", false))
        assertNull(SubtitleSearch.parseTimeLine("00:00:05,000 --> 00:00:01,000", false))
        val okRange = SubtitleSearch.parseTimeLine("00:00:01,000 --> 00:00:04,000", false) ?: longArrayOf(-1L, -1L)
        assertEquals(1000L, okRange[0]); assertEquals(4000L, okRange[1])
    }
}
