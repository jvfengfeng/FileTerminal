/*
 * 内置小说阅读器：支持 TXT / EPUB（本地文件或保险箱节点），滚动阅读 + 目录 + 字号/行距/字体/背景
 * + 听书（系统 TTS）+ 分组 + 阅读进度记忆。
 */

package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.A11yLabels
import me.zhanghai.android.files.util.copyText
import me.zhanghai.android.files.reader.BookLoader
import me.zhanghai.android.files.reader.ChapterFilter
import me.zhanghai.android.files.reader.ChapterProgress
import me.zhanghai.android.files.reader.FullTextSearch
import me.zhanghai.android.files.viewer.text.TextEncodingRules
import me.zhanghai.android.files.reader.Book
import me.zhanghai.android.files.reader.ReaderBounds
import me.zhanghai.android.files.core.content.ContentStores
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.media.AudioManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.text.input.TextFieldValue
import me.zhanghai.android.files.ui.ImeConfirmPolicy
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.app.AppActivity
import me.zhanghai.android.files.ui.media.GroupPickerDialog
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.library.MediaLibraryQuery
import me.zhanghai.android.files.library.ResponsiveLayout
import me.zhanghai.android.files.library.DisplayScaleRules
import me.zhanghai.android.files.library.NovelBookmark
import me.zhanghai.android.files.library.BookmarkExport
import me.zhanghai.android.files.library.ChapterCatalogExport
import me.zhanghai.android.files.library.ReadingTimeEstimate
import me.zhanghai.android.files.library.ChapterWordCount
import me.zhanghai.android.files.ui.reader.ReadingSpeed
import me.zhanghai.android.files.library.EntryNotes
import me.zhanghai.android.files.library.NovelBookmarks
import me.zhanghai.android.files.library.NovelBookmarkNote
import me.zhanghai.android.files.library.NovelHighlightNotes
import me.zhanghai.android.files.library.ViewerForegroundTime
import me.zhanghai.android.files.core.ui.AppTheme
import java.util.Locale

class NovelReaderActivity : AppActivity() {
    companion object {
        private const val EXTRA_KEY = "novel_key"
        private const val EXTRA_NAME = "novel_name"

        fun createVaultIntent(context: Context, nodeId: String, name: String): Intent =
            Intent(context, NovelReaderActivity::class.java)
                .putExtra(EXTRA_KEY, "v:$nodeId")
                .putExtra(EXTRA_NAME, name)

        fun createLocalIntent(context: Context, absolutePath: String, name: String): Intent =
            Intent(context, NovelReaderActivity::class.java)
                .putExtra(EXTRA_KEY, "f:$absolutePath")
                .putExtra(EXTRA_NAME, name)
    }

    private var isVault = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = intent.getStringExtra(EXTRA_KEY) ?: run { finish(); return }
        val name = intent.getStringExtra(EXTRA_NAME) ?: key.substringAfterLast('/')
        isVault = key.startsWith("v:")
        if (isVault) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContent {
            AppTheme {
                NovelReaderRoot(key = key, name = name, onExit = { finish() })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (isVault) ContentStores.vault?.onVaultUiStarted()
    }

    override fun onStop() {
        super.onStop()
        if (isVault) ContentStores.vault?.onVaultUiStopped()
    }
}

private class ReaderPalette(val background: Color, val text: Color, val title: Color)

private val READER_THEMES = listOf(
    "纸白" to ReaderPalette(Color(0xFFFAF7F2), Color(0xFF2B2B2B), Color(0xFF8A6A3B)),
    "护眼" to ReaderPalette(Color(0xFFCCE8CF), Color(0xFF233325), Color(0xFF2F5A3A)),
    "羊皮纸" to ReaderPalette(Color(0xFFF2E3C6), Color(0xFF4A3927), Color(0xFF7A4E26)),
    "夜间" to ReaderPalette(Color(0xFF1E1E22), Color(0xFFC9C9CE), Color(0xFFA8A8C8)),
    "纯黑" to ReaderPalette(Color(0xFF000000), Color(0xFFB8B8B8), Color(0xFF9A9AC0))
)

private val FONT_OPTIONS = listOf("默认" to FontFamily.Default, "衬线" to FontFamily.Serif, "无衬线" to FontFamily.SansSerif)
/** 第144批：小说阅读器字号/行距/字体恢复钳制纯逻辑（与界面步进上限同口径：字号 12..32、行距 1.2..2.4、字体下标 0..FONT_OPTIONS.size-1）。
 *  界面步进本已钳制，但存量裸读三键无恢复钳制：旧版本/损坏存量写超限值时章节页与设置行显示不一致。恢复时先钳到合法区。 */
object NovelReaderSettings {
    const val DEFAULT_FONT_SIZE_SP = 18f
    const val MIN_FONT_SIZE_SP = 12f
    const val MAX_FONT_SIZE_SP = 32f
    const val DEFAULT_LINE_SPACING = 1.7f
    const val MIN_LINE_SPACING = 1.2f
    const val MAX_LINE_SPACING = 2.4f
    const val DEFAULT_FONT_OPTION = 0

    fun restoreFontSize(raw: Float): Float =
        if (raw.isNaN() || raw.isInfinite()) DEFAULT_FONT_SIZE_SP else raw.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)

    fun restoreLineSpacing(raw: Float): Float =
        if (raw.isNaN() || raw.isInfinite()) DEFAULT_LINE_SPACING else raw.coerceIn(MIN_LINE_SPACING, MAX_LINE_SPACING)

    fun restoreFontOption(raw: Int, optionCount: Int): Int =
        if (raw in 0 until optionCount.coerceAtLeast(1)) raw else DEFAULT_FONT_OPTION
}

@Composable
private fun NovelReaderRoot(key: String, name: String, onExit: () -> Unit) {
    val context = LocalContext.current
    val activity = context as Activity
    val unlocked by ContentStores.vaultOrThrow.unlocked.collectAsStateWithLifecycle()
    // 第569批：本会话曾解锁标记（同 558 播放器与 501 标题口径）——冷启动未解锁不得误报自动上锁
    var everUnlocked569 by remember { mutableStateOf(false) }
    LaunchedEffect(unlocked) { if (unlocked) everUnlocked569 = true }
    if (key.startsWith("v:") && !unlocked) {
        // 第569批：锁定退出 Toast 取真实两参（曾解锁分档回自动/已上锁句），不再硬编码恒报自动上锁
        val lockedToast420 = me.zhanghai.android.files.vault.PasscodeInputRules.vaultLockedExitToast569(true, everUnlocked569)
        LaunchedEffect(Unit) { if (lockedToast420.isNotEmpty()) { android.widget.Toast.makeText(context, lockedToast420, android.widget.Toast.LENGTH_SHORT).show() }; onExit() }
        return
    }

    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    // 第194批：系统剪贴板敏感复制所需 Context 与系统管理器（组合层先声明，回调内只用局部变量）
    val systemClipboardContext = androidx.compose.ui.platform.LocalContext.current
    val systemClipboardManager = me.zhanghai.android.files.app.clipboardManager
    var hintText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hintText) { if (hintText != null) { delay(2500); hintText = null } }
    var book by remember { mutableStateOf<Book?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var chapterIndex by remember { mutableStateOf(0) }
    var restoring by remember { mutableStateOf(true) }

    // 阅读设置（持久化在 reader_prefs）
    val prefs = remember { context.applicationContext.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE) }
    var fontSize by remember { mutableStateOf(NovelReaderSettings.restoreFontSize(prefs.getFloat("font_size", NovelReaderSettings.DEFAULT_FONT_SIZE_SP))) }
    var lineSpacing by remember { mutableStateOf(NovelReaderSettings.restoreLineSpacing(prefs.getFloat("line_spacing", NovelReaderSettings.DEFAULT_LINE_SPACING))) }
    var letterSpacingIndex by remember { mutableStateOf(LetterSpacing.restoreIndex(prefs.getInt(LetterSpacing.PREF_KEY, LetterSpacing.DEFAULT_INDEX))) }
    var paragraphSpacingIndex by remember { mutableStateOf(ParagraphSpacing.restoreIndex(prefs.getInt(ParagraphSpacing.PREF_KEY, ParagraphSpacing.DEFAULT_INDEX))) }
    var firstLineIndent by remember { mutableStateOf(FirstLineIndent.restore(prefs.contains(FirstLineIndent.PREF_KEY), prefs.getBoolean(FirstLineIndent.PREF_KEY, false))) }
    var sideMarginIndex by remember { mutableStateOf(NovelSideMargin.restoreIndex(prefs.getInt(NovelSideMargin.PREF_KEY, NovelSideMargin.DEFAULT_INDEX))) }
    var brightnessIndex by remember { mutableStateOf(ReaderBrightness.restoreIndex(prefs.getInt(ReaderBrightness.PREF_KEY, ReaderBrightness.DEFAULT_INDEX))) }
    var readingSpeedIndex by remember { mutableStateOf(ReadingSpeed.restoreIndex(prefs.getInt(ReadingSpeed.PREF_KEY, ReadingSpeed.DEFAULT_INDEX))) }
    var fontOption by remember { mutableStateOf(NovelReaderSettings.restoreFontOption(prefs.getInt("font_option", NovelReaderSettings.DEFAULT_FONT_OPTION), FONT_OPTIONS.size)) }
    var fontWeightIndex by remember { mutableStateOf(NovelFontWeight.restoreIndex(prefs.getInt(NovelFontWeight.PREF_KEY, NovelFontWeight.DEFAULT_INDEX))) }
    var tocFontSizeIndex by remember { mutableStateOf(TocFontSize.restoreIndex(prefs.getInt("toc_font_size_index", TocFontSize.DEFAULT_INDEX))) }
    var tocRowHeightIndex by remember { mutableStateOf(TocRowHeight.restoreIndex(prefs.getInt(TocRowHeight.PREF_KEY, TocRowHeight.DEFAULT_INDEX))) }
    var barFontSizeIndex by remember { mutableStateOf(NovelBarFontSize.restoreIndex(prefs.getInt(NovelBarFontSize.PREF_KEY, NovelBarFontSize.DEFAULT_INDEX))) }
    var topBarFontSizeIndex by remember { mutableStateOf(NovelTopBarFontSize.restoreIndex(prefs.getInt(NovelTopBarFontSize.PREF_KEY, NovelTopBarFontSize.DEFAULT_INDEX))) }
    var searchResultFontSizeIndex by remember { mutableStateOf(SearchResultFontSize.restoreIndex(prefs.getInt(SearchResultFontSize.PREF_KEY, SearchResultFontSize.DEFAULT_INDEX))) }
    var bookmarkFontSizeIndex by remember { mutableStateOf(NovelBookmarkFontSize.restoreIndex(prefs.getInt(NovelBookmarkFontSize.PREF_KEY, NovelBookmarkFontSize.DEFAULT_INDEX))) }
    var settingRowHeightIndex by remember { mutableStateOf(NovelSettingRowHeight.restoreIndex(prefs.getInt(NovelSettingRowHeight.PREF_KEY, NovelSettingRowHeight.DEFAULT_INDEX))) }
    var bookmarkRowHeightIndex by remember { mutableStateOf(NovelBookmarkRowHeight.restoreIndex(prefs.getInt(NovelBookmarkRowHeight.PREF_KEY, NovelBookmarkRowHeight.DEFAULT_INDEX))) }
    var searchResultRowHeightIndex by remember { mutableStateOf(SearchResultRowHeight.restoreIndex(prefs.getInt(SearchResultRowHeight.PREF_KEY, SearchResultRowHeight.DEFAULT_INDEX))) }
    var themeIndex by remember { mutableStateOf(ReaderThemePrefs.restoreIndex(prefs.getInt(ReaderThemePrefs.PREF_THEME, ReaderThemePrefs.DEFAULT_THEME), READER_THEMES.size)) }
    // 听书语速/音调：持久化在 reader_prefs，下次打开自动恢复（非法存量经 TtsSettings 钳到合法档位）
    var ttsSpeechRate by remember { mutableStateOf(TtsSettings.restoreSpeechRate(prefs.getFloat(TtsSettings.PREF_SPEECH_RATE, TtsSettings.DEFAULT_SPEECH_RATE))) }
    var ttsPitch by remember { mutableStateOf(TtsSettings.restorePitch(prefs.getFloat(TtsSettings.PREF_PITCH, TtsSettings.DEFAULT_PITCH))) }
    // 朗读睡眠定时（第 55 批）：与语速/音调独立共存；手动停朗读即取消本次定时，退出阅读器随组合取消
    var ttsSleepOption by remember { mutableStateOf(TtsSleepTimer.valueOf(TtsSleepTimer.restoreIndex(prefs.getInt(TtsSleepTimer.PREF_KEY, TtsSleepTimer.OFF)))) }
    var ttsSleepDeadlineMs by remember { mutableStateOf(0L) }
    // 自动滚动：开关与速度持久化在 reader_prefs，下次打开自动恢复（非法速度经 AutoScrollSettings 恢复到合法档位）
    var autoScrollEnabled by remember { mutableStateOf(prefs.getBoolean(AutoScrollSettings.PREF_ENABLED, false)) }
    var autoScrollSpeed by remember { mutableStateOf(AutoScrollSettings.restoreSpeed(prefs.getInt(AutoScrollSettings.PREF_SPEED, AutoScrollSettings.DEFAULT_SPEED_PX_PER_SEC))) }
    var autoScrollPaused by remember { mutableStateOf(false) }
    // 翻章提示：缺键默认开（ChapterToast 口径），持久化在 reader_prefs；保险箱只显示章号
    var chapterToastEnabled by remember { mutableStateOf(ChapterToast.restore(prefs.contains(ChapterToast.PREF_KEY), prefs.getBoolean(ChapterToast.PREF_KEY, ChapterToast.DEFAULT_ENABLED))) }
    val restPrefs = remember { context.applicationContext.getSharedPreferences(ReaderRestReminder.PREF_FILE, Context.MODE_PRIVATE) }
    var restMinutes by remember(key) { mutableStateOf(ReaderRestReminder.restoreMinutes(restPrefs.getInt(ReaderRestReminder.PREF_KEY, ReaderRestReminder.DEFAULT_MINUTES))) }
    // 屏幕亮度档位：仅作用于当前窗口（screenBrightness），不改系统设置；退出阅读器恢复跟随系统
    LaunchedEffect(brightnessIndex) {
        val attrs = activity.window.attributes
        attrs.screenBrightness = ReaderBrightness.valueOf(brightnessIndex)
        activity.window.attributes = attrs
    }
    DisposableEffect(Unit) {
        onDispose {
            val attrs = activity.window.attributes
            attrs.screenBrightness = ReaderBrightness.exitValue()
            activity.window.attributes = attrs
        }
    }
    fun persistSettings() {
        prefs.edit().putFloat("font_size", fontSize).putFloat("line_spacing", lineSpacing).putInt(LetterSpacing.PREF_KEY, letterSpacingIndex).putInt(ParagraphSpacing.PREF_KEY, paragraphSpacingIndex).putBoolean(FirstLineIndent.PREF_KEY, firstLineIndent).putInt(NovelSideMargin.PREF_KEY, sideMarginIndex).putInt(ReaderBrightness.PREF_KEY, brightnessIndex).putInt(ReadingSpeed.PREF_KEY, readingSpeedIndex)
            .putInt("font_option", fontOption).putInt(ReaderThemePrefs.PREF_THEME, themeIndex)
            .putFloat(TtsSettings.PREF_SPEECH_RATE, ttsSpeechRate).putFloat(TtsSettings.PREF_PITCH, ttsPitch).putInt(TtsSleepTimer.PREF_KEY, ttsSleepOption)
            .putBoolean(AutoScrollSettings.PREF_ENABLED, autoScrollEnabled)
            .putInt(AutoScrollSettings.PREF_SPEED, autoScrollSpeed)
            .putBoolean(ChapterToast.PREF_KEY, chapterToastEnabled)
            .putInt(NovelFontWeight.PREF_KEY, fontWeightIndex).putInt("toc_font_size_index", tocFontSizeIndex).putInt(TocRowHeight.PREF_KEY, tocRowHeightIndex).putInt(NovelBarFontSize.PREF_KEY, barFontSizeIndex).putInt(NovelTopBarFontSize.PREF_KEY, topBarFontSizeIndex).putInt(SearchResultFontSize.PREF_KEY, searchResultFontSizeIndex).putInt(NovelBookmarkFontSize.PREF_KEY, bookmarkFontSizeIndex).putInt(NovelSettingRowHeight.PREF_KEY, settingRowHeightIndex).putInt(NovelBookmarkRowHeight.PREF_KEY, bookmarkRowHeightIndex).putInt(SearchResultRowHeight.PREF_KEY, searchResultRowHeightIndex).apply()
        restPrefs.edit().putInt(ReaderRestReminder.PREF_KEY, restMinutes).apply()
    }


    var barsVisible by remember { mutableStateOf(true) }
    var showCatalog by remember { mutableStateOf(false) }
    var showFullTextSearch by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var novelTopMoreMenu by remember { mutableStateOf(false) }
    var showGroups by remember { mutableStateOf(false) }
    var bookmarkSeq by remember { mutableStateOf(0) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var editingNovelBookmark by remember { mutableStateOf<NovelBookmark?>(null) }
    var addNoteOpen by remember { mutableStateOf(false) }
    var addNoteText by remember { mutableStateOf("") }
    // 书签导出：文本由 BookmarkExport 生成（保险箱书不含摘录明文），经系统选择器写到用户自选 .txt
    val bookmarkExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pending = (book?.let { currentBook ->
            BookmarkExport.format(key, currentBook.title, MediaLibrary.bookmarksOf(key)) { idx -> if (idx in 0 until currentBook.chapterCount) currentBook.chapterTitle(idx) else null }
        }) ?: return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pending.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { hintText = "书签已导出" }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { hintText = "导出失败：" + (e.message ?: "未知错误") }
            }
        }
    }
    // 笔记导出按对话框当前筛选导出（关键词/起始时间在笔记对话框内设置，未设筛选时与全量导出逐字一致）
    var notesExportFilter by remember(key) { mutableStateOf(NovelHighlightNotes.Filter()) }
    val notesExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pending = (book?.let { currentBook ->
            NovelHighlightNotes.exportFiltered(key, currentBook.title, MediaLibrary.bookmarksOf(key), { idx -> if (idx in 0 until currentBook.chapterCount) currentBook.chapterTitle(idx) else null }, notesExportFilter)
        }) ?: return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pending.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { hintText = "笔记已导出" }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { hintText = "导出失败：" + (e.message ?: "未知错误") }
            }
        }
    }
    // 章节清单导出（第 76 批）：文本由 ChapterCatalogExport 生成（保险箱书仅「第 N 章」位置、无路径/章名明文）
    val catalogExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pending = (book?.let { currentBook ->
            val chapters = ChapterCatalogExport.truncated((0 until currentBook.chapterCount).map { idx -> ChapterCatalogExport.Entry(currentBook.chapterTitle(idx), currentBook.chapterText(idx).length.toLong()) })
            ChapterCatalogExport.format(key, currentBook.title, chapters)
        }) ?: return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pending.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { hintText = "章节清单已导出" }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { hintText = "导出失败：" + (e.message ?: "未知错误") }
            }
        }
    }
    var pendingFraction: Float? by remember { mutableStateOf(null) }
    var jumpSeq by remember { mutableIntStateOf(0) }
    var speaking by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val palette = READER_THEMES[themeIndex.coerceIn(0, READER_THEMES.size - 1)].second
    // 第187批：系统字体放大时设置行有效行高随缩放放大（下限为存档行高，小字号不缩小）
    val novelFontScale = LocalDensity.current.fontScale
    val novelSettingRowHeightDp = DisplayScaleRules.effectiveRowHeightDp(NovelSettingRowHeight.dpOf(settingRowHeightIndex), novelFontScale)
    // 第187批：系统深色而当前亮底主题时建议切夜间（仅提示不强制切换，纯逻辑 DisplayScaleRules.suggestsDarkReaderTheme）
    val novelSuggestDarkTheme = DisplayScaleRules.suggestsDarkReaderTheme(isSystemInDarkTheme(), ReaderThemePrefs.isDarkTheme(themeIndex))

    // TTS
    val ttsHolder = remember { arrayOfNulls<TextToSpeech>(1) }
    var ttsReady by remember { mutableStateOf(false) }
    var lastUtteranceId by remember { mutableStateOf<String?>(null) }
    // 第 171 批：朗读起始章节（speakCurrentChapter 写入），切章守卫只在真实切章时停旧章朗读
    var lastSpokenChapter by remember { mutableStateOf(0) }

    /** 把已恢复/已调整的语速与音调应用到 TTS 引擎；引擎未就绪时由就绪回调补应用。 */
    fun applyTtsSettings() {
        ttsHolder[0]?.setSpeechRate(ttsSpeechRate)
        ttsHolder[0]?.setPitch(ttsPitch)
    }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) ttsReady = true
            // 第 171 批：初始化失败（含无引擎设备）标记可用失败，点听书时经 TtsPlaybackGuard 给明确提示不再静默无反应
        }
        ttsHolder[0] = engine
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == lastUtteranceId) {
                    activity.runOnUiThread { speaking = false }
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                // 第323批：仅末段错误才停（中途某段出错由引擎跳过继续；旧口径任意段错误即停整章）
                if (utteranceId == lastUtteranceId) {
                    activity.runOnUiThread { speaking = false }
                }
            }
        })
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }
    LaunchedEffect(ttsReady) {
        if (ttsReady) {
            try {
                ttsHolder[0]?.language = Locale.SIMPLIFIED_CHINESE
            } catch (e: Exception) {
                // 使用系统默认语言
            }
            applyTtsSettings()
        }
    }

    fun stopSpeaking() {
        ttsHolder[0]?.stop()
        speaking = false
        lastUtteranceId = null
        ttsSleepDeadlineMs = 0L
    }

    // 朗读睡眠定时倒计时：朗读中按 1 秒轮询墙钟截止，到时停朗读并提示；停朗读/退出时协程取消
    LaunchedEffect(speaking, ttsSleepDeadlineMs) {
        if (!speaking || ttsSleepDeadlineMs <= 0L) return@LaunchedEffect
        while (true) {
            if (TtsSleepTimer.isExpired(ttsSleepDeadlineMs, System.currentTimeMillis())) {
                stopSpeaking()
                hintText = "朗读定时到时，已停止朗读"
                break
            }
            delay(1000)
        }
    }


    fun speakCurrentChapter() {
        val engine = ttsHolder[0] ?: return
        // 第 171 批：引擎未就绪时点听书明确提示（无引擎/初始化失败设备），不再静默无反应；
        // 已在朗读时本函数不会被调到（按钮切换为 stopSpeaking），此处防御保持一致。
        if (!ttsReady && !speaking) {
            hintText = TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.ENGINE_UNAVAILABLE, false, true)
            return
        }
        val current = book ?: return
        applyTtsSettings()
        engine.stop()
        val text = current.chapterText(chapterIndex)
        val chunks = splitForTts(text, 2800)
        if (chunks.isEmpty()) { hintText = TtsPlaybackGuard.startFailureHint446(true); return }
        var started = false
        chunks.forEachIndexed { i, chunk ->
            val id = "novel-${chapterIndex}-${System.currentTimeMillis()}-$i"
            if (i == chunks.size - 1) lastUtteranceId = id
            val result = engine.speak(chunk, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
            if (i == 0) started = result == TextToSpeech.SUCCESS
        }
        speaking = started
        if (!started) hintText = TtsPlaybackGuard.startFailureHint446(false)
        if (started) lastSpokenChapter = chapterIndex
        if (started && TtsSleepTimer.isEnabled(ttsSleepOption) && ttsSleepDeadlineMs <= 0L) {
            ttsSleepDeadlineMs = System.currentTimeMillis() + TtsSleepTimer.durationMs(ttsSleepOption)
        }
    }

    // 第 171 批：音频焦点与耳机拔出停朗读——焦点丢失（来电/其他应用抢焦点）与 ACTION_AUDIO_BECOMING_NOISY 均停当前朗读；
    // 决策与提示文案走 TtsPlaybackGuard 纯逻辑，与手动停止同一 stopSpeaking 路径，不改语速/定时记忆档位。
    DisposableEffect(Unit) {
        val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
            val event = if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST_TRANSIENT
            } else if (change == AudioManager.AUDIOFOCUS_LOSS) {
                TtsPlaybackGuard.Event.AUDIO_FOCUS_LOST
            } else null
            if (event != null) {
                val hint = TtsPlaybackGuard.hintOf(event, speaking, false)
                if (TtsPlaybackGuard.shouldStop(event, speaking)) stopSpeaking()
                if (hint.isNotEmpty()) hintText = hint
            }
        }
        val noisyReceiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                val event = TtsPlaybackGuard.Event.AUDIO_DEVICE_DISCONNECTED
                val hint = TtsPlaybackGuard.hintOf(event, speaking, false)
                if (TtsPlaybackGuard.shouldStop(event, speaking)) stopSpeaking()
                if (hint.isNotEmpty()) hintText = hint
            }
        }
        val focusRequest = try {
            android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setOnAudioFocusChangeListener(focusListener)
                .build()
        } catch (e: Exception) { null }
        val requestResult = try {
            if (focusRequest != null) audioManager?.requestAudioFocus(focusRequest) ?: AudioManager.AUDIOFOCUS_REQUEST_FAILED else AudioManager.AUDIOFOCUS_REQUEST_FAILED
        } catch (e: Exception) { AudioManager.AUDIOFOCUS_REQUEST_FAILED }
        val registered = try {
            context.applicationContext.registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)) != null
        } catch (e: Exception) { false }
        // 焦点查询结果仅作诊断保留（被拒时朗读按钮仍按系统 TTS 混音可用，不额外禁用）；诊断语句须在 onDispose 之前取值，
        // 块末尾只留 onDispose 返回 DisposableEffectResult（CI #294：块末尾为 Unit 导致类型不匹配）
        val focusGranted = requestResult == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        // 被拒仍保留 hintText 原状（不额外提示），仅以诊断变量承接结果避免未用警告
        val focusDiag = if (focusGranted) "granted" else "denied"
        if (focusDiag.isEmpty()) hintText = ""
        onDispose {
            try { focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) } } catch (e: Exception) { }
            if (registered) try { context.applicationContext.unregisterReceiver(noisyReceiver) } catch (e: Exception) { }
        }
    }

    // 第 171 批：章节序号变化即停旧章朗读（目录/书签/搜索跳转等所有改章路径统一收敛，不再靠每个入口手写停靠）
    LaunchedEffect(chapterIndex) {
        if (speaking && TtsPlaybackGuard.shouldStopOnChapterChange(lastSpokenChapter, chapterIndex, speaking)) {
            stopSpeaking()
        }
    }

    // 加载书籍与初始进度
    LaunchedEffect(key) {
        try {
            val loaded = withContext(Dispatchers.IO) { BookLoader.loadKey(context, key, name) }
            val progress = MediaLibrary.getProgress(key)
            val startChapter = ReaderBounds.novelRestoreChapterIndex(progress?.value, loaded.chapterCount)
            chapterIndex = startChapter
            book = loaded
        } catch (e: Exception) {
            errorText = "无法打开：${e.message ?: "文件已损坏"}"
        }
    }

    ViewerForegroundTime(key)
    // 连续阅读休息提醒：与小说设置面板同一 reader_rest_prefs 档位（三阅读器共用）；满设定时长温和弹窗
    // restMinutes 已在 persistSettings 前声明（见上），此处仅挂载守卫
    ReadingRestGuard(sessionKey = key, limitMinutes = restMinutes) { onExit() }

    fun saveProgress() {
        val current = book ?: return
        val max = scrollState.maxValue
        val fraction = if (max > 0) scrollState.value.toFloat() / max else 0f
        MediaLibrary.setProgress(
            key, MediaLibrary.TYPE_NOVEL, current.title.takeIf { it.isNotBlank() } ?: name,
            MediaLibraryQuery.novelProgressValueForSave(chapterIndex, current.chapterCount), fraction.toString(), current.chapterCount.toLong()
        )
    }

    fun currentParagraphIndex(): Int {
        // 第359批：长按复制段落定位改长度加权（ParagraphCopy.paragraphIndexAtFraction）；
        // 原等分定位与段落长短不符时取邻段。书签同经此函数定位，向后兼容（序号仍为段落下标）
        val max = scrollState.maxValue
        val cur = book ?: return -1
        if (max <= 0) return if (ParagraphCopy.paragraphsOf(cur.chapterText(chapterIndex)).isEmpty()) -1 else 0
        val fraction = scrollState.value.toFloat() / max.toFloat()
        return ParagraphCopy.paragraphIndexAtFraction(cur.chapterText(chapterIndex), fraction, max)
    }

    fun currentParagraphExcerpt(): String {
        val cur = book ?: return ""
        val para = currentParagraphIndex()
        val text = cur.chapterText(chapterIndex)
        val part = text.split(Regex("\n\\s*\\n")).getOrNull(para) ?: text
        return NovelBookmarks.excerptOf(part)
    }
    fun addNoteForCurrentParagraph(rawNote: String?) {
        val cur = book ?: return
        val excerpt = currentParagraphExcerpt()
        if (!NovelHighlightNotes.isSaveable(excerpt)) { hintText = "当前段落为空，无法添加笔记"; return }
        val max = scrollState.maxValue
        val fraction = if (max > 0) (scrollState.value.toFloat() / max).coerceIn(0f, 1f) else 0f
        val para = currentParagraphIndex()
        val note = NovelHighlightNotes.normalizeAnnotation(rawNote)
        val created = NovelBookmark(chapterIndex, fraction, para, System.currentTimeMillis(), excerpt, note)
        val added = MediaLibrary.addBookmark(key, created)
        if (added && note.isNotEmpty()) { MediaLibrary.setNovelBookmarkNote(key, created, note) }
        bookmarkSeq++
        hintText = if (added) "笔记已保存" else "该段落已有笔记"
    }
    fun addCurrentBookmark() {
        val cur = book ?: return
        val max = scrollState.maxValue
        val fraction = if (max > 0) (scrollState.value.toFloat() / max).coerceIn(0f, 1f) else 0f
        val para = currentParagraphIndex()
        val excerpt = cur.chapterText(chapterIndex).split(Regex("\n\\s*\n")).getOrNull(para) ?: cur.chapterText(chapterIndex)
        val added = MediaLibrary.addBookmark(key, NovelBookmark(chapterIndex, fraction, para, System.currentTimeMillis(), NovelBookmarks.excerptOf(excerpt)))
        bookmarkSeq++
    }

    // 翻章短提示：章节序号变化且非初次恢复（restoring 期间不提示）时，经 hintText 显示「第 N 章 [章名]」；保险箱只显示章号
    LaunchedEffect(chapterIndex) {
        val current = book ?: return@LaunchedEffect
        if (restoring) return@LaunchedEffect
        if (chapterIndex !in 0 until current.chapterCount) return@LaunchedEffect
        if (ChapterToast.shouldShow(chapterToastEnabled)) {
            hintText = ChapterToast.messageOf(chapterIndex, current.chapterTitle(chapterIndex), key.startsWith("v:"))
        }
    }

    // 章节切换后定位滚动：恢复章节按保存的比例，翻章从顶部开始
    LaunchedEffect(chapterIndex, book, jumpSeq) {
        val current = book ?: return@LaunchedEffect
        if (chapterIndex !in 0 until current.chapterCount) return@LaunchedEffect
        val restoreFraction = pendingFraction ?: if (restoring) {
            MediaLibrary.getProgress(key)?.extra?.toFloatOrNull() ?: 0f
        } else 0f
        pendingFraction = null
        delay(50)
        val target = (scrollState.maxValue * restoreFraction.coerceIn(0f, 1f)).toInt()
        scrollState.scrollTo(target)
        restoring = false
    }

    // 自动滚动：开启且未暂停（点按/拖动暂停，工具栏按钮或点按正文恢复）时以设定速度下滚；
    // 到章末自动进下一章，最后一章到底则停下并暂停
    LaunchedEffect(autoScrollEnabled, autoScrollPaused, autoScrollSpeed, book, chapterIndex) {
        val current = book ?: return@LaunchedEffect
        if (!autoScrollEnabled || autoScrollPaused) return@LaunchedEffect
        var zeroMaxFrames416 = 0
        while (true) {
            delay(16)
            if (!autoScrollEnabled || autoScrollPaused) break
            val max = scrollState.maxValue
            if (max <= 0) {
                zeroMaxFrames416++
                if (AutoScrollSettings.isStalled416(max, zeroMaxFrames416)) {
                    if (current.chapterCount > 0 && chapterIndex < current.chapterCount - 1) {
                        stopSpeaking()
                        chapterIndex += 1
                    } else if (current.chapterCount > 0) {
                        autoScrollPaused = true
                    }
                    break
                }
                continue
            }
            zeroMaxFrames416 = 0
            val target = (scrollState.value + AutoScrollSettings.stepPxPerFrame(autoScrollSpeed))
                .coerceAtMost(max)
            scrollState.scrollTo(target)
            if (target >= max) {
                if (chapterIndex < current.chapterCount - 1) {
                    stopSpeaking()
                    chapterIndex += 1
                } else {
                    autoScrollPaused = true
                }
                break
            }
        }
    }

    // 手指拖动开始时暂停自动滚动（程序化 scrollTo 不产生 DragInteraction，不会误暂停）
    LaunchedEffect(book) {
        scrollState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start && autoScrollEnabled) {
                autoScrollPaused = true
            }
        }
    }

    // 滚动停止后保存进度
    LaunchedEffect(book, chapterIndex) {
        if (book == null) return@LaunchedEffect
        snapshotFlow { scrollState.value to scrollState.maxValue }.collect {
            delay(900)
            saveProgress()
        }
    }

    // 离开时保存
    DisposableEffect(book) {
        onDispose { saveProgress() }
    }

    // 第 115 批：切后台/按 Home 立即存进度（此前 900ms 迟滞内被杀进程会丢滚动位置；进程被杀前 onStop 必达，旋转屏幕因 configChanges 不重建故无副作用）
    val novelLifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(novelLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                saveProgress()
                // 第 171 批：切后台即停朗读（此前朗读在后台继续出声且睡眠定时在后台空耗），与自动上锁口径一致
                if (TtsPlaybackGuard.shouldStop(TtsPlaybackGuard.Event.APP_BACKGROUND, speaking)) stopSpeaking()
            }
        }
        novelLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { novelLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler {
        when {
            showFullTextSearch -> showFullTextSearch = false
            showBookmarks -> showBookmarks = false
            showCatalog -> showCatalog = false
            showSettings -> showSettings = false
            showGroups -> showGroups = false
            // 第165批：沉浸分级——工具栏可见时返回先隐藏工具栏（面板已全关），再按一次退出。
            me.zhanghai.android.files.library.BackLevel.readerAction(false, barsVisible) == me.zhanghai.android.files.library.BackLevel.ReaderAction.HIDE_BARS -> barsVisible = false
            else -> {
                saveProgress()
                stopSpeaking()
                onExit()
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = palette.background) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                errorText != null -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(errorText!!, color = palette.text)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onExit) { Text("返回") }
                    }
                }
                book == null -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                else -> {
                    val current = book!!
                    // 正文
                    // 第186批：大屏正文行宽上限（720dp）并居中，横屏/平板行长不至于过长难读；窄屏原样（纯逻辑 ResponsiveLayout.readingTextWidthDp）
                    val readingWidthDp = ResponsiveLayout.readingTextWidthDp(LocalConfiguration.current.screenWidthDp, 720)
                    // CI #314 修复：本处为 Box 子项 Modifier.align，须用 Alignment（Center），CenterHorizontally 是 Column 的 horizontalAlignment 类型不可混用；用 TopCenter 顶对齐横向居中（短章不纵向漂移、长章可滚口径不变）。
                    Column(
                        modifier = Modifier
                            .widthIn(max = readingWidthDp.dp)
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        // 已开启自动滚动时，点按正文先恢复滚动；再点按切换工具栏
                                        if (autoScrollEnabled && autoScrollPaused) {
                                            autoScrollPaused = false
                                        } else {
                                            barsVisible = !barsVisible
                                            if (!barsVisible) showSettings = false
                                        }
                                    },
                                    onLongPress = {
                                        // 长按复制当前段落：本地小说写剪贴板；保险箱小说禁止复制导出明文（见 ParagraphCopy）
                                        val paraText = ParagraphCopy.paragraphAt(current.chapterText(chapterIndex), currentParagraphIndex().coerceAtLeast(0))
                                        val toCopy = ParagraphCopy.textToCopy(key, paraText)
                                        if (toCopy != null) {
                                            clipboardManager.setText(AnnotatedString(toCopy))
                                            hintText = "已复制当前段落"
                                        } else {
                                            hintText = if (key.startsWith("v:")) "保险箱小说禁止复制导出明文" else "当前段落为空，无法复制"
                                        }
                                    }
                                )
                            }
                            // 手指拖动由 verticalScroll 处理；在全屏滚动手势开始时暂停（见下方 interactionSource 收集）
                            .verticalScroll(scrollState)
                            .padding(start = NovelSideMargin.dpOf(sideMarginIndex).dp, end = NovelSideMargin.dpOf(sideMarginIndex).dp, top = 64.dp, bottom = 72.dp)
                    ) {
                        Text(
                            text = current.chapterTitle(chapterIndex),
                            color = palette.title,
                            fontWeight = NovelFontWeight.titleWeightOf(fontWeightIndex),
                            fontSize = (fontSize + 4).sp,
                            lineHeight = (fontSize + 10).sp,
                            letterSpacing = LetterSpacing.emOf(letterSpacingIndex).em,
                            fontFamily = FONT_OPTIONS[fontOption.coerceIn(0, FONT_OPTIONS.size - 1)].second
                        )
                        Spacer(Modifier.height(16.dp))
                        ParagraphSpacing.paragraphsOf(current.chapterText(chapterIndex)).forEachIndexed { paraIndex, paraText ->
                            if (paraIndex > 0) Spacer(Modifier.height(ParagraphSpacing.dpOf(paragraphSpacingIndex).dp))
                            Text(
                                text = FirstLineIndent.applyText(paraText, firstLineIndent),
                                color = palette.text,
                                fontWeight = NovelFontWeight.weightOf(fontWeightIndex),
                                fontSize = fontSize.sp,
                                lineHeight = (fontSize * lineSpacing).sp,
                                letterSpacing = LetterSpacing.emOf(letterSpacingIndex).em,
                                fontFamily = FONT_OPTIONS[fontOption.coerceIn(0, FONT_OPTIONS.size - 1)].second
                            )
                        }
                    }

                    // 顶部栏
                    if (barsVisible) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.background.copy(alpha = 0.96f))
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                saveProgress()
                                stopSpeaking()
                                onExit()
                            }) {
                                val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                                Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = palette.text, modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) })
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    current.title, color = palette.text,
                                    fontSize = NovelTopBarFontSize.spOf(topBarFontSizeIndex).sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                val topSub = NovelTopInfo.subtitleText(current.title, current.chapterTitle(chapterIndex))
                                // 第235批：翻章短提示在显期间底部已显示同章名章号，正文首行又是同章大标题，后者与顶栏副行同义三处叠加，故提示期间抑制顶栏副行
                                val hintShowingChapter = hintText != null && hintText!!.startsWith("第") && current.chapterTitle(chapterIndex).isNotBlank() && hintText!!.contains(current.chapterTitle(chapterIndex))
                                if (topSub.isNotEmpty() && NovelTopInfo.shouldShowChapterSubtitle(current.title, current.chapterTitle(chapterIndex), scrollState.value <= 0, hintShowingChapter)) {
                                    Text(
                                        topSub, color = palette.title,
                                        fontSize = NovelTopBarFontSize.secondarySp(topBarFontSizeIndex).sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { addCurrentBookmark() }) { Icon(Icons.Filled.BookmarkBorder, contentDescription = "添加书签", tint = palette.text) }
                            IconButton(onClick = { showBookmarks = true }) { Icon(Icons.Filled.Bookmark, contentDescription = "书签列表", tint = palette.text) }
                            // 第330批：窄屏标题保底不足时记笔记与全文搜索收进更多菜单（入口不变，仅常驻分工）
                            val keepResident330 = NovelTopInfo.shouldKeepResidentTopIcons(LocalConfiguration.current.screenWidthDp, 72)
                            if (keepResident330) {
                                IconButton(onClick = { addNoteOpen = true; addNoteText = "" }) { Icon(Icons.Filled.Edit, contentDescription = "记笔记", tint = palette.text) }
                            }
                            if (keepResident330) {
                                IconButton(onClick = { showFullTextSearch = true }) {
                                    Icon(Icons.Filled.Search, contentDescription = "全文搜索", tint = palette.text)
                                }
                            }
                            IconButton(onClick = { showCatalog = true }) {
                                Icon(Icons.Filled.List, contentDescription = "目录", tint = palette.text)
                            }
                            IconButton(enabled = TtsPlaybackGuard.isSpeakButtonEnabled(ttsReady, speaking), modifier = Modifier.semantics { stateDescription = TtsPlaybackGuard.speakStateDescription446(speaking, ttsReady) }, onClick = {
                                when (TtsPlaybackGuard.speakAction(ttsReady, speaking)) {
                                    TtsPlaybackGuard.SpeakAction.STOP -> stopSpeaking()
                                    TtsPlaybackGuard.SpeakAction.ENGINE_UNAVAILABLE -> hintText = TtsPlaybackGuard.hintOf(TtsPlaybackGuard.Event.ENGINE_UNAVAILABLE, false, true)
                                    TtsPlaybackGuard.SpeakAction.START -> speakCurrentChapter()
                                }
                            }) {
                                Icon(
                                    if (speaking) Icons.Filled.Close else Icons.Filled.VolumeUp, contentDescription = TtsPlaybackGuard.speakButtonDescription446(speaking, chapterIndex + 1),
                                    tint = if (speaking) MaterialTheme.colorScheme.primary else palette.text
                                )
                            }
                            IconButton(onClick = {
                                if (autoScrollEnabled) {
                                    autoScrollEnabled = false
                                    autoScrollPaused = false
                                } else {
                                    autoScrollEnabled = true
                                    autoScrollPaused = false
                                }
                                persistSettings()
                            }) {
                                Icon(
                                    if (autoScrollEnabled && !autoScrollPaused) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = AutoScrollSettings.iconDescription416(autoScrollEnabled, autoScrollPaused),
                                    tint = if (autoScrollEnabled && !autoScrollPaused) MaterialTheme.colorScheme.primary else palette.text
                                )
                            }
                            Box {
                                IconButton(onClick = { novelTopMoreMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "更多", tint = palette.text) }
                                DropdownMenu(expanded = novelTopMoreMenu, onDismissRequest = { novelTopMoreMenu = false }) {
                                    DropdownMenuItem(text = { Text("笔记列表") }, leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) }, onClick = { novelTopMoreMenu = false; showNotes = true })
                                    // 第330批：窄屏收起的记笔记与全文搜索入口在此保留（与常驻互斥不双显）
                                    if (!keepResident330) {
                                        DropdownMenuItem(text = { Text("记笔记") }, leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) }, onClick = { novelTopMoreMenu = false; addNoteOpen = true; addNoteText = "" })
                                        DropdownMenuItem(text = { Text("全文搜索") }, leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }, onClick = { novelTopMoreMenu = false; showFullTextSearch = true })
                                    }
                                    DropdownMenuItem(text = { Text("加入分组") }, leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) }, onClick = { novelTopMoreMenu = false; showGroups = true })
                                }
                            }
                            IconButton(onClick = { showSettings = !showSettings }, modifier = Modifier.semantics { selected = showSettings }) {
                                Icon(Icons.Filled.Settings, contentDescription = "阅读设置", tint = palette.text)
                            }
                        }
                    }

                    // 底部栏
                    if (barsVisible) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(palette.background.copy(alpha = 0.96f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                enabled = chapterIndex > 0,
                                onClick = {
                                    stopSpeaking()
                                    saveProgress()
                                    chapterIndex = (chapterIndex - 1).coerceAtLeast(0)
                                    barsVisible = true
                                }
                            ) { Text("上一章", color = if (chapterIndex > 0) palette.text else palette.text.copy(alpha = 0.55f)) }
                            // 第370批：翻章提示在显期底栏计数让位防同值双报（正文同章大标题与顶栏副行既有抑制口径不变）
                            // 第416批：底栏计数改走 bottomCountText416 与目录估算同口径含章内比例百分比，百分比只在底栏报一次
                            if (NovelTopInfo.shouldShowBottomChapterCount370(hintText != null && hintText!!.startsWith("第") && current.chapterTitle(chapterIndex).isNotBlank() && hintText!!.contains(current.chapterTitle(chapterIndex)))) {
                                val withinFraction416 = if (scrollState.maxValue > 0) (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f) else 0f
                                Text(
                                    NovelTopInfo.bottomCountText416(chapterIndex, current.chapterCount, withinFraction416),
                                    color = palette.text,
                                    fontSize = NovelBarFontSize.spOf(barFontSizeIndex).sp
                                )
                            }
                            TextButton(
                                enabled = chapterIndex < current.chapterCount - 1,
                                onClick = {
                                    stopSpeaking()
                                    saveProgress()
                                    chapterIndex = (chapterIndex + 1).coerceAtMost(current.chapterCount - 1)
                                    barsVisible = true
                                }
                            ) { Text("下一章", color = if (chapterIndex < current.chapterCount - 1) palette.text else palette.text.copy(alpha = 0.55f)) }
                        }
                        if (hintText != null) {
                            Text(
                                hintText!!,
                                color = palette.text.copy(alpha = 0.85f),
                                fontSize = NovelBarFontSize.spOf(barFontSizeIndex).sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                // 第565批：中央提示浮条补未截断读屏（引擎不可用/启动失败等关键句可见单行尾截、读屏不可达），可见省略与自清不变
                                modifier = Modifier.widthIn(max = 560.dp).align(Alignment.BottomCenter).padding(bottom = NovelTopInfo.hintBottomPaddingDp(showSettings, novelSettingRowHeightDp, 520).dp).background(palette.background.copy(alpha = 0.85f), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 4.dp).semantics { contentDescription = TtsPlaybackGuard.hintContentDescription565(hintText) }
                            )
                        } else if (autoScrollEnabled) {
                            Text(
                                AutoScrollSettings.bottomHint416(autoScrollEnabled, autoScrollPaused),
                                color = palette.text.copy(alpha = 0.7f),
                                fontSize = NovelBarFontSize.spOf(barFontSizeIndex).sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 560.dp).align(Alignment.BottomCenter).padding(bottom = NovelTopInfo.hintBottomPaddingDp(showSettings, novelSettingRowHeightDp, 520).dp).background(palette.background.copy(alpha = 0.85f), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // 阅读设置面板
                    if (showSettings && barsVisible) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(bottom = 64.dp)
                                .background(palette.background.copy(alpha = 0.98f), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .heightIn(max = ResponsiveLayout.dialogMaxHeightDp(520, LocalConfiguration.current.screenHeightDp, 56).dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                                Text("字号", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("字号").dp))
                                TextButton(enabled = fontSize > 12f, onClick = {
                                    fontSize = (fontSize - 1f).coerceIn(12f, 32f)
                                    persistSettings()
                                }) { Text("A-", color = palette.text) }
                                Text("${fontSize.toInt()}", color = palette.text)
                                TextButton(enabled = fontSize < 32f, onClick = {
                                    fontSize = (fontSize + 1f).coerceIn(12f, 32f)
                                    persistSettings()
                                }) { Text("A+", color = palette.text) }
                                Spacer(Modifier.width(12.dp))
                                Text("行距", color = palette.text)
                                TextButton(enabled = lineSpacing > 1.2f, onClick = {
                                    lineSpacing = (lineSpacing - 0.1f).coerceIn(1.2f, 2.4f)
                                    persistSettings()
                                }) { Text("－", color = palette.text) }
                                Text(String.format(Locale.ROOT, "%.1f", lineSpacing), color = palette.text)
                                TextButton(enabled = lineSpacing < 2.4f, onClick = {
                                    lineSpacing = (lineSpacing + 0.1f).coerceIn(1.2f, 2.4f)
                                    persistSettings()
                                }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("字间距", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("字间距").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(letterSpacingIndex, LetterSpacing.LEVELS.size), onClick = { letterSpacingIndex = LetterSpacing.step(letterSpacingIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(LetterSpacing.label(letterSpacingIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(letterSpacingIndex, LetterSpacing.LEVELS.size), onClick = { letterSpacingIndex = LetterSpacing.step(letterSpacingIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("段间距", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("段间距").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(paragraphSpacingIndex, ParagraphSpacing.LEVELS_DP.size), onClick = { paragraphSpacingIndex = ParagraphSpacing.step(paragraphSpacingIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(ParagraphSpacing.label(paragraphSpacingIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(paragraphSpacingIndex, ParagraphSpacing.LEVELS_DP.size), onClick = { paragraphSpacingIndex = ParagraphSpacing.step(paragraphSpacingIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("顶栏字号", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("顶栏字号").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(topBarFontSizeIndex, NovelTopBarFontSize.LABELS.size), onClick = { topBarFontSizeIndex = NovelTopBarFontSize.step(topBarFontSizeIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(NovelTopBarFontSize.label(topBarFontSizeIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(topBarFontSizeIndex, NovelTopBarFontSize.LABELS.size), onClick = { topBarFontSizeIndex = NovelTopBarFontSize.step(topBarFontSizeIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("搜索结果字号", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("搜索结果字号").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(searchResultFontSizeIndex, SearchResultFontSize.LABELS.size), onClick = { searchResultFontSizeIndex = SearchResultFontSize.step(searchResultFontSizeIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(SearchResultFontSize.label(searchResultFontSizeIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(searchResultFontSizeIndex, SearchResultFontSize.LABELS.size), onClick = { searchResultFontSizeIndex = SearchResultFontSize.step(searchResultFontSizeIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("搜索结果行高", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("搜索结果行高").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(searchResultRowHeightIndex, SearchResultRowHeight.LABELS.size), onClick = { searchResultRowHeightIndex = SearchResultRowHeight.step(searchResultRowHeightIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(SearchResultRowHeight.label(searchResultRowHeightIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(searchResultRowHeightIndex, SearchResultRowHeight.LABELS.size), onClick = { searchResultRowHeightIndex = SearchResultRowHeight.step(searchResultRowHeightIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("书签字号", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("书签字号").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(bookmarkFontSizeIndex, NovelBookmarkFontSize.LABELS.size), onClick = { bookmarkFontSizeIndex = NovelBookmarkFontSize.step(bookmarkFontSizeIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(NovelBookmarkFontSize.label(bookmarkFontSizeIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(bookmarkFontSizeIndex, NovelBookmarkFontSize.LABELS.size), onClick = { bookmarkFontSizeIndex = NovelBookmarkFontSize.step(bookmarkFontSizeIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("书签行高", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("书签行高").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(bookmarkRowHeightIndex, NovelBookmarkRowHeight.LABELS.size), onClick = { bookmarkRowHeightIndex = NovelBookmarkRowHeight.step(bookmarkRowHeightIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(NovelBookmarkRowHeight.label(bookmarkRowHeightIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(bookmarkRowHeightIndex, NovelBookmarkRowHeight.LABELS.size), onClick = { bookmarkRowHeightIndex = NovelBookmarkRowHeight.step(bookmarkRowHeightIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("底栏字号", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("底栏字号").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(barFontSizeIndex, NovelBarFontSize.LABELS.size), onClick = { barFontSizeIndex = NovelBarFontSize.step(barFontSizeIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(NovelBarFontSize.label(barFontSizeIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(barFontSizeIndex, NovelBarFontSize.LABELS.size), onClick = { barFontSizeIndex = NovelBarFontSize.step(barFontSizeIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("目录行高", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("目录行高").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(tocRowHeightIndex, TocRowHeight.LABELS.size), onClick = { tocRowHeightIndex = TocRowHeight.step(tocRowHeightIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(TocRowHeight.label(tocRowHeightIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(tocRowHeightIndex, TocRowHeight.LABELS.size), onClick = { tocRowHeightIndex = TocRowHeight.step(tocRowHeightIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("面板行高", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("面板行高").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(settingRowHeightIndex, NovelSettingRowHeight.LABELS.size), onClick = { settingRowHeightIndex = NovelSettingRowHeight.step(settingRowHeightIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(NovelSettingRowHeight.label(settingRowHeightIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(settingRowHeightIndex, NovelSettingRowHeight.LABELS.size), onClick = { settingRowHeightIndex = NovelSettingRowHeight.step(settingRowHeightIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("目录字号", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("目录字号").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(tocFontSizeIndex, TocFontSize.LABELS.size), onClick = { tocFontSizeIndex = TocFontSize.step(tocFontSizeIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(TocFontSize.label(tocFontSizeIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(tocFontSizeIndex, TocFontSize.LABELS.size), onClick = { tocFontSizeIndex = TocFontSize.step(tocFontSizeIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("首行缩进", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("首行缩进").dp))
                                TextButton(onClick = { firstLineIndent = FirstLineIndent.next(firstLineIndent); persistSettings() }, modifier = Modifier.semantics { stateDescription = NovelTopInfo.toggleStateDescription460(firstLineIndent) }) { Text(FirstLineIndent.label(firstLineIndent), color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("左右边距", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("左右边距").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(sideMarginIndex, NovelSideMargin.LEVELS_DP.size), onClick = { sideMarginIndex = NovelSideMargin.step(sideMarginIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(NovelSideMargin.label(sideMarginIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(sideMarginIndex, NovelSideMargin.LEVELS_DP.size), onClick = { sideMarginIndex = NovelSideMargin.step(sideMarginIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                                Text("亮度", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("亮度").dp))
                                ReaderBrightness.LABELS.indices.forEach { i ->
                                    // 第395批：选中态加行首勾与无障碍选中（原仅颜色差），按钮语义先声明后用
                                    val brightSelected395 = brightnessIndex == i
                                    TextButton(onClick = { brightnessIndex = i; persistSettings() }, modifier = Modifier.semantics { stateDescription = NovelTopInfo.optionStateDescription395(brightSelected395) }) {
                                        Text(NovelTopInfo.optionText395(ReaderBrightness.label(i), brightSelected395), color = if (NovelTopInfo.useTitleColorForSelected453(brightSelected395)) palette.title else palette.text, fontWeight = if (brightSelected395) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal)
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("阅读速度", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("阅读速度").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(readingSpeedIndex, ReadingSpeed.VALUES_CPM.size), onClick = { readingSpeedIndex = ReadingSpeed.step(readingSpeedIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(ReadingSpeed.label(readingSpeedIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(readingSpeedIndex, ReadingSpeed.VALUES_CPM.size), onClick = { readingSpeedIndex = ReadingSpeed.step(readingSpeedIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                                Text("字体", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("字体").dp))
                                FONT_OPTIONS.forEachIndexed { index, option ->
                                    // 第395批：字体选中加行首勾与无障碍选中（原仅颜色差）
                                    val fontSelected395 = fontOption == index
                                    TextButton(onClick = {
                                        fontOption = index
                                        persistSettings()
                                    }, modifier = Modifier.semantics { stateDescription = NovelTopInfo.optionStateDescription395(fontSelected395) }) {
                                        Text(
                                            NovelTopInfo.optionText395(option.first, fontSelected395),
                                            color = if (NovelTopInfo.useTitleColorForSelected453(fontSelected395)) palette.title else palette.text,
                                            fontWeight = if (fontSelected395) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal
                                        )
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("粗细", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("粗细").dp))
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMin460(fontWeightIndex, NovelFontWeight.LABELS.size), onClick = { fontWeightIndex = NovelFontWeight.step(fontWeightIndex, -1); persistSettings() }) { Text("－", color = palette.text) }
                                Text(NovelFontWeight.label(fontWeightIndex), color = palette.text)
                                TextButton(enabled = !NovelTopInfo.stepIndexIsMax460(fontWeightIndex, NovelFontWeight.LABELS.size), onClick = { fontWeightIndex = NovelFontWeight.step(fontWeightIndex, 1); persistSettings() }) { Text("＋", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                                Text("自动滚动", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("自动滚动").dp))
                                // 第559批：慢钮至最慢档禁用（旧逻辑至端回绕跳最快与步进预期相反），端点判定见 AutoScrollSettings.speedAtMin559
                                TextButton(enabled = !AutoScrollSettings.speedAtMin559(autoScrollSpeed), onClick = {
                                    autoScrollSpeed = AutoScrollSettings.restoreSpeed(
                                        AutoScrollSettings.SPEEDS_PX_PER_SEC.lastOrNull { it < autoScrollSpeed }
                                            ?: AutoScrollSettings.SPEEDS_PX_PER_SEC.first()
                                    )
                                    persistSettings()
                                }) { Text("慢", color = palette.text) }
                                Text(String.format(Locale.ROOT, "%dpx/s", autoScrollSpeed), color = palette.text)
                                TextButton(enabled = !AutoScrollSettings.speedAtMax559(autoScrollSpeed), onClick = {
                                    autoScrollSpeed = AutoScrollSettings.restoreSpeed(
                                        AutoScrollSettings.SPEEDS_PX_PER_SEC.firstOrNull { it > autoScrollSpeed }
                                            ?: AutoScrollSettings.SPEEDS_PX_PER_SEC.last()
                                    )
                                    persistSettings()
                                }) { Text("快", color = palette.text) }
                                Spacer(Modifier.width(12.dp))
                                TextButton(onClick = {
                                    autoScrollEnabled = !autoScrollEnabled
                                    if (autoScrollEnabled) autoScrollPaused = false
                                    persistSettings()
                                }, modifier = Modifier.semantics { stateDescription = NovelTopInfo.toggleStateDescription460(autoScrollEnabled && !autoScrollPaused) }) { Text(AutoScrollSettings.toggleLabel416(autoScrollEnabled, autoScrollPaused), color = if (NovelTopInfo.useTitleColorForSelected453(autoScrollEnabled && !autoScrollPaused)) palette.title else palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp)) {
                                Text("翻章提示", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("翻章提示").dp))
                                TextButton(onClick = {
                                    chapterToastEnabled = ChapterToast.next(chapterToastEnabled)
                                    persistSettings()
                                }, modifier = Modifier.semantics { stateDescription = NovelTopInfo.toggleStateDescription460(chapterToastEnabled) }) { Text(ChapterToast.label(chapterToastEnabled), color = if (NovelTopInfo.useTitleColorForSelected453(chapterToastEnabled)) palette.title else palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                                Text("语速", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("语速").dp))
                                // 第559批：语速慢/快钮至端禁用（端点判定见 TtsSettings.speechRateAtMin559/Max559，与第460批指数步进口径一致）
                                TextButton(enabled = !TtsSettings.speechRateAtMin559(ttsSpeechRate), modifier = Modifier.semantics { contentDescription = TtsPlaybackGuard.speechRateStepDescription565(true, ttsSpeechRate) }, onClick = {
                                    ttsSpeechRate = TtsSettings.restoreSpeechRate(ttsSpeechRate - 0.25f)
                                    persistSettings(); applyTtsSettings()
                                }) { Text("慢", color = palette.text) }
                                Text(TtsPlaybackGuard.speechRateLabel370(ttsSpeechRate), color = palette.text)
                                TextButton(enabled = !TtsSettings.speechRateAtMax559(ttsSpeechRate), modifier = Modifier.semantics { contentDescription = TtsPlaybackGuard.speechRateStepDescription565(false, ttsSpeechRate) }, onClick = {
                                    ttsSpeechRate = TtsSettings.restoreSpeechRate(ttsSpeechRate + 0.25f)
                                    persistSettings(); applyTtsSettings()
                                }) { Text("快", color = palette.text) }
                                Spacer(Modifier.width(12.dp))
                                Text("音调", color = palette.text)
                                TextButton(enabled = !TtsSettings.pitchAtMin559(ttsPitch), modifier = Modifier.semantics { contentDescription = TtsPlaybackGuard.pitchStepDescription565(true, ttsPitch) }, onClick = {
                                    ttsPitch = TtsSettings.restorePitch(ttsPitch - 0.25f)
                                    persistSettings(); applyTtsSettings()
                                }) { Text("低", color = palette.text) }
                                Text(TtsPlaybackGuard.pitchLabel370(ttsPitch), color = palette.text)
                                TextButton(enabled = !TtsSettings.pitchAtMax559(ttsPitch), modifier = Modifier.semantics { contentDescription = TtsPlaybackGuard.pitchStepDescription565(false, ttsPitch) }, onClick = {
                                    ttsPitch = TtsSettings.restorePitch(ttsPitch + 0.25f)
                                    persistSettings(); applyTtsSettings()
                                }) { Text("高", color = palette.text) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                                Text("朗读定时", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("朗读定时").dp))
                                TtsSleepTimer.OPTIONS.forEach { value ->
                                    val ttsSleepSelected395 = ttsSleepOption == value
                                    TextButton(onClick = {
                                        ttsSleepOption = value
                                        ttsSleepDeadlineMs = if (speaking && TtsSleepTimer.isEnabled(value)) System.currentTimeMillis() + TtsSleepTimer.durationMs(value) else 0L
                                        persistSettings()
                                    }, modifier = Modifier.semantics { stateDescription = NovelTopInfo.optionStateDescription395(ttsSleepSelected395) }) { Text(NovelTopInfo.optionText395(TtsSleepTimer.label(value), ttsSleepSelected395), color = if (NovelTopInfo.useTitleColorForSelected453(ttsSleepSelected395)) palette.title else palette.text, fontWeight = if (ttsSleepSelected395) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                                Text("休息提醒", color = palette.text, modifier = Modifier.width(NovelTopInfo.labelWidthDp395("休息提醒").dp))
                                listOf(0, 30, 60).forEach { mins ->
                                    val restSelected395 = ReaderRestReminder.restoreMinutes(restMinutes) == mins
                                    TextButton(onClick = { restMinutes = mins; persistSettings() }, modifier = Modifier.semantics { stateDescription = NovelTopInfo.optionStateDescription395(restSelected395) }) {
                                        Text(NovelTopInfo.optionText395(ReaderRestReminder.limitLabel(mins), restSelected395), color = if (NovelTopInfo.useTitleColorForSelected453(restSelected395)) palette.title else palette.text, fontWeight = if (restSelected395) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal)
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = novelSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                                val bgLabel453 = if (novelSuggestDarkTheme) "背景（建议夜间）" else "背景"
                                Text(bgLabel453, color = palette.text, modifier = Modifier.width(NovelTopInfo.backgroundLabelWidthDp453(bgLabel453).dp), maxLines = 1)
                                READER_THEMES.forEachIndexed { index, (themeName, themePalette) ->
                                    // 第154批：底色圆点触控扩到 48dp（视觉圈 30dp 内衬）、语义报档位名与当前态（原无描述仅靠边框色区分选中）
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .size(48.dp)
                                            .clickable {
                                                themeIndex = index
                                                persistSettings()
                                            }
                                            .semantics {
                                                contentDescription = A11yLabels.readerThemeLabel(themeName, themeIndex == index)
                                                selected = themeIndex == index
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .background(themePalette.background, CircleShape)
                                                .border(
                                                    width = if (themeIndex == index) 2.dp else 1.dp,
                                                    color = if (NovelTopInfo.useTitleColorForSelected453(themeIndex == index)) palette.title
                                                    else palette.text.copy(alpha = 0.55f),
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (addNoteOpen && book != null) {
        AlertDialog(onDismissRequest = { addNoteOpen = false }, title = { Text("记笔记（当前段落）") }, text = {
            Column {
                val excerptPreview = remember(chapterIndex, addNoteOpen) { currentParagraphExcerpt() }
                Text(if (excerptPreview.isBlank()) "当前段落为空。" else excerptPreview, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = addNoteText, onValueChange = { addNoteText = it.take(EntryNotes.MAX_NOTE_CHARS) }, label = { Text("批注（可选，200 字以内）") }, modifier = Modifier.fillMaxWidth())
            }
        }, confirmButton = {
            TextButton(onClick = { addNoteForCurrentParagraph(addNoteText); addNoteOpen = false }) { Text("保存笔记") }
        }, dismissButton = { TextButton(onClick = { addNoteOpen = false }) { Text("取消") } })
    }

    if (showNotes && book != null) {
        val notes = remember(bookmarkSeq, showNotes) { NovelHighlightNotes.sorted(MediaLibrary.bookmarksOf(key)) }
        var notesFilterKeyword by remember(key) { mutableStateOf("") }
        var notesFilterFrom by remember(key) { mutableStateOf("") }
        val notesFilter = remember(notesFilterKeyword, notesFilterFrom) {
            val fromMs = notesFilterFrom.trim().toLongOrNull() ?: 0L
            NovelHighlightNotes.Filter(keyword = notesFilterKeyword, fromMs = if (fromMs > 0L) fromMs else 0L)
        }
        val visibleNotes = remember(notes, notesFilter) { NovelHighlightNotes.filtered(notes, notesFilter) }
        notesExportFilter = notesFilter
        val filteredExportText = remember(visibleNotes, notesFilter, key) {
            val currentBook = book
            if (currentBook == null) "" else NovelHighlightNotes.exportFiltered(key, currentBook.title, notes, { idx -> if (idx in 0 until currentBook.chapterCount) currentBook.chapterTitle(idx) else null }, notesFilter)
        }
        val notesListState527 = rememberLazyListState()
        LaunchedEffect(showNotes) {
            if (showNotes) {
                val target527 = NovelBookmarkListUi380.bookmarkScrollTarget527(visibleNotes.map { it.chapterIndex }, chapterIndex, book?.chapterCount ?: 0)
                if (target527 >= 0) notesListState527.scrollToItem(target527)
            }
        }
        AlertDialog(onDismissRequest = { showNotes = false }, title = { Text("笔记（" + notes.size + "）") }, text = {
            Column {
                OutlinedTextField(value = notesFilterKeyword, onValueChange = { notesFilterKeyword = it }, label = { Text("关键词（摘录/批注）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notesFilterFrom, onValueChange = { notesFilterFrom = it }, label = { Text("起始时间戳毫秒（可选，留空不限）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (notes.isNotEmpty()) TextButton(onClick = { notesExportLauncher.launch(EntryNotes.normalizeExportFileName(book?.title, "小说笔记") + ".txt") }) { Text(if (key.startsWith("v:")) "导出笔记（仅位置）" else "导出笔记为 txt") }
                    if (visibleNotes.isNotEmpty()) TextButton(onClick = {
                                        // 第194批：筛选结果经系统剪贴板复制；保险箱来源标敏感（API33+ 打码预览），本地普通。Compose 剪贴板无法写敏感标记，故走系统 ClipboardManager。
                                        systemClipboardManager.copyText(filteredExportText, systemClipboardContext, sensitive = key.startsWith("v:"))
                                        hintText = "已复制筛选笔记"
                                    }) { Text("复制筛选结果") }
                }
                val summary = NovelHighlightNotes.filterSummary(notes.size, visibleNotes.size, notesFilter)
                if (summary.isNotEmpty()) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(8.dp))
                if (notes.isEmpty()) Text("暂无笔记。点顶栏编辑图标以当前段落记笔记。") else if (visibleNotes.isEmpty()) Text("无符合筛选条件的笔记。") else LazyColumn(state = notesListState527, modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                items(visibleNotes, key = { it.positionKey }) { b ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { stopSpeaking(); saveProgress(); val rt = NovelBookmarks.restoreTarget(b, book?.chapterCount ?: 1); pendingFraction = NovelBookmarks.anchoredFraction(b, ParagraphCopy.paragraphsOf(book?.chapterText(rt.first) ?: "").size); chapterIndex = rt.first; jumpSeq++; showNotes = false }.padding(vertical = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            val noteCurrent429 = NovelBookmarkListUi380.isCurrentChapter429(b.chapterIndex, chapterIndex, book?.chapterCount ?: 0)
                            val noteTitle429 = NovelBookmarkListUi380.bookmarkChapterTitle429(if (b.chapterIndex in 0 until (book?.chapterCount ?: 0)) book?.chapterTitle(b.chapterIndex) else null, b.chapterIndex, book?.chapterCount ?: 0)
                            val noteLine429 = if (noteTitle429.isNotEmpty()) noteTitle429 + " · " + NovelBookmarkListUi380.noteChapterLine380(b.chapterIndex, b.paragraphIndex) else NovelBookmarkListUi380.noteChapterLine380(b.chapterIndex, b.paragraphIndex)
                            Text(if (noteCurrent429) noteLine429 + "（当前）" else noteLine429, style = androidx.compose.ui.text.TextStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), fontSize = NovelBookmarkFontSize.spOf(bookmarkFontSizeIndex).sp, color = if (noteCurrent429) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { selected = noteCurrent429; contentDescription = NovelBookmarkListUi380.bookmarkRowContentDescription527(noteLine429, noteCurrent429) })
                            if (b.excerpt.isNotBlank()) Text(b.excerpt, maxLines = 3, overflow = TextOverflow.Ellipsis, fontSize = NovelBookmarkFontSize.excerptSp(bookmarkFontSizeIndex).sp)
                            if (NovelHighlightNotes.normalizeAnnotation(b.note).isNotEmpty()) Text("批注：" + NovelHighlightNotes.normalizeAnnotation(b.note), maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = NovelBookmarkFontSize.excerptSp(bookmarkFontSizeIndex).sp)
                            val noteTimeLine380 = NovelBookmarkListUi380.timeLine380(b.createdAt)
                            if (noteTimeLine380.isNotEmpty()) Text(noteTimeLine380, fontSize = NovelBookmarkFontSize.secondarySp(bookmarkFontSizeIndex).sp)
                        }
                        TextButton(onClick = { editingNovelBookmark = b }) { Text("批注") }
                        TextButton(onClick = { MediaLibrary.removeBookmark(key, b); bookmarkSeq++ }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                    }
                }
                }
            }
        }, confirmButton = { TextButton(onClick = { showNotes = false }) { Text("关闭") } })
    }

    if (showBookmarks && book != null) {
        val list = remember(bookmarkSeq, showBookmarks) { MediaLibrary.bookmarksOf(key) }
        var bookmarkQuery by remember(key) { mutableStateOf("") }
        val filteredBookmarks = remember(list, bookmarkQuery) { NovelBookmarks.filterByExcerpt(list, bookmarkQuery) }
        val bookmarksListState527 = rememberLazyListState()
        LaunchedEffect(showBookmarks) {
            if (showBookmarks) {
                val target527 = NovelBookmarkListUi380.bookmarkScrollTarget527(filteredBookmarks.map { it.chapterIndex }, chapterIndex, book?.chapterCount ?: 0)
                if (target527 >= 0) bookmarksListState527.scrollToItem(target527)
            }
        }
        AlertDialog(onDismissRequest = { showBookmarks = false }, title = { Text("书签（${filteredBookmarks.size}/${list.size}）") }, text = {
            Column {
                OutlinedTextField(value = bookmarkQuery, onValueChange = { bookmarkQuery = it }, label = { Text("按摘录搜索书签") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (list.isNotEmpty()) TextButton(onClick = { bookmarkExportLauncher.launch(EntryNotes.normalizeExportFileName(book?.title, "书签导出") + ".txt") }) { Text(if (key.startsWith("v:")) "导出书签（仅位置）" else "导出书签文本") }
                Spacer(Modifier.height(8.dp))
                if (list.isEmpty()) Text("暂无书签。点顶栏书签图标在当前位置添加。") else if (filteredBookmarks.isEmpty()) Text("没有找到包含「${NovelBookmarks.normalizeQuery(bookmarkQuery)}」的书签摘录。") else LazyColumn(state = bookmarksListState527, modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                items(filteredBookmarks, key = { it.positionKey }) { b ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = NovelBookmarkRowHeight.dpOf(bookmarkRowHeightIndex).dp).fillMaxWidth().clickable { stopSpeaking(); saveProgress(); val rt = NovelBookmarks.restoreTarget(b, book?.chapterCount ?: 1); pendingFraction = NovelBookmarks.anchoredFraction(b, ParagraphCopy.paragraphsOf(book?.chapterText(rt.first) ?: "").size); chapterIndex = rt.first; jumpSeq++; showBookmarks = false }.padding(vertical = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            val bookmarkCurrent429 = NovelBookmarkListUi380.isCurrentChapter429(b.chapterIndex, chapterIndex, book?.chapterCount ?: 0)
                            val bookmarkTitle429 = NovelBookmarkListUi380.bookmarkChapterTitle429(if (b.chapterIndex in 0 until (book?.chapterCount ?: 0)) book?.chapterTitle(b.chapterIndex) else null, b.chapterIndex, book?.chapterCount ?: 0)
                            val bookmarkLine429 = if (bookmarkTitle429.isNotEmpty()) bookmarkTitle429 + " · " + NovelBookmarkListUi380.chapterLine380(b.chapterIndex, b.paragraphIndex) else NovelBookmarkListUi380.chapterLine380(b.chapterIndex, b.paragraphIndex)
                            Text(if (bookmarkCurrent429) bookmarkLine429 + "（当前）" else bookmarkLine429, style = androidx.compose.ui.text.TextStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), fontSize = NovelBookmarkFontSize.spOf(bookmarkFontSizeIndex).sp, color = if (bookmarkCurrent429) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { selected = bookmarkCurrent429; contentDescription = NovelBookmarkListUi380.bookmarkRowContentDescription527(bookmarkLine429, bookmarkCurrent429) })
                            if (b.excerpt.isNotBlank()) Text(b.excerpt, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = NovelBookmarkFontSize.excerptSp(bookmarkFontSizeIndex).sp)
                            if (NovelBookmarkNote.summary(b.note).isNotEmpty()) Text("备注：" + NovelBookmarkNote.summary(b.note), maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = NovelBookmarkFontSize.excerptSp(bookmarkFontSizeIndex).sp)
                            val bookmarkTimeLine380 = NovelBookmarkListUi380.bookmarkTimeLine380(b.createdAt)
                            if (bookmarkTimeLine380.isNotEmpty()) Text(bookmarkTimeLine380, fontSize = NovelBookmarkFontSize.secondarySp(bookmarkFontSizeIndex).sp)
                        }
                        if (NovelBookmarkNote.canEdit(key)) TextButton(onClick = { editingNovelBookmark = b }) { Text("备注") }
                        TextButton(onClick = { MediaLibrary.removeBookmark(key, b); bookmarkSeq++ }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                    }
                }
                }
            }
        }, confirmButton = { TextButton(onClick = { showBookmarks = false }) { Text("关闭") } })
    }

    if (editingNovelBookmark != null) {
        val target = editingNovelBookmark!!
        var noteText by remember(target.positionKey, target.note) { mutableStateOf(target.note) }
        AlertDialog(onDismissRequest = { editingNovelBookmark = null }, title = { Text("书签备注 · 第 " + (target.chapterIndex + 1) + " 章" + if (target.paragraphIndex >= 0) " · 第 " + (target.paragraphIndex + 1) + " 段" else "") }, text = {
            OutlinedTextField(value = noteText, onValueChange = { noteText = it.take(EntryNotes.MAX_NOTE_CHARS) }, label = { Text("备注（200 字以内，空=清除）" + if (NovelBookmarkNote.usesEncryptedStorage(key)) " · 保险箱仅加密落盘" else "") }, modifier = Modifier.fillMaxWidth())
        }, confirmButton = {
            TextButton(onClick = { if (MediaLibrary.setNovelBookmarkNote(key, target, noteText)) { bookmarkSeq++ }; editingNovelBookmark = null }) { Text("保存") }
        }, dismissButton = { TextButton(onClick = { editingNovelBookmark = null }) { Text("取消") } })
    }

    // 全文搜索：仅对内存中的章节文本搜索，结果片段不落盘（保险箱小说同样只在内存进行）
    if (showFullTextSearch && book != null) {
        val current = book!!
        var searchQuery by remember(current.title) { mutableStateOf("") }
        // 第188批：全文搜索字段态，拼音组合中不触发正文搜索，上屏后才提交
        var searchFieldValue by remember(current.title) { mutableStateOf(TextFieldValue("")) }
        val result = remember(current, searchQuery) {
            if (FullTextSearch.normalizeKeyword(searchQuery).isEmpty()) null
            else FullTextSearch.search(current.chapterCount, searchQuery) { i -> current.chapterTitle(i) to current.chapterText(i) }
        }
        AlertDialog(
            onDismissRequest = { showFullTextSearch = false },
            title = { Text("全文搜索") },
            text = {
                Column {
                    OutlinedTextField(
                        value = searchFieldValue,
                        onValueChange = { field ->
                            searchFieldValue = field
                            if (ImeConfirmPolicy.shouldCommitSearchText(field.composition != null)) searchQuery = field.text
                        },
                        label = { Text("搜索正文关键词") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        // 第579批：全文搜索字段补尾部清空钮（与目录搜索字段同源，原文非空即显），清空双轨状态回提示行
                        trailingIcon = {
                            if (TextEncodingRules.searchClearVisible579(searchFieldValue.text)) {
                                IconButton(onClick = { searchQuery = ""; searchFieldValue = TextFieldValue("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "清空搜索")
                                }
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    if (result == null) {
                        Text("输入关键词，在全部章节正文中搜索", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    } else if (result.hits.isEmpty()) {
                        Text(TextEncodingRules.searchNoHitText436(searchQuery), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { contentDescription = FullTextSearch.noHitContentDescription547(searchQuery) })
                    } else {
                        Text(
                            FullTextSearch.hitCountLine537(result.hits.size, result.truncated),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { contentDescription = FullTextSearch.hitCountLine537(result.hits.size, result.truncated) }
                        )
                        LazyColumn(modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                            items(result.hits, key = { hit -> "${hit.chapterIndex}:${hit.charOffset}" }) { hit ->
                                Column(
                                    modifier = Modifier.heightIn(min = SearchResultRowHeight.dpOf(searchResultRowHeightIndex).dp).fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = FullTextSearch.hitRowContentDescription537(hit) }.clickable {
                                        stopSpeaking()
                                        saveProgress()
                                        pendingFraction = hit.fraction
                                        chapterIndex = ReaderBounds.chapterIndexClamped(hit.chapterIndex, current.chapterCount)
                                        jumpSeq++
                                        showFullTextSearch = false
                                    }.padding(vertical = 8.dp)
                                ) {
                                    Text(hit.chapterTitle, fontSize = SearchResultFontSize.titleSpOf(searchResultFontSizeIndex).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(hit.snippet, fontSize = SearchResultFontSize.spOf(searchResultFontSizeIndex).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFullTextSearch = false }) { Text("关闭") } }
        )
    }

    // 目录
    if (showCatalog && book != null) {
        val current = book!!
        var catalogQuery by remember(current.title) { mutableStateOf("") }
        // 第188批：目录搜索字段态，组合中不触发章节标题过滤
        var catalogFieldValue by remember(current.title) { mutableStateOf(TextFieldValue("")) }
        val listState = rememberLazyListState()
        LaunchedEffect(showCatalog) {
            if (showCatalog) {
                // 第520批：滚动落点走筛选后可见位置（旧 chapterIndex 直滚在筛选态滚错行），当前章不在可见集则跳过
                val tocTarget520 = ChapterProgress.tocVisibleScrollTarget520(ChapterFilter.filteredIndices((0 until book!!.chapterCount).map { book!!.chapterTitle(it) }, catalogQuery), chapterIndex, book!!.chapterCount)
                if (tocTarget520 >= 0) listState.scrollToItem(tocTarget520)
            }
        }
        val titles = remember(current) { (0 until current.chapterCount).map { current.chapterTitle(it) } }
        val visibleIndices = remember(titles, catalogQuery) { ChapterFilter.filteredIndices(titles, catalogQuery) }
        AlertDialog(
            onDismissRequest = { showCatalog = false },
            title = { Text("目录（${current.chapterCount} 章）") },
            text = {
                Column {
                    val totalChars = remember(current) { var t = 0L; for (i in 0 until current.chapterCount) t += current.chapterText(i).length; t }
                    val withinFraction = if (scrollState.maxValue > 0) (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f) else 0f
                    // 第301批：剩余估算进度改含当前章内比例，避免刚翻入新章即按整章已读低估剩余（与 ChapterProgress.overallPercent 同口径）
                    val estFraction = if (current.chapterCount > 0) (chapterIndex.coerceIn(0, current.chapterCount - 1).toFloat() + withinFraction) / current.chapterCount.toFloat() else 0f
                    val est = ReadingTimeEstimate.estimate(totalChars, estFraction, ReadingSpeed.cpmOf(readingSpeedIndex))
                    val chapterChars = remember(current, chapterIndex) { if (chapterIndex in 0 until current.chapterCount) current.chapterText(chapterIndex).length.toLong() else 0L }
                    val chapterLine = ReadingTimeEstimate.chapterLine(ReadingTimeEstimate.chapterMinutes(chapterIndex, current.chapterCount, chapterChars, ReadingSpeed.cpmOf(readingSpeedIndex)))
                    val tocHeaderLine547 = "全书约 ${est.totalChars} 字 · 预计 " + ReadingTimeEstimate.formatMinutes(est.totalMinutes) + " · 剩余 " + ReadingTimeEstimate.formatMinutes(est.remainingMinutes) + if (chapterLine.isNotEmpty()) " \u00b7 " + chapterLine else ""
                    Text(
                        tocHeaderLine547,
                        fontSize = NovelBarFontSize.spOf(barFontSizeIndex).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 4.dp).semantics { contentDescription = ChapterProgress.tocHeaderContentDescription547(tocHeaderLine547) }
                    )
                    OutlinedTextField(
                        value = catalogFieldValue,
                        onValueChange = { field ->
                            catalogFieldValue = field
                            if (ImeConfirmPolicy.shouldCommitSearchText(field.composition != null)) catalogQuery = field.text
                        },
                        label = { Text("按章节标题搜索") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            if (catalogFieldValue.text.isNotEmpty()) {
                                IconButton(onClick = { catalogQuery = ""; catalogFieldValue = TextFieldValue("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "清空搜索")
                                }
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    if (visibleIndices.isEmpty()) {
                        Text(
                            ChapterFilter.tocNoHitText547(catalogQuery),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { contentDescription = ChapterFilter.tocNoHitContentDescription547(catalogQuery) }
                        )
                    } else {
                        LazyColumn(state = listState, modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                            items(visibleIndices, key = { it }) { index ->
                                val chapterState = ChapterProgress.stateOf(index, chapterIndex, current.chapterCount)
                                // 第384批（防拆行）：行文本在闭包内先拼后用、括号锁定拼接结合序，序号为空时不留前导空格
                                val tocTitle429 = ChapterProgress.tocTitleDisplay429(current.chapterTitle(index), index, current.chapterCount)
                                val tocLine384 = ChapterProgress.marker(chapterState) + ChapterProgress.tocIndexText384(index, current.chapterCount) + (if (ChapterProgress.tocIndexText384(index, current.chapterCount).isNotEmpty()) " " else "") + tocTitle429 + ChapterProgress.suffixText(chapterState)
                                // 第364批：当前章行底色（与邻行同色时高亮只剩字色易混，此口径当前行才开底色，目录行其余不变）
                                val tocHighlightedRow364 = ChapterProgress.isHighlightedRow(index, chapterIndex, current.chapterCount)
                                // 第575批：字数副行先算后拼整行读屏（与可见副行同源），容器只留一条合并描述，子文本不再各自停靠
                                val tocWordSuffix575 = ChapterWordCount.suffix(index, current.chapterCount, current.chapterText(index).length.toLong())
                                val tocRowDesc575 = ChapterProgress.tocRowContentDescription575(tocLine384, chapterState, tocWordSuffix575)
                                Column(modifier = Modifier.fillMaxWidth().heightIn(min = TocRowHeight.dpOf(tocRowHeightIndex).dp).background(if (tocHighlightedRow364) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)).clickable {
                                            stopSpeaking()
                                            saveProgress()
                                            chapterIndex = index
                                            showCatalog = false
                                        }.clearAndSetSemantics { selected = ChapterProgress.isHighlightedRow(index, chapterIndex, current.chapterCount); contentDescription = tocRowDesc575 }.padding(vertical = 12.dp, horizontal = 4.dp)) {
                                Text(
                                    // 第384批：行首序号只报一基章号（总章数已由抽屉标题单报、筛选期序号仍为全书序不变），已读当前标记与后缀口径不变
                                    text = tocLine384,
                                    color = if (index == chapterIndex) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = TocFontSize.spOf(tocFontSizeIndex).sp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                // 第364批：字数副行加单行省略（字数上限本身不长，但与标题同宽时超宽不撑行）
                                // 第384批：字数副行次要色随已读态变暗两档走主题次要色（未读与当前保全字色、已读弱化），长串仍单行省略
                                // 第575批：副行可见文案消费先算的 tocWordSuffix575（与行读屏整句同源），行容器已合并描述故本行不再单独设语义
                                if (tocWordSuffix575.isNotEmpty()) Text(text = tocWordSuffix575, fontSize = TocFontSize.secondarySp(tocFontSizeIndex).sp, color = if (ChapterProgress.wordSuffixUsesVariant384(chapterState)) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { catalogExportLauncher.launch(ChapterCatalogExport.defaultFileName(key, current.title)) }) { Text(if (key.startsWith("v:")) "导出清单（仅位置）" else "导出章节清单") }
                    TextButton(onClick = { showCatalog = false }) { Text("关闭") }
                }
            }
        )
    }

    if (showGroups && book != null) {
        GroupPickerDialog(
            type = MediaLibrary.TYPE_NOVEL,
            itemKey = key,
            itemTitle = book!!.title.ifBlank { name },
            onDismiss = { showGroups = false }
        )
    }

    // 可点击的水印式提示：设置面板打开时点击空白处关闭
    if (showSettings) {
        LaunchedEffect(Unit) { }
    }
}

/** 第323批：分段纯逻辑收口至 TtsSegments（换行优先、句末标点次之、小数点不算句末）；此处仅保留转发以兼容既有调用点。 */
private fun splitForTts(text: String, limit: Int): List<String> = TtsSegments.split(text, limit)
