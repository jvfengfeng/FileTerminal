/*
 * 媒体库界面：小说 / 漫画 / 视频 三个内置查看器共用的分组与最近记录（统一 Material 3 风格）。
 */

package me.zhanghai.android.files.ui.media

import android.os.Environment
import me.zhanghai.android.files.ui.player.ContrastFix153
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.ui.window.DialogProperties
import me.zhanghai.android.files.vault.SecureDialogRules
import me.zhanghai.android.files.library.MediaProgress
import me.zhanghai.android.files.library.DateBoundRules
import me.zhanghai.android.files.library.MediaEntry
import me.zhanghai.android.files.library.ContinueLimit
import me.zhanghai.android.files.library.CoverCorner
import me.zhanghai.android.files.library.GridTitleLines
import me.zhanghai.android.files.library.GridTitleFontSize
import me.zhanghai.android.files.library.SubtitleFontSize
import me.zhanghai.android.files.library.GroupHeaderFontSize
import me.zhanghai.android.files.library.TagChipFontSize
import me.zhanghai.android.files.library.FilterChipFontSize
import me.zhanghai.android.files.library.LibrarySearchFontSize
import me.zhanghai.android.files.library.LibraryTopBarFontSize
import me.zhanghai.android.files.library.BottomNavFontSize
import me.zhanghai.android.files.library.GridSpacing
import me.zhanghai.android.files.library.ListSpacing
import me.zhanghai.android.files.library.MediaLibraryQuery
import me.zhanghai.android.files.library.TransientSelection
import me.zhanghai.android.files.vault.SearchKeywordGuard
import me.zhanghai.android.files.library.ResponsiveLayout
import me.zhanghai.android.files.library.RandomOnePicker
import me.zhanghai.android.files.library.ReadingMilestones
import me.zhanghai.android.files.library.MonthlyReadingReport
import me.zhanghai.android.files.library.MangaPageSpeed
import me.zhanghai.android.files.library.RecentWatched
import me.zhanghai.android.files.library.LibraryGlobalSearch
import me.zhanghai.android.files.library.LibrarySearchBarUi
import me.zhanghai.android.files.library.EntryNotes
import me.zhanghai.android.files.library.MediaLibraryOverviewCalc
import me.zhanghai.android.files.library.MediaReadState
import me.zhanghai.android.files.library.MediaSortOrder
import me.zhanghai.android.files.library.MediaStateFilter
import me.zhanghai.android.files.library.GroupNameValidation
import me.zhanghai.android.files.library.DisplayNameValidation
import me.zhanghai.android.files.library.RecentOpenedFormat
import me.zhanghai.android.files.library.BatchTags
import me.zhanghai.android.files.library.BatchRating
import me.zhanghai.android.files.library.BatchNote
import me.zhanghai.android.files.library.BatchEditReport
import me.zhanghai.android.files.library.StaleLibraryItems
import me.zhanghai.android.files.library.CardInfoDedup
import me.zhanghai.android.files.library.LibraryOpenGuard
import me.zhanghai.android.files.library.ProgressSummaryText
import me.zhanghai.android.files.library.DialogText
import me.zhanghai.android.files.library.A11yLabels
import me.zhanghai.android.files.library.SmartGroups
import me.zhanghai.android.files.library.MediaSize
import me.zhanghai.android.files.library.TagFilter
import me.zhanghai.android.files.library.RatingStats
import me.zhanghai.android.files.library.GroupStats
import me.zhanghai.android.files.library.TagStats
import me.zhanghai.android.files.library.TagExportList
import me.zhanghai.android.files.vault.VaultTags
import me.zhanghai.android.files.library.VideoPlaylistExport
import me.zhanghai.android.files.library.FavoriteStats
import me.zhanghai.android.files.library.TypeCompletion
import me.zhanghai.android.files.library.UngroupedStats
import me.zhanghai.android.files.library.BookmarkStats
import me.zhanghai.android.files.library.RecentOpenStats
import me.zhanghai.android.files.library.OverviewExport
import me.zhanghai.android.files.library.OverviewScopedStats
import me.zhanghai.android.files.library.ReadingCalendar
import me.zhanghai.android.files.library.ReadingWeekGoal

import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.library.LibraryBackupJson
import me.zhanghai.android.files.library.LibraryBackupData
import me.zhanghai.android.files.library.BackupImportPreview
import me.zhanghai.android.files.library.GroupExportList
import me.zhanghai.android.files.library.LibraryExportList
import me.zhanghai.android.files.library.MediaItem
import me.zhanghai.android.files.library.MediaGroup
import me.zhanghai.android.files.core.content.ContentStores
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import me.zhanghai.android.files.reader.ImageDecodeRules
import java.io.ByteArrayOutputStream
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.hoverable
import me.zhanghai.android.files.ui.PointerInputPolicy
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import me.zhanghai.android.files.library.CacheUsage
import me.zhanghai.android.files.library.DuplicateDetection
import androidx.compose.material.icons.filled.Edit
// 第503批：条目菜单项图标分化（与 CardInfoDedup.menuItemIcon503 同源，替代四项同 Edit 图标）
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import me.zhanghai.android.files.ui.ImeConfirmPolicy
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import me.zhanghai.android.files.library.DisplayScaleRules
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.app.AppActivity
import me.zhanghai.android.files.ui.reader.MangaReaderActivity
import me.zhanghai.android.files.ui.reader.NovelReaderActivity
import me.zhanghai.android.files.ui.player.PlayerActivity
import me.zhanghai.android.files.ui.reader.PdfReaderActivity
import me.zhanghai.android.files.core.ui.AppTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaLibraryActivity : AppActivity() {
    companion object {
        private const val EXTRA_TAB = "library_tab"
        private const val EXTRA_SCOPE = "library_scope"
        private const val EXTRA_ADD_KEY = "library_add_key"
        private const val EXTRA_ADD_TITLE = "library_add_title"

        fun createIntent(
            context: Context,
            type: String = MediaLibrary.TYPE_NOVEL,
            scope: String = MediaLibrary.SCOPE_LOCAL,
            addKey: String? = null,
            addTitle: String? = null
        ): Intent =
            Intent(context, MediaLibraryActivity::class.java)
                .putExtra(EXTRA_TAB, type)
                .putExtra(EXTRA_SCOPE, scope)
                .putExtra(EXTRA_ADD_KEY, addKey)
                .putExtra(EXTRA_ADD_TITLE, addTitle)
    }

    private var vaultScope = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tab = intent.getStringExtra(EXTRA_TAB) ?: MediaLibrary.TYPE_NOVEL
        vaultScope = intent.getStringExtra(EXTRA_SCOPE) == MediaLibrary.SCOPE_VAULT
        if (vaultScope) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        val addKey = intent.getStringExtra(EXTRA_ADD_KEY)
        val addTitle = intent.getStringExtra(EXTRA_ADD_TITLE)
        setContent {
            AppTheme {
                MediaLibraryRoot(
                    initialType = tab,
                    vaultScope = vaultScope,
                    addKey = addKey,
                    addTitle = addTitle,
                    onExit = { finish() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (vaultScope) ContentStores.vault?.onVaultUiStarted()
    }

    override fun onStop() {
        super.onStop()
        if (vaultScope) ContentStores.vault?.onVaultUiStopped()
    }
}

private val LIB_TYPES = listOf(
    MediaLibrary.TYPE_NOVEL to "小说",
    MediaLibrary.TYPE_MANGA to "漫画",
    MediaLibrary.TYPE_VIDEO to "视频",
    MediaLibrary.TYPE_PDF to "PDF"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaLibraryRoot(
    initialType: String,
    vaultScope: Boolean,
    addKey: String?,
    addTitle: String?,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val version by MediaLibrary.version.collectAsStateWithLifecycle()
    val unlocked by ContentStores.vaultOrThrow.unlocked.collectAsStateWithLifecycle()
    // 第569批：本会话曾解锁标记（同 558 播放器与 501 标题口径）——冷启动未解锁不得误报自动上锁
    var everUnlocked569 by remember { mutableStateOf(false) }
    LaunchedEffect(unlocked) { if (unlocked) everUnlocked569 = true }
    val dataScope = if (vaultScope) MediaLibrary.SCOPE_VAULT else MediaLibrary.SCOPE_LOCAL
    val topBarPrefs = remember { context.getSharedPreferences("library_ui", Context.MODE_PRIVATE) }
    var topBarFontSizeIndex by remember { mutableStateOf(LibraryTopBarFontSize.restoreIndex(topBarPrefs.getInt(LibraryTopBarFontSize.PREF_KEY, LibraryTopBarFontSize.DEFAULT_INDEX))) }
    var bottomNavFontSizeIndex by remember { mutableStateOf(BottomNavFontSize.restoreIndex(topBarPrefs.getInt(BottomNavFontSize.PREF_KEY, BottomNavFontSize.DEFAULT_INDEX))) }
    if (vaultScope && !unlocked) {
        // 第569批：锁定退出 Toast 取真实两参（曾解锁分档回自动/已上锁句），不再硬编码恒报自动上锁
        val lockedToast420 = me.zhanghai.android.files.vault.PasscodeInputRules.vaultLockedExitToast569(vaultScope, everUnlocked569)
        LaunchedEffect(Unit) { if (lockedToast420.isNotEmpty()) { android.widget.Toast.makeText(context, lockedToast420, android.widget.Toast.LENGTH_SHORT).show() }; onExit() }
        return
    }

    var type by rememberSaveable { mutableStateOf(initialType) }
    var selectedGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSmartKind by rememberSaveable { mutableStateOf<String?>(null) }
    var rootGroupFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var showOverview by remember { mutableStateOf(false) }
    var showTopOverflow by remember { mutableStateOf(false) }
    var showRandomOne by remember { mutableStateOf(false) }
    var showRecentWatched by remember { mutableStateOf(false) }
    var confirmClearWatched by remember { mutableStateOf(false) }
    var randomOneEntry by remember { mutableStateOf<MediaEntry?>(null) }
    var randomOneAllEntries by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var randomOneCandidates by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var showWeekGoalDialog by remember { mutableStateOf(false) }
    var weekGoalText by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showAddLibraryDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MediaGroup?>(null) }
    var deleteTarget by remember { mutableStateOf<MediaGroup?>(null) }
    var staleDetection by remember { mutableStateOf<StaleLibraryItems.Detection?>(null) }
    var staleScopeResult by remember { mutableStateOf<StaleLibraryItems.ScopeResult?>(null) }
    var showStaleConfirm by remember { mutableStateOf(false) }
    var staleScanning by remember { mutableStateOf(false) }
    // 第169批：备份导入二次确认（解析成功先预演汇总，确认后才合并；取消不改现有数据）
    var pendingImport by remember { mutableStateOf<LibraryBackupData?>(null) }
    var pendingImportSummary by remember { mutableStateOf<BackupImportPreview.Summary?>(null) }
    var showCacheDialog by remember { mutableStateOf(false) }
    var showDuplicateDialog by remember { mutableStateOf(false) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var globalSearchQuery by rememberSaveable { mutableStateOf("") }
    // 第188批：全局搜索字段态（含组合 composition），组合中不触发过滤计数
    var globalSearchFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    // 第143批：全局搜索词在保险箱作用域锁定时同步清零并关闭搜索框（此前仅详情页 queryText 有锁定清理，
    // 全局搜索词经 rememberSaveable 跨锁定存活，解锁后首帧会恢复上次保险箱搜索词与结果计数）
    LaunchedEffect(unlocked, vaultScope) {
        if (vaultScope && !unlocked) {
            globalSearchQuery = SearchKeywordGuard.clearedOnLock(dataScope, unlocked, globalSearchQuery)
            globalSearchFieldValue = TextFieldValue(SearchKeywordGuard.clearedOnLock(dataScope, unlocked, globalSearchQuery))
            showGlobalSearch = false
        }
    }
    var globalSearchSeq by remember { mutableStateOf(0) }
    var menuGroupId by remember { mutableStateOf<String?>(null) }

    fun visible(key: String): Boolean =
        MediaLibrary.keyScope(key) == dataScope && (!vaultScope || unlocked)

    fun notify(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                val json = LibraryBackupJson.toJson(MediaLibrary.backupSnapshot(), System.currentTimeMillis())
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { notify("备份已导出") }
            } catch (e: Exception) { withContext(Dispatchers.Main) { notify("导出失败：${e.message ?: "未知错误"}") } }
        }
    }
    val exportListLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                val items = MediaLibrary.libraryItems(type, dataScope)
                val text = LibraryExportList.format(items, MediaLibrary.progresses(type, dataScope))
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { notify("条目清单已导出") }
            } catch (e: Exception) { withContext(Dispatchers.Main) { notify("清单导出失败：${e.message ?: "未知错误"}") } }
        }
    }
    val tagExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                val entries = LIB_TYPES.flatMap { (tp, _) -> MediaLibraryQuery.entries(MediaLibrary.libraryItems(tp, dataScope), MediaLibrary.progresses(tp, dataScope)) }
                val text = TagExportList.formatEntries(dataScope, entries)
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { notify("标签清单已导出") }
            } catch (e: Exception) { withContext(Dispatchers.Main) { notify("标签清单导出失败：" + (e.message ?: "未知错误")) } }
        }
    }
    val videoPlaylistExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                val items = MediaLibrary.libraryItems(MediaLibrary.TYPE_VIDEO, dataScope)
                val progresses = MediaLibrary.progresses(MediaLibrary.TYPE_VIDEO, dataScope).associateBy { it.key }
                val entries = items.map { item ->
                    val progress = progresses[item.key]
                    VideoPlaylistExport.Entry(item.key, item.title, progress?.value ?: 0L, progress?.total ?: 0L)
                }
                val text = VideoPlaylistExport.format(entries)
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { notify("视频播放列表已导出") }
            } catch (e: Exception) { withContext(Dispatchers.Main) { notify("播放列表导出失败：" + (e.message ?: "未知错误")) } }
        }
    }
    val videoPlaylistImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) } ?: throw IllegalArgumentException("无法读取文件")
                val result = VideoPlaylistExport.parse(text) { candidate -> java.io.File(candidate).exists() }
                var added = 0
                for (imported in result.imported) {
                    val key = "f:" + imported.path
                    val before = MediaLibrary.libraryItems(MediaLibrary.TYPE_VIDEO, dataScope).any { it.key == key }
                    MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, key, imported.title)
                    if (!before) added++
                }
                val summary = "导入视频播放列表：" + result.imported.size + " 行可导入（新增 " + added + " 项）" + if (result.invalidCount > 0) "，失效 " + result.invalidCount + " 行" else ""
                withContext(Dispatchers.Main) { notify(summary) }
            } catch (e: Exception) { withContext(Dispatchers.Main) { notify("播放列表导入失败：" + (e.message ?: "未知错误")) } }
        }
    }
    val overviewExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                val entries = LIB_TYPES.flatMap { (tp, _) -> MediaLibraryQuery.entries(MediaLibrary.libraryItems(tp, dataScope), MediaLibrary.progresses(tp, dataScope)) }
                val groupedKeys = LIB_TYPES.flatMap { (tp, _) -> MediaLibrary.groups(tp, dataScope) }.flatMap { g -> MediaLibrary.groupItems(g.id).map { it.key } }.toSet()
                val bCounts = MediaLibrary.bookmarkCountsByKey()
                val text = OverviewExport.format(
                    dataScope,
                    MediaLibraryOverviewCalc.compute(entries),
                    RatingStats.scopedDistribution(entries, dataScope),
                    FavoriteStats.scopedCounts(entries, dataScope),
                    UngroupedStats.scopedCounts(entries, dataScope, groupedKeys),
                    BookmarkStats.countsFromMaps(bCounts.novel, bCounts.manga, bCounts.pdf, bCounts.video, dataScope),
                    RecentOpenStats.scopedCounts(entries, dataScope, System.currentTimeMillis())
                )
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { notify("统计摘要已导出") }
            } catch (e: Exception) { withContext(Dispatchers.Main) { notify("统计导出失败：" + (e.message ?: "未知错误")) } }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) } ?: throw IllegalArgumentException("无法读取文件")
                val parsed = LibraryBackupJson.parse(text)
                // 第137批：空备份（合法 JSON 但无条目）给明确提示，不与「导入完成 0 项」混淆
                if (parsed.items.isEmpty() && parsed.groups.isEmpty() && parsed.progresses.isEmpty()) throw IllegalArgumentException("备份内容为空（没有可导入的条目）")
                val summary = BackupImportPreview.summarize(MediaLibrary.backupSnapshot(), parsed)
                withContext(Dispatchers.Main) { pendingImport = parsed; pendingImportSummary = summary }
            } catch (e: IllegalArgumentException) { withContext(Dispatchers.Main) { notify("导入失败：${e.message}") } }
            catch (e: Exception) { withContext(Dispatchers.Main) { notify("导入失败：${e.message ?: "文件损坏"}，现有数据未改动") } }
        }
    }

    fun actualName(key: String, fallback: String): String =
        if (key.startsWith("v:")) {
            ContentStores.vaultOrThrow.findNode(key.removePrefix("v:"))?.name ?: fallback
        } else {
            java.io.File(key.removePrefix("f:")).name.ifEmpty { fallback }
        }

    fun openItem(key: String, title: String, itemType: String) {
        val realName = actualName(key, title)
        // 第 107 批：跳转前可用性拦截（锁定/节点缺失/本地源文件缺失），
        // 避免已删条目仍启动阅读器靠内部错误页兜底；视频 vault 节点缺失分支与此重叠时下方保留。
        val vaultNodeExists = if (key.startsWith("v:")) ContentStores.vaultOrThrow.findNode(key.removePrefix("v:")) != null else false
        val localFileExists = if (key.startsWith("f:")) java.io.File(key.removePrefix("f:")).exists() else false
        val unavailable = LibraryOpenGuard.reason(key, unlocked, vaultNodeExists, localFileExists)
        if (unavailable != LibraryOpenGuard.Reason.NONE) {
            notify(LibraryOpenGuard.message(unavailable))
            return
        }
        when {
            itemType == MediaLibrary.TYPE_NOVEL -> {
                val intent = if (key.startsWith("v:")) {
                    NovelReaderActivity.createVaultIntent(context, key.removePrefix("v:"), realName)
                } else {
                    NovelReaderActivity.createLocalIntent(context, key.removePrefix("f:"), realName)
                }
                context.startActivity(intent)
            }
            itemType == MediaLibrary.TYPE_VIDEO -> {
                if (key.startsWith("v:")) {
                    val node = ContentStores.vaultOrThrow.findNode(key.removePrefix("v:"))
                    if (node == null) {
                        notify("视频已不在保险箱中")
                    } else {
                        context.startActivity(
                            PlayerActivity.createVaultIntent(context, listOf(node), 0)
                        )
                    }
                } else {
                    context.startActivity(
                        PlayerActivity.createLocalIntent(
                            context, listOf(key.removePrefix("f:")), listOf(title), 0
                        )
                    )
                }
            }
            itemType == MediaLibrary.TYPE_MANGA -> {
                val intent = if (key.startsWith("v:")) {
                    MangaReaderActivity.createVaultIntent(context, key.removePrefix("v:"), realName)
                } else {
                    MangaReaderActivity.createLocalIntent(context, key.removePrefix("f:"), realName)
                }
                context.startActivity(intent)
            }
            itemType == MediaLibrary.TYPE_PDF -> {
                val intent = if (key.startsWith("v:")) {
                    PdfReaderActivity.createVaultIntent(context, key.removePrefix("v:"), realName)
                } else {
                    PdfReaderActivity.createLocalIntent(context, key.removePrefix("f:"), realName)
                }
                context.startActivity(intent)
            }
            else -> notify("不支持的媒体类型")
        }
    }

    fun openGroupPlaylist(groupId: String) {
        val items = MediaLibrary.groupItems(groupId).filter { visible(it.key) }
        if (items.isEmpty()) {
            notify(if (vaultScope) "分组为空或内容已不在保险箱" else "分组为空")
            return
        }
        when (type) {
            MediaLibrary.TYPE_VIDEO -> {
                if (vaultScope) {
                    val nodes = items.mapNotNull { ContentStores.vaultOrThrow.findNode(it.key.removePrefix("v:")) }
                    if (nodes.isEmpty()) {
                        notify("视频已不在保险箱中")
                    } else {
                        context.startActivity(PlayerActivity.createVaultIntent(context, nodes, 0))
                    }
                } else {
                    val playable = items.filter { java.io.File(it.key.removePrefix("f:")).exists() }
                    if (playable.isEmpty()) {
                        notify("分组内源文件均不存在，可能已被移动或删除")
                    } else {
                        if (playable.size < items.size) notify("已跳过 " + (items.size - playable.size) + " 个源文件不存在的条目")
                        context.startActivity(
                            PlayerActivity.createLocalIntent(
                                context,
                                playable.map { it.key.removePrefix("f:") },
                                playable.map { it.title },
                                0
                            )
                        )
                    }
                }
            }
            else -> {
                val first = items.firstOrNull() ?: return
                openItem(first.key, first.title, type)
            }
        }
    }

    BackHandler {
        if (showGlobalSearch) {
            showGlobalSearch = false
        } else if (selectedSmartKind != null) {
            selectedSmartKind = null
        } else if (selectedGroupId != null) {
            selectedGroupId = null
        } else {
            onExit()
        }
    }

    // 第595批：详情态顶栏标题同源取组名（与下方详情 remember 同键组名），总览态回原库名；智能分组详情态回其标题短标题
    val detailTopGroup595 = remember(version, selectedGroupId, type, dataScope) { if (selectedGroupId == null) null else MediaLibrary.groups(type, dataScope).firstOrNull { it.id == selectedGroupId } }
    val detailTopSmart595 = remember(version, type, dataScope, selectedSmartKind) { if (selectedSmartKind == null) null else { val es595 = MediaLibraryQuery.entries(MediaLibrary.libraryItems(type, dataScope), MediaLibrary.progresses(type, dataScope)); SmartGroups.groups(es595, dataScope, System.currentTimeMillis()).firstOrNull { it.kind.name == selectedSmartKind } } }
    fun detailTopBarTitleText595(vault: Boolean, gid: String?, sk: String?): String {
        val base595 = if (vault) "保险箱媒体库" else "媒体库"
        if (gid == null && sk == null) return base595
        val name595 = detailTopGroup595?.name ?: detailTopSmart595?.title
        return if (name595.isNullOrEmpty()) base595 else GroupStats.detailTopBarTitle595(name595)
    }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                // 第595批：详情态顶栏标题回分组名短标题（与详情头分工不重复报库名），总览态回原库名；分组名长时走 348 中段截断、空名回「分组」，读屏由详情头 540 整句承载不变
                title = { Text(detailTopBarTitleText595(vaultScope, selectedGroupId, selectedSmartKind), fontSize = LibraryTopBarFontSize.spOf(topBarFontSizeIndex).sp) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectedSmartKind != null) selectedSmartKind = null
                        else if (selectedGroupId != null) selectedGroupId = null else onExit()
                    }) {
                        val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回", modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) })
                    }
                },
                actions = {
                    if (selectedGroupId == null && selectedSmartKind == null) {
                        IconButton(onClick = { showAddLibraryDialog = true }) {
                            Icon(Icons.Filled.LibraryAdd, contentDescription = "添加到媒体库")
                        }
                        IconButton(onClick = { globalSearchSeq++; showGlobalSearch = true }) {
                            Icon(Icons.Filled.Search, contentDescription = "全局搜索")
                        }
                        IconButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = "新建分组")
                        }
                        IconButton(onClick = { showOverview = true }) {
                            Icon(Icons.Filled.Assessment, contentDescription = "统计总览")
                        }
                        Box {
                            IconButton(onClick = { showTopOverflow = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "更多操作") }
                            DropdownMenu(expanded = showTopOverflow, onDismissRequest = { showTopOverflow = false }) {
                                DropdownMenuItem(text = { Text("导出备份") }, leadingIcon = { Icon(Icons.Filled.FileDownload, contentDescription = null) }, onClick = { showTopOverflow = false; exportLauncher.launch("fileterminal-library-backup.json") })
                                DropdownMenuItem(text = { Text("导入备份") }, leadingIcon = { Icon(Icons.Filled.FileUpload, contentDescription = null) }, onClick = { showTopOverflow = false; importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) })
                                DropdownMenuItem(text = { Text("导出条目清单") }, leadingIcon = { Icon(Icons.Filled.List, contentDescription = null) }, onClick = { showTopOverflow = false; exportListLauncher.launch("fileterminal-library-list.txt") })
                                DropdownMenuItem(text = { Text("导出标签清单") }, leadingIcon = { Icon(Icons.Filled.List, contentDescription = null) }, onClick = { showTopOverflow = false; tagExportLauncher.launch("fileterminal-tags.txt") })
                                DropdownMenuItem(text = { Text("导出视频播放列表") }, leadingIcon = { Icon(Icons.Filled.FileDownload, contentDescription = null) }, onClick = { showTopOverflow = false; videoPlaylistExportLauncher.launch("fileterminal-video-playlist.txt") })
                                DropdownMenuItem(text = { Text("导入视频播放列表") }, leadingIcon = { Icon(Icons.Filled.FileUpload, contentDescription = null) }, onClick = { showTopOverflow = false; videoPlaylistImportLauncher.launch(arrayOf("text/plain", "*/*")) })
                                DropdownMenuItem(text = { Text("随机一本") }, leadingIcon = { Icon(Icons.Filled.Shuffle, contentDescription = null) }, onClick = {
                                    showTopOverflow = false
                                    val all = LIB_TYPES.flatMap { (tp, _) -> MediaLibraryQuery.entries(MediaLibrary.libraryItems(tp, dataScope), MediaLibrary.progresses(tp, dataScope)) }
                                    randomOneAllEntries = all
                                    val pool = RandomOnePicker.candidates(all, dataScope)
                                    randomOneCandidates = pool
                                    randomOneEntry = RandomOnePicker.pick(all, dataScope)
                                    showRandomOne = true
                                })
                                DropdownMenuItem(text = { Text("视频最近观看") }, leadingIcon = { Icon(Icons.Filled.History, contentDescription = null) }, onClick = { showTopOverflow = false; showRecentWatched = true })
                                DropdownMenuItem(text = { Text("清理失效条目") }, leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null) }, onClick = {
                                    showTopOverflow = false
                                    if (!staleScanning) {
                                        scope.launch {
                                            staleScanning = true
                                            val detection = withContext(Dispatchers.IO) {
                                                val items = LIB_TYPES.flatMap { (tp, _) -> MediaLibrary.libraryItems(tp, dataScope) }
                                                StaleLibraryItems.detectInScope(
                                                    items = items,
                                                    scope = dataScope,
                                                    vaultUnlocked = unlocked,
                                                    localExists = { path -> java.io.File(path).exists() },
                                                    vaultNodeExists = { nodeId -> runCatching { ContentStores.vaultOrThrow.findNode(nodeId) != null }.getOrDefault(false) },
                                                    localStorageMounted = Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED
                                                )
                                            }
                                            staleScanning = false
                                            staleScopeResult = detection
                                            if (detection.hasStale) showStaleConfirm = true
                                            else notify("没有失效条目（已检测本地 " + detection.checkedLocalCount + " 项" + if (vaultScope) "、保险箱 " + detection.checkedVaultCount + " 项" else "")
                                        }
                                    }
                                })
                                DropdownMenuItem(text = { Text("缓存管理") }, leadingIcon = { Icon(Icons.Filled.CleaningServices, contentDescription = null) }, onClick = { showTopOverflow = false; showCacheDialog = true })
                                DropdownMenuItem(text = { Text("重复检测") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) }, onClick = { showTopOverflow = false; showDuplicateDialog = true })
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = LIB_TYPES.indexOfFirst { it.first == type }.coerceAtLeast(0)) {
                LIB_TYPES.forEach { (tabType, label) ->
                    Tab(
                        selected = type == tabType,
                        onClick = {
                            type = tabType
                            selectedGroupId = null
                            selectedSmartKind = null
                        },
                        text = { Text(label, fontSize = BottomNavFontSize.spOf(bottomNavFontSizeIndex).sp) }
                    )
                }
            }

            val currentSmartKind = selectedSmartKind?.let { runCatching { SmartGroups.Kind.valueOf(it) }.getOrNull() }
            val currentGroupId = selectedGroupId
            if (currentSmartKind != null) {
                val smartGroup = remember(version, type, dataScope, currentSmartKind) {
                    val es = MediaLibraryQuery.entries(MediaLibrary.libraryItems(type, dataScope), MediaLibrary.progresses(type, dataScope))
                    SmartGroups.groups(es, dataScope, System.currentTimeMillis()).firstOrNull { it.kind == currentSmartKind }
                }
                if (smartGroup == null) {
                    selectedSmartKind = null
                } else {
                    SmartGroupDetail(
                        group = smartGroup,
                        coverCornerDp = CoverCorner.dpOf(CoverCorner.DEFAULT_INDEX).dp,
                        titleLines = GridTitleLines.DEFAULT_LINES,
                        titleFontSizeIndex = GridTitleFontSize.DEFAULT_INDEX,
                        subtitleFontSizeIndex = SubtitleFontSize.DEFAULT_INDEX,
                        onOpenItem = { item -> openItem(item.key, item.title, item.type) }
                    )
                }
            } else if (currentGroupId == null) {
                GroupsOverview(
                    type = type,
                    version = version,
                    scope = dataScope,
                    vaultScope = vaultScope,
                    onOpenGroup = { selectedGroupId = it.id },
                    onOpenSmartGroup = { selectedSmartKind = it.kind.name },
                    onOpenRecent = { progress -> openItem(progress.key, progress.title, progress.type) },
                    onOpenLibraryItem = { item -> openItem(item.key, item.title, item.type) },
                    onRemoveFromLibrary = { item ->
                        if (MediaLibrary.removeFromLibrary(item.key)) notify("已移出媒体库")
                    },
                    onRename = { renameTarget = it },
                    onDelete = { deleteTarget = it },
                    groupFilterId = rootGroupFilterId,
                    onGroupFilterChange = { rootGroupFilterId = it },
                    menuGroupId = menuGroupId,
                    onMenuGroupIdChange = { menuGroupId = it },
                    vaultUnlocked = unlocked,
                    topBarFontSizeIndex = topBarFontSizeIndex,
                    onTopBarFontSizeChange = { topBarFontSizeIndex = it; topBarPrefs.edit().putInt(LibraryTopBarFontSize.PREF_KEY, it).apply() },
                    bottomNavFontSizeIndex = bottomNavFontSizeIndex,
                    onBottomNavFontSizeChange = { bottomNavFontSizeIndex = it; topBarPrefs.edit().putInt(BottomNavFontSize.PREF_KEY, it).apply() }
                )
            } else {
                val group = remember(version, currentGroupId, type, dataScope) {
                    MediaLibrary.groups(type, dataScope).firstOrNull { it.id == currentGroupId }
                }
                if (group == null) {
                    selectedGroupId = null
                } else {
                    GroupDetail(
                        group = group,
                        version = version,
                        scope = dataScope,
                        onOpenItem = { item -> openItem(item.key, item.title, item.type) },
                        onOpenAll = { openGroupPlaylist(group.id) },
                        onRemoveItem = { item ->
                            MediaLibrary.removeFromGroup(group.id, item.key)
                            notify("已移出分组")
                        },
                        onRename = { renameTarget = group },
                        onDelete = { deleteTarget = group }
                    )
                }
            }
        }
    }

    if (showGlobalSearch) {
        val sections = remember(globalSearchSeq, globalSearchQuery, version, showGlobalSearch) {
            val allItems = LIB_TYPES.flatMap { (tp, _) -> MediaLibrary.libraryItems(tp, dataScope) }
            val allGroups = LIB_TYPES.flatMap { (tp, _) -> MediaLibrary.groups(tp, dataScope) }
            val byGroup = allGroups.associate { g -> g.id to MediaLibrary.groupItems(g.id).map { it.key } }
            val gmap = LibraryGlobalSearch.groupNamesByKey(allGroups, byGroup)
            LibraryGlobalSearch.search(allItems, gmap, dataScope, globalSearchQuery).map { sec ->
                sec.copy(hits = sec.hits.filter { visible(it.key) })
            }.filter { it.hits.isNotEmpty() }
        }
        AlertDialog(
            onDismissRequest = { showGlobalSearch = false },
            title = { Text(DialogText.globalSearchTitle434(MediaLibraryQuery.globalSearchTitleCount(sections.map { it.hits.size }), globalSearchQuery.isBlank())) },
            text = {
                Column {
                    val showGlobalSearchClear375 = LibrarySearchBarUi.shouldShowSearchClear375(globalSearchFieldValue.text)
                    OutlinedTextField(
                        value = globalSearchFieldValue,
                        onValueChange = { field ->
                            globalSearchFieldValue = field
                            if (ImeConfirmPolicy.shouldCommitSearchText(field.composition != null)) { globalSearchQuery = field.text.take(80); globalSearchSeq++ }
                        },
                        label = { Text("标题 / 分组名 / 标签") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (showGlobalSearchClear375) {
                                IconButton(onClick = { globalSearchFieldValue = TextFieldValue(""); globalSearchQuery = ""; globalSearchSeq++ }) {
                                    Icon(Icons.Filled.Close, contentDescription = "清除搜索")
                                }
                            }
                        }
                    )
                    Text(
                        if (vaultScope) "仅搜索保险箱媒体库（解锁后）；锁定时搜不到保险箱条目。" else "仅搜索本地媒体库，不包含保险箱条目。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (globalSearchQuery.isBlank()) {
                        Text(DialogText.globalSearchEmptyLine(true, false, 0), modifier = Modifier.padding(vertical = 8.dp))
                    } else if (sections.isEmpty()) {
                        Text(DialogText.globalSearchNoResultLine517(globalSearchQuery, LIB_TYPES.sumOf { tp -> MediaLibrary.libraryItems(tp.first, dataScope).count { visible(it.key) } }), modifier = Modifier.padding(vertical = 8.dp))
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                            for (sec in sections) {
                                item(key = "sec-" + sec.type) {
                                    Text(DialogText.globalSearchSectionHeader434(sec.label, sec.hits.size), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                                }
                                items(sec.hits, key = { it.key }) { hit ->
                                    Column(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            showGlobalSearch = false
                                            openItem(hit.key, hit.title, hit.type)
                                        }.padding(horizontal = 4.dp, vertical = 6.dp)
                                    ) {
                                        Text(hit.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val sub = DialogText.globalSearchHitSubline434(hit.groupName, when (hit.rank) {
                                            LibraryGlobalSearch.Rank.TITLE -> "按标题命中"
                                            LibraryGlobalSearch.Rank.GROUP -> "按分组命中"
                                            LibraryGlobalSearch.Rank.TAG -> "按标签命中"
                                        }, hit.title, hit.key, DialogText.globalSearchPathParent434(hit.key.removePrefix("f:")))
                                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showGlobalSearch = false }) { Text("关闭") } }
        )
    }

    if (showOverview) {
        val overviewEntries = remember(version, dataScope) {
            LIB_TYPES.flatMap { (tp, _) ->
                MediaLibraryQuery.entries(MediaLibrary.libraryItems(tp, dataScope), MediaLibrary.progresses(tp, dataScope))
            }
        }
        val overview = remember(version, overviewEntries, unlocked) {
            if (vaultScope && !unlocked) null else MediaLibraryOverviewCalc.compute(overviewEntries)
        }
        AlertDialog(
            onDismissRequest = { showOverview = false },
            title = { Text(if (vaultScope) "保险箱媒体库统计" else "媒体库统计总览") },
            text = {
                if (overview == null) Text("保险箱已锁定，无法查看统计。") else {
                    Column(modifier = Modifier.fillMaxWidth().heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(420, LocalConfiguration.current.screenHeightDp).dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // 第398批：概览首行总时长与下方分类行逐类时长同值双报，故首行只报总数与已读完数（时长与评分归分类行与导出文本），空数据回空态文案而非零值行
                        val overviewHeroLine398 = OverviewExport.heroLine398(overview)
                        Text(overviewHeroLine398, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = overviewHeroLine398 })
                        val groupedKeysOverview = remember(version, dataScope) {
                            LIB_TYPES.flatMap { (tp, _) -> MediaLibrary.groups(tp, dataScope) }.flatMap { g -> MediaLibrary.groupItems(g.id).map { it.key } }.toSet()
                        }
                        val bookmarkCountsOverview = remember(version) { MediaLibrary.bookmarkCountsByKey() }
                        val scopedStats = remember(version, overviewEntries, dataScope, groupedKeysOverview) {
                            OverviewScopedStats.compute(overviewEntries, dataScope, groupedKeysOverview, System.currentTimeMillis())
                        }
                        Text(RatingStats.summaryLine(scopedStats.rating), style = MaterialTheme.typography.bodyMedium)
                        Text(FavoriteStats.summaryLine(scopedStats.favorite), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { contentDescription = FavoriteStats.summaryContentDescription546(scopedStats.favorite) })
                        Text(UngroupedStats.dialogLine456(scopedStats.ungrouped), style = MaterialTheme.typography.bodyMedium)
                        Text(BookmarkStats.summaryLine(BookmarkStats.countsFromMaps(bookmarkCountsOverview.novel, bookmarkCountsOverview.manga, bookmarkCountsOverview.pdf, bookmarkCountsOverview.video, dataScope)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { contentDescription = BookmarkStats.summaryContentDescription598(BookmarkStats.countsFromMaps(bookmarkCountsOverview.novel, bookmarkCountsOverview.manga, bookmarkCountsOverview.pdf, bookmarkCountsOverview.video, dataScope)) })
                        Text(RecentOpenStats.summaryLine(scopedStats.recent), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { contentDescription = RecentOpenStats.summaryContentDescription598(scopedStats.recent) })
                        val calendarSummary = remember(version, dataScope, unlocked) { ReadingCalendar.summary(MediaLibrary.dailySpentForScope(dataScope), ReadingCalendar.dateOf(System.currentTimeMillis())) }
                        val todayText551 = MediaLibraryQuery.formatSpent(calendarSummary.todayMs)
                        val weekText551 = MediaLibraryQuery.formatSpent(calendarSummary.weekMs)
                        Text("今日 " + todayText551 + " · 本周 " + weekText551 + " · 连续阅读 " + calendarSummary.streakDays + " 天", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { contentDescription = ReadingCalendar.statRowContentDescription551(todayText551, weekText551, calendarSummary.streakDays) })
                        val weekGoalProgress = remember(version, dataScope, unlocked) {
                            ReadingWeekGoal.progress(MediaLibrary.dailySpentForScope(dataScope), MediaLibrary.weeklyGoalMinutes(dataScope), ReadingCalendar.dateOf(System.currentTimeMillis()))
                        }
                        Text("阅读周目标：" + ReadingWeekGoal.summaryLine(weekGoalProgress), style = MaterialTheme.typography.bodyMedium)
                        val monthlyReport = remember(version, dataScope, unlocked) { MonthlyReadingReport.reportOf(MediaLibrary.dailySpentForScope(dataScope), ReadingCalendar.todayEpochDay()) }
                        // 第251批：有数据时明细两行已承载本月与上月全部数字，只在双月皆空时单显汇总空态行
                        if (MonthlyReadingReport.shouldShowSummaryLine(monthlyReport)) {
                            Text(MonthlyReadingReport.summaryLine(monthlyReport), style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text(MonthlyReadingReport.lineOf(monthlyReport.current), style = MaterialTheme.typography.bodyMedium)
                            Text(MonthlyReadingReport.lineOf(monthlyReport.previous), style = MaterialTheme.typography.bodyMedium)
                        }
                        val milestoneProgress = remember(version, dataScope, unlocked, overview, calendarSummary) { ReadingMilestones.progress(overview.spentMs, calendarSummary.streakDays) }
                        Text(ReadingMilestones.summaryLine(milestoneProgress), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = {
                            val currentGoal = MediaLibrary.weeklyGoalMinutes(dataScope)
                            weekGoalText = if (currentGoal > 0) currentGoal.toString() else ""
                            showWeekGoalDialog = true
                        }) { Text("设置周目标") }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            calendarSummary.weeks.forEach { week ->
                                Column {
                                    week.forEach { cell ->
                                        // 第153批：深色面下空格改深灰变体（纯判定见 ContrastFix153），浅色面沿用既有浅灰空块
                                        val cellColor = when (cell.level) {
                                            0 -> Color(ContrastFix153.heatmapEmptyCellArgb(isSystemInDarkTheme()))
                                            1 -> Color(0xFFC6E48B)
                                            2 -> Color(0xFF7BC96F)
                                            3 -> Color(0xFF239A3B)
                                            else -> Color(0xFF196127)
                                        }
                                        Box(modifier = Modifier.size(14.dp).padding(1.dp).background(if (cell.future) Color.Transparent else cellColor, RoundedCornerShape(3.dp)))
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                            }
                        }
                        val heatmapDesc551 = ReadingCalendar.heatmapContentDescription551(calendarSummary.weeks.flatten()) { MediaLibraryQuery.formatSpent(it) }
                        Text("近12周阅读热力图（按日累计，本地/保险箱分开统计）", style = MaterialTheme.typography.labelSmall, modifier = Modifier.semantics { contentDescription = heatmapDesc551 })
                        overview.byType.forEach { s ->
                            val label = LIB_TYPES.firstOrNull { it.first == s.type }?.second ?: s.type
                            // 第251批：同行已有总数与已读完原始计数，完成率可直接算得不再附第二份百分比
                            val typeLine456 = label + "：" + s.total + " 项 · 已读完 " + s.finished + TypeCompletion.overviewTypeLineSuffix(s) + " · 累计时长 " + MediaLibraryQuery.formatSpent(s.spentMs) + if (s.ratedCount > 0) " · 平均评分 " + String.format(Locale.ROOT, "%.1f", s.avgRating) else ""
                            Text(OverviewExport.typeRowDisplayLine456(typeLine456), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = typeLine456 })
                        }
                    }
                }
            },
            confirmButton = {
                if (overview != null) {
                    TextButton(onClick = { overviewExportLauncher.launch("fileterminal-overview.txt") }) { Text("导出统计") }
                }
                TextButton(onClick = { showOverview = false }) { Text("关闭") }
            }
        )
    }

    if (showRecentWatched) {
        val list = remember(version, dataScope, showRecentWatched) { MediaLibrary.recentWatchedOf(dataScope) }
        AlertDialog(
            onDismissRequest = { showRecentWatched = false },
            title = { Text("视频最近观看（" + list.size + "）") },
            text = {
                if (list.isEmpty()) {
                    Text("还没有观看记录。播放视频后会自动出现在这里。")
                } else {
                    Column(modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(420, LocalConfiguration.current.screenHeightDp).dp).verticalScroll(rememberScrollState())) {
                        list.forEach { w ->
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Text(RecentWatched.recentTitle440(w.title), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = RecentWatched.recentTitleContentDescription598(w.title) })
                                // 第598批：最近观看副行整句读屏——视觉拼接不变（197 时间守卫），读屏同源整句承接「进度/已看完 · 时间」
                                Text(
                                    if (DateBoundRules.shouldShowTime(w.updatedAt)) RecentWatched.lineOf(w) + " · " + formatTime(w.updatedAt) else RecentWatched.lineOf(w),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.semantics { contentDescription = RecentWatched.watchedRowContentDescription598(w, if (DateBoundRules.shouldShowTime(w.updatedAt)) formatTime(w.updatedAt) else "") }
                                )
                                Row {
                                    TextButton(onClick = {
                                        showRecentWatched = false
                                        openItem(w.key, w.title, MediaLibrary.TYPE_VIDEO)
                                    }) { Text(RecentWatched.resumeActionLabel440(w)) }
                                    TextButton(onClick = {
                                        if (MediaLibrary.removeRecentWatched(w.key)) notify("已移除该条观看记录")
                                    }) { Text("移除", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    if (list.isNotEmpty()) {
                        // 第339批：清空观看记录先确认再执行（与同页清除最近浏览同口径），避免误触全清进度不可恢复
                        TextButton(onClick = { confirmClearWatched = true }) { Text("清空", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = { showRecentWatched = false }) { Text("关闭") }
                }
            }
        )
    }

    if (confirmClearWatched) {
        val watchedList = remember(version, dataScope) { MediaLibrary.recentWatchedOf(dataScope) }
        AlertDialog(
            onDismissRequest = { confirmClearWatched = false },
            title = { Text("清空观看记录") },
            text = { Text(RecentWatched.clearConfirmText339(watchedList.size)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearWatched = false
                    val cleared = MediaLibrary.clearRecentWatched(dataScope)
                    if (cleared > 0) notify("已清空全部观看记录")
                    showRecentWatched = false
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClearWatched = false }) { Text("取消") } }
        )
    }

    if (showRandomOne) {
        val picked = randomOneEntry
        AlertDialog(
            onDismissRequest = { showRandomOne = false },
            title = { Text("随机一本") },
            text = {
                if (picked == null) {
                    Text(RandomOnePicker.emptyMessage(randomOneAllEntries, dataScope))
                } else {
                    val typeLabel = LIB_TYPES.firstOrNull { it.first == picked.item.type }?.second ?: picked.item.type
                    Column {
                        Text(picked.item.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("类型：" + typeLabel, style = MaterialTheme.typography.bodyMedium)
                        val pct = picked.percent
                        if (pct != null) {
                            Text("进度：" + pct + "%", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    if (picked != null && randomOneCandidates.size > 1) {
                        TextButton(onClick = {
                            val pool = randomOneCandidates.filter { it.item.key != picked.item.key }
                            if (pool.isNotEmpty()) {
                                randomOneEntry = pool[kotlin.random.Random.nextInt(pool.size)]
                            }
                        }) { Text("换一本") }
                    }
                    if (picked != null) {
                        TextButton(onClick = {
                            showRandomOne = false
                            openItem(picked.item.key, picked.item.title, picked.item.type)
                        }) { Text("打开") }
                    }
                    TextButton(onClick = { showRandomOne = false }) { Text("关闭") }
                }
            }
        )
    }

    if (showWeekGoalDialog) {
        AlertDialog(
            onDismissRequest = { showWeekGoalDialog = false },
            title = { Text("阅读周目标") },
            text = {
                Column {
                    Text("请输入每周阅读目标分钟数；留空或填 0 表示不设目标。")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = weekGoalText,
                        onValueChange = { weekGoalText = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("每周分钟数") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = weekGoalText.trim().toIntOrNull() ?: 0
                    MediaLibrary.setWeeklyGoalMinutes(dataScope, parsed)
                    showWeekGoalDialog = false
                    notify("阅读周目标已保存")
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showWeekGoalDialog = false }) { Text("取消") } }
        )
    }

    if (showCreateDialog) {
        GroupNameDialog(
            title = "新建分组",
            initial = "",
            confirmText = "创建",
            onConfirm = { name ->
                showCreateDialog = false
                if (MediaLibrary.createGroup(type, name, dataScope) != null) notify("已创建分组")
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    // 从文件管理器“加入媒体库”进入：直接弹出分组选择框（勾选/新建分组并保存）
    var addPickerKey by rememberSaveable { mutableStateOf(addKey) }
    var addPickerTitle by rememberSaveable { mutableStateOf(addTitle ?: "") }
    if (addPickerKey != null) {
        GroupPickerDialog(
            type = initialType,
            itemKey = addPickerKey!!,
            itemTitle = addPickerTitle,
            onDismiss = { addPickerKey = null },
            onSaved = { notify("已加入媒体库") }
        )
    }

    if (showAddLibraryDialog) {
        AddToLibraryDialog(
            type = type,
            scope = dataScope,
            onDismiss = { showAddLibraryDialog = false },
            onSaved = { result ->
                notify(DialogText.importResultLine458(result.added, result.alreadyPresent))
            }
        )
    }

    if (showCacheDialog) {
        AppCacheDialog(onDismiss = { showCacheDialog = false }, onNotify = { msg -> notify(msg) })
    }

    if (showDuplicateDialog) {
        DuplicateEntriesDialog(
            type = type,
            scope = dataScope,
            onDismiss = { showDuplicateDialog = false },
            onNotify = { msg -> notify(msg) }
        )
    }

    // 第169批：备份导入二次确认（解析与预演均不动现有数据；确认后才合并，取消直接丢弃待导入数据）
    val importPending = pendingImport
    val importSummary = pendingImportSummary
    if (importPending != null && importSummary != null) {
        AlertDialog(
            onDismissRequest = { pendingImport = null; pendingImportSummary = null },
            title = { Text("导入备份") },
            text = { Text(BackupImportPreview.confirmText(importSummary, BackupImportPreview.vaultItemCount(importPending.items))) },
            confirmButton = {
                TextButton(onClick = {
                    val toImport = importPending
                    pendingImport = null; pendingImportSummary = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val r = MediaLibrary.importBackupData(toImport)
                            withContext(Dispatchers.Main) { notify("导入完成：新增 " + r.itemsAdded + " 项，更新 " + r.itemsUpdated + " 项") }
                        } catch (e: Exception) { withContext(Dispatchers.Main) { notify("导入失败：${e.message ?: "文件损坏"}，现有数据未改动") } }
                    }
                }) { Text("导入") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null; pendingImportSummary = null; notify("已取消导入，现有数据未改动") }) { Text("取消") } }
        )
    }
    if (showStaleConfirm && staleScopeResult != null) {
        val detection = staleScopeResult!!
        AlertDialog(
            onDismissRequest = { showStaleConfirm = false },
            title = { Text("清理失效条目") },
            text = {
                Column {
                    Text(StaleLibraryItems.confirmSummary(detection.stale.size))
                    if (detection.stale.isNotEmpty()) {
                        Column(modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                            for (st in detection.stale) {
                                Text("· " + st.title + if (st.isVault) "（保险箱）" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val removed = MediaLibrary.removeFromLibrary(detection.staleKeys)
                    showStaleConfirm = false
                    notify(StaleLibraryItems.resultLine(removed))
                }) { Text("清理", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showStaleConfirm = false }) { Text("取消") } }
        )
    }

    renameTarget?.let { group ->
        GroupNameDialog(
            title = "重命名分组",
            initial = group.name,
            confirmText = "保存",
            onConfirm = { name ->
                // 校验失败（空名/与同类型同作用域异组重名）时保留对话框并提示原因，不关闭
                val result = renameGroupWithValidation(group, name, type, dataScope)
                if (result == null) {
                    notify("重命名失败：名称为空或与已有分组重名")
                } else {
                    renameTarget = null
                    notify("已重命名")
                }
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTarget?.let { group ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除分组") },
            text = { Text("确定删除分组“${group.name}”吗？仅删除分组，不会删除文件本身。") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    if (selectedGroupId == group.id) selectedGroupId = null
                    if (MediaLibrary.deleteGroup(group.id)) notify("已删除分组")
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun GroupsOverview(
    type: String,
    version: Int,
    scope: String,
    vaultScope: Boolean,
    onOpenGroup: (MediaGroup) -> Unit,
    onOpenRecent: (MediaProgress) -> Unit,
    onOpenLibraryItem: (MediaItem) -> Unit,
    onRemoveFromLibrary: (MediaItem) -> Unit,
    onRename: (MediaGroup) -> Unit,
    onDelete: (MediaGroup) -> Unit,
    onFilterByGroup: (MediaGroup) -> Unit = {},
    onOpenSmartGroup: (SmartGroups.Group) -> Unit = {},
    topBarFontSizeIndex: Int = LibraryTopBarFontSize.DEFAULT_INDEX,
    onTopBarFontSizeChange: (Int) -> Unit = {},
    bottomNavFontSizeIndex: Int = BottomNavFontSize.DEFAULT_INDEX,
    onBottomNavFontSizeChange: (Int) -> Unit = {},
    groupFilterId: String? = null,
    onGroupFilterChange: (String?) -> Unit = {},
    menuGroupId: String?,
    onMenuGroupIdChange: (String?) -> Unit,
    // 第122批补接线（#219）：锁定清选择的解锁状态由根Composable 传入（GroupsOverview 内无 unlocked 变量）；默认 true 保持既有调用兼容（保险箱作用域根已在 locked 时 onExit，本地作用域恒可达）
    vaultUnlocked: Boolean = true
) {
    val groups = remember(version, type, scope) { MediaLibrary.groups(type, scope) }
    val recent = remember(version, type, scope) { MediaLibrary.recent(type, scope = scope) }
    val ungrouped = remember(version, type, scope) { MediaLibrary.ungroupedItems(type, scope) }
    // 本范围全部条目与进度（供搜索/筛选/排序/继续观看/统计复用）
    val allEntries = remember(version, type, scope) {
        MediaLibraryQuery.entries(
            MediaLibrary.libraryItems(type, scope),
            MediaLibrary.progresses(type, scope)
        )
    }
    val stats = remember(allEntries) { MediaLibraryQuery.stats(allEntries) }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("library_ui", Context.MODE_PRIVATE) }
    // 继续/最近专区数量档位：全局单键 continue_limit（不按作用域/类型分开），默认 12 条与旧版一致
    var continueLimitIndex by remember(type, scope) { mutableStateOf(ContinueLimit.restoreIndex(prefs.getInt(ContinueLimit.PREF_KEY, ContinueLimit.DEFAULT_INDEX))) }
    var coverCornerIndex by remember(type, scope) { mutableStateOf(CoverCorner.restoreIndex(prefs.getInt(CoverCorner.PREF_KEY, CoverCorner.DEFAULT_INDEX))) }
    var gridTitleLinesIndex by remember(type, scope) { mutableStateOf(GridTitleLines.restoreIndex(prefs.getInt(GridTitleLines.PREF_KEY, GridTitleLines.DEFAULT_INDEX))) }
    var gridTitleFontSizeIndex by remember(type, scope) { mutableStateOf(GridTitleFontSize.restoreIndex(prefs.getInt(GridTitleFontSize.PREF_KEY, GridTitleFontSize.DEFAULT_INDEX))) }
    var subtitleFontSizeIndex by remember(type, scope) { mutableStateOf(SubtitleFontSize.restoreIndex(prefs.getInt(SubtitleFontSize.PREF_KEY, SubtitleFontSize.DEFAULT_INDEX))) }
    var gridSpacingIndex by remember(type, scope) { mutableStateOf(GridSpacing.restoreIndex(prefs.getInt(GridSpacing.PREF_KEY, GridSpacing.DEFAULT_INDEX))) }
    var tagChipFontSizeIndex by remember(type, scope) { mutableStateOf(TagChipFontSize.restoreIndex(prefs.getInt(TagChipFontSize.PREF_KEY, TagChipFontSize.DEFAULT_INDEX))) }
    var filterChipFontSizeIndex by remember(type, scope) { mutableStateOf(FilterChipFontSize.restoreIndex(prefs.getInt(FilterChipFontSize.PREF_KEY, FilterChipFontSize.DEFAULT_INDEX))) }
    var librarySearchFontSizeIndex by remember(type, scope) { mutableStateOf(LibrarySearchFontSize.restoreIndex(prefs.getInt(LibrarySearchFontSize.PREF_KEY, LibrarySearchFontSize.DEFAULT_INDEX))) }
    var listSpacingIndex by remember(type, scope) { mutableStateOf(ListSpacing.restoreIndex(prefs.getInt(ListSpacing.PREF_KEY, ListSpacing.DEFAULT_INDEX))) }
    val continuing = remember(allEntries, continueLimitIndex) { MediaLibraryQuery.continueWatching(allEntries, ContinueLimit.limitOf(continueLimitIndex)) }
    // 第257批：同屏去重——继续专区已显示的在读条目不进下方最近专区，避免同一条目同屏两张卡双显（纯口径走 MediaLibraryQuery.recentExcludingContinuing）
    val recentShown = remember(recent, continuing) { MediaLibraryQuery.recentExcludingContinuing(recent, continuing.map { it.item.key }.toSet()) }
    val recentAdded = remember(allEntries, continueLimitIndex) { MediaLibraryQuery.recentAddedExcluding(allEntries, ContinueLimit.limitOf(continueLimitIndex), continuing.map { it.item.key }.toSet()) }
    val smartGroups = remember(allEntries, scope) { SmartGroups.groups(allEntries, scope, System.currentTimeMillis()) }
    val allTags = remember(allEntries) { MediaLibraryQuery.allTags(allEntries).map { it.first } }
    // 标签使用统计：按当前作用域隔离计数（锁定时 allEntries 已不含保险箱条目，计数自然不显示保险箱标签）
    val tagStats = remember(allEntries, scope) { TagStats.scopedCounts(allEntries, scope) }
    val collapseKey = "recent_collapsed_${scope}_${type}"
    var recentCollapsed by remember(type, scope) {
        mutableStateOf(prefs.getBoolean(collapseKey, false))
    }
    var showClearDialog by remember { mutableStateOf(false) }
    // 搜索/筛选/排序状态（按类型分别记忆；排序与密度持久化）
    // 第 118 批：搜索词与状态筛选改 saveable——旋转不重走 remember 初值、保存状态恢复可走 Bundle；切类型/作用域仍由 key 重置防串扰，恢复词经 NoteSearch.tokensOf 归一后与界面文本一致
    var queryText by rememberSaveable(type, scope) { mutableStateOf("") }
    // 第188批：主搜索字段态（含组合 composition）；组合中只更新字段，上屏后提交为 queryText 驱动过滤，外部清空（锁定/返回键）同步重置字段
    var queryFieldValue by remember(type, scope) { mutableStateOf(TextFieldValue(queryText)) }
    var stateFilter by rememberSaveable(type, scope) { mutableStateOf(MediaStateFilter.ALL) }
    var sortOrder by remember(type, scope) {
        // 第 118 批：恢复口径走纯函数（非法旧名回退默认不崩），键走 sortPrefKey 与写入口同源防串扰
        mutableStateOf(MediaLibraryQuery.restoreSortOrder(prefs.getString(MediaLibraryQuery.sortPrefKey(scope, type), null)))
    }
    var gridColumns by remember(type, scope) { mutableStateOf(prefs.getInt("cols_${scope}_$type", 3).coerceIn(2, 4)) }
    var showSortMenu by remember { mutableStateOf(false) }
    var favoriteFirst by remember(type, scope) { mutableStateOf(prefs.getBoolean(MediaLibraryQuery.favoriteFirstKey(scope, type), false)) }
    // 第214批：标签与仅高分与状态筛选统一走 saveable，进程重建恢复同一筛选态（切类型作用域 key 重置防串扰不变）
    var selectedTags by rememberSaveable(type, scope) { mutableStateOf<Set<String>>(emptySet()) }
    // 第273批：已选标签随现存标签集剪枝（条目移出或标签改名后失效标签不残留选中态与过滤口径）
    LaunchedEffect(allTags) {
        val pruned = MediaLibraryQuery.pruneSelectedTags(selectedTags, allTags)
        if (pruned.size != selectedTags.size) selectedTags = pruned
    }
    var onlyHighRating by rememberSaveable(type, scope) { mutableStateOf(false) }
    // 分组筛选由根持有（分组卡片菜单触发），这里仅做受控同步
    var groupFilterIdState by remember(type, scope) { mutableStateOf(groupFilterId) }
    LaunchedEffect(groupFilterId) { groupFilterIdState = groupFilterId }
    LaunchedEffect(groupFilterIdState, groups) { if (LibrarySearchBarUi.groupFilterClearsWhenMissing451(groupFilterIdState, groups.any { it.id == groupFilterIdState })) { groupFilterIdState = null; onGroupFilterChange(null) } }
    val groupFilterIdEffective = groupFilterIdState
    // 多选（批量操作）：非空即进入多选模式，长按卡片进入。选择集经 rememberSaveable 列表保存，
    // 进程重建/旋转后按当前存活条目恢复并剪掉失效 key（第 97 批）。
    var selectedKeysSaved by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var selectedKeys by remember(type, scope) {
        mutableStateOf<Set<String>>(TransientSelection.restored(selectedKeysSaved, allEntries.map { it.item.key }.toSet()))
    }
    LaunchedEffect(selectedKeys) { selectedKeysSaved = TransientSelection.toSavedList(selectedKeys) }
    LaunchedEffect(allEntries) {
        val alive = allEntries.map { it.item.key }.toSet()
        val pruned = TransientSelection.pruned(selectedKeys, alive)
        if (pruned.size != selectedKeys.size) selectedKeys = pruned
    }
    // 第122批：保险箱作用域锁定时清空选择（此前 selectedKeysSaved 经 rememberSaveable 保留，切页回来虽按当前存活条目剪枝，但锁定期间批量条悬挂在计数>0 的空列表上、且 showBatch* 的 remember 态会残留到解锁后首帧）：锁定即退出多选并清保存清单，解锁后从未选中态进入，与保险箱 VaultActivity 锁定时径（UnlockScreen 门控）一致
    LaunchedEffect(scope, vaultUnlocked) {
        // 第123批：保险箱作用域锁定时同步清搜索词（queryText 经 rememberSaveable 按 type/scope 键持久，锁定时根已 onExit、存活保存清单会带旧词回解锁后首帧）
        if (scope == MediaLibrary.SCOPE_VAULT && !vaultUnlocked) {
            queryText = SearchKeywordGuard.clearedOnLock(scope, vaultUnlocked, queryText)
            queryFieldValue = TextFieldValue(SearchKeywordGuard.clearedOnLock(scope, vaultUnlocked, queryText))
        }
        if (scope == MediaLibrary.SCOPE_VAULT && !vaultUnlocked && selectedKeys.isNotEmpty()) {
            selectedKeys = emptySet()
            selectedKeysSaved = emptyList()
        }
    }
    var showBatchRemoveConfirm by remember { mutableStateOf(false) }
    var showBatchGroupPicker by remember { mutableStateOf(false) }
    var showBatchTags by remember { mutableStateOf(false) }
    var showBatchRating by remember { mutableStateOf(false) }
    var showBatchClearProgress by remember { mutableStateOf(false) }
    var showBatchNote by remember { mutableStateOf(false) }
    var coverEditItem by remember { mutableStateOf<MediaItem?>(null) }
    var tagEditItem by remember { mutableStateOf<MediaItem?>(null) }
    fun toggleSelection(key: String) {
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
    }
    // 搜索/筛选/排序作用于“未分组”区：分组区保持原样，避免打乱已编排的分组拼贴
    val ungroupedKeys = remember(ungrouped) { ungrouped.map { it.key }.toSet() }
    val filteredUngrouped = remember(ungroupedKeys, allEntries, queryText, stateFilter, sortOrder, selectedTags, onlyHighRating, favoriteFirst, groupFilterIdEffective, version) {
        // 复用已缓存的全量条目按 key 取子集，避免每次按键都重新组装条目并重新拉取进度列表
        // 第488批：分组筛选生效时基集改为该分组条目（与 ungroupedKeys 取交恒为空、按分组筛选永远搜不到的旧口径矛盾）；
        // 未选分组筛选时仍按未分组基集（分组条目不在此区显示，口径不变）。
        val baseKeys488 = groupFilterIdEffective?.let { gid488 -> MediaLibrary.groupItems(gid488).map { it.key }.toSet() } ?: ungroupedKeys
        var base = MediaLibraryQuery.subsetByKeys(allEntries, baseKeys488)
        base = MediaLibraryQuery.search(base, queryText)
        base = MediaLibraryQuery.filterByState(base, stateFilter)
        base = MediaLibraryQuery.filterByMinRating(base, if (onlyHighRating) 4 else 0)
        if (selectedTags.isNotEmpty()) base = MediaLibraryQuery.filterByTags(base, selectedTags)
        groupFilterIdEffective?.let { gid ->
            val inGroup = MediaLibrary.groupItems(gid).map { it.key }.toSet()
            base = base.filter { it.item.key in inGroup }
        }
        MediaLibraryQuery.sortFavoriteFirst(base, sortOrder, favoriteFirst).map { it.item }
    }
    val hasActiveFilter = queryText.isNotBlank() || stateFilter != MediaStateFilter.ALL || selectedTags.isNotEmpty() || onlyHighRating || groupFilterIdEffective != null
    val multiSelectMode = selectedKeys.isNotEmpty()
    fun exitMultiSelect() { selectedKeys = emptySet() }
    // 第 104 批：多选/搜索态系统返回先退本层（与顶层 BackHandler 的 LIFO 顺序一致：内层后注册先消费）。
    // 多选优先于搜索框文本，与保险箱「搜索->多选->上级目录」中多选层级统一；搜索只清文本不关工具栏。
    BackHandler(enabled = multiSelectMode || queryText.isNotEmpty()) {
        if (multiSelectMode) {
            exitMultiSelect()
        } else {
            queryText = ""
            queryFieldValue = TextFieldValue("")
        }
    }
    // Batch451: toolbar stats are per-type page scope; four-type overview kept on overview surface only.
    val overviewGridState = rememberLazyGridState()
    // 第155批：主网格窄宽降列——用户列偏好不变，按屏宽与间距现算有效列数，分屏半宽下不把卡片挤到最小卡宽以下
    val overviewScreenWidthDp = LocalConfiguration.current.screenWidthDp
    // 第186批：大屏有效宽钳上限并居中收窄，卡片不拉长、列数不暴增（纯逻辑 ResponsiveLayout.effectiveWidthDp/needsCentering）
    val overviewWidthDp = ResponsiveLayout.effectiveWidthDp(overviewScreenWidthDp)
    val overviewNeedsCentering = ResponsiveLayout.needsCentering(overviewScreenWidthDp)
    val effectiveGridColumns = ResponsiveLayout.columnsForWidth(overviewWidthDp, gridColumns, GridSpacing.horizontalDpOf(gridSpacingIndex), 24)
    LazyVerticalGrid(
        state = overviewGridState,
        columns = GridCells.Fixed(effectiveGridColumns),
        modifier = Modifier.then(
            if (overviewNeedsCentering) Modifier.widthIn(max = overviewWidthDp.dp) else Modifier
        ).fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(GridSpacing.horizontalDpOf(gridSpacingIndex).dp),
        verticalArrangement = Arrangement.spacedBy(GridSpacing.verticalDpOf(gridSpacingIndex).dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            LibraryToolsBar(
                query = queryFieldValue,
                onQueryChange = { field ->
                    queryFieldValue = field
                    if (ImeConfirmPolicy.shouldCommitSearchText(field.composition != null)) queryText = field.text
                },
                // 第259批：多选时批量条已显已选计数，统计行收口不报总数，避免同屏两处项数计数并列；非多选原样显示
                statsText = LibrarySearchBarUi.toolbarStatsText451(stats.total, stats.reading, stats.finished, stats.percentKnown, stats.avgPercent, stats.totalSpentMs, MediaLibraryQuery.formatSpent(stats.totalSpentMs), multiSelectMode),
                filter = stateFilter,
                onFilterChange = { stateFilter = it },
                sortOrder = sortOrder,
                onSortChange = { sortOrder = it; prefs.edit().putString(MediaLibraryQuery.sortPrefKey(scope, type), it.name).apply() },
                columns = gridColumns,
                onColumnsChange = { gridColumns = it; prefs.edit().putInt("cols_${scope}_$type", it).apply() },
                showSortMenu = showSortMenu,
                onShowSortMenuChange = { showSortMenu = it },
                tagChipFontSizeIndex = tagChipFontSizeIndex,
                filterChipFontSizeIndex = filterChipFontSizeIndex,
                searchFontSizeIndex = librarySearchFontSizeIndex,
                tagFilters = allTags,
                tagCounts = tagStats.associate { it.name to it.count },
                selectedTags = selectedTags,
                onTagsChange = { selectedTags = it },
                onClearTags = { selectedTags = emptySet() },
                onlyHighRating = onlyHighRating,
                onOnlyHighRatingChange = { onlyHighRating = it },
                favoriteFirst = favoriteFirst,
                onFavoriteFirstChange = { favoriteFirst = it; prefs.edit().putBoolean(MediaLibraryQuery.favoriteFirstKey(scope, type), it).apply() },
                groupFilterId = groupFilterIdEffective,
                groupFilterName = groupFilterIdEffective?.let { gid -> groups.firstOrNull { it.id == gid }?.name },
                onGroupFilterChange = { groupFilterIdState = it; onGroupFilterChange(it) },
                onPickRandom = {
                    val picked = MediaLibraryQuery.pickRandom(allEntries, 1).firstOrNull()?.item ?: allEntries.firstOrNull()?.item
                    if (picked != null) onOpenLibraryItem(picked)
                }
            )
            if (multiSelectMode) {
                BatchActionBar(
                    count = selectedKeys.size,
                    onClose = { exitMultiSelect() },
                    onFavorite = { val ch = MediaLibrary.setFavorite(selectedKeys, true); android.widget.Toast.makeText(context, BatchEditReport.line("收藏", selectedKeys.size, ch, selectedKeys.size - ch), android.widget.Toast.LENGTH_SHORT).show() },
                    onUnfavorite = { val ch = MediaLibrary.setFavorite(selectedKeys, false); android.widget.Toast.makeText(context, BatchEditReport.line("取消收藏", selectedKeys.size, ch, selectedKeys.size - ch), android.widget.Toast.LENGTH_SHORT).show() },
                    onMarkRead = { val ch = MediaLibrary.setReadOverride(selectedKeys, true); android.widget.Toast.makeText(context, BatchEditReport.line("标记已读", selectedKeys.size, ch, selectedKeys.size - ch), android.widget.Toast.LENGTH_SHORT).show() },
                    onMarkUnread = { val ch = MediaLibrary.setReadOverride(selectedKeys, false); android.widget.Toast.makeText(context, BatchEditReport.line("标记未读", selectedKeys.size, ch, selectedKeys.size - ch), android.widget.Toast.LENGTH_SHORT).show() },
                    onClearReadMark = { val ch = MediaLibrary.setReadOverride(selectedKeys, null); android.widget.Toast.makeText(context, BatchEditReport.line("清除已读标记", selectedKeys.size, ch, selectedKeys.size - ch), android.widget.Toast.LENGTH_SHORT).show() },
                    onAddToGroup = { showBatchGroupPicker = true },
                    onBatchTags = { showBatchTags = true },
                    onBatchRating = { showBatchRating = true },
                    onBatchClearProgress = { showBatchClearProgress = true },
                    onBatchNote = { showBatchNote = true },
                    onRemove = { showBatchRemoveConfirm = true },
                    // 第387批：全选范围为当前可见未分组卡（筛选后 filteredUngrouped），与保险箱「当前可见集」同源；已全选时互斥清空可见选择（筛选外历史项保留口径走 selectAll 并集同源、清空仅清可见集）
                    showSelectAll = TransientSelection.shouldShowSelectAll387(multiSelectMode, filteredUngrouped.size),
                    visibleCount581 = filteredUngrouped.size,
                    allSelected = TransientSelection.isAllSelected(selectedKeys, filteredUngrouped.map { it.key }),
                    onSelectAllToggle = {
                        val visibleKeys387 = filteredUngrouped.map { it.key }
                        selectedKeys = if (TransientSelection.isAllSelected(selectedKeys, visibleKeys387)) selectedKeys - visibleKeys387.toSet() else TransientSelection.selectAll(selectedKeys, visibleKeys387)
                    }
                )
            }
        }
        if (!hasActiveFilter && continuing.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Text("继续观看/阅读（${continuing.size}）", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp))
                    Spacer(Modifier.weight(1f))
                    Text("封面圆角 " + CoverCorner.label(coverCornerIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("封面圆角", CoverCorner.label(coverCornerIndex)) })
                    CoverCorner.LABELS.indices.forEach { i ->
                        TextButton(onClick = { coverCornerIndex = i; prefs.edit().putInt(CoverCorner.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(CoverCorner.label(i), coverCornerIndex == i), fontWeight = if (coverCornerIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (coverCornerIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("网格标题 " + GridTitleLines.label(gridTitleLinesIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("网格标题", GridTitleLines.label(gridTitleLinesIndex)) })
                    GridTitleLines.LABELS.indices.forEach { i ->
                        TextButton(onClick = { gridTitleLinesIndex = i; prefs.edit().putInt(GridTitleLines.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(GridTitleLines.label(i), gridTitleLinesIndex == i), fontWeight = if (gridTitleLinesIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (gridTitleLinesIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("网格标题字号 " + GridTitleFontSize.label(gridTitleFontSizeIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("网格标题字号", GridTitleFontSize.label(gridTitleFontSizeIndex)) })
                    GridTitleFontSize.LABELS.indices.forEach { i ->
                        TextButton(onClick = { gridTitleFontSizeIndex = i; prefs.edit().putInt(GridTitleFontSize.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(GridTitleFontSize.label(i), gridTitleFontSizeIndex == i), fontWeight = if (gridTitleFontSizeIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (gridTitleFontSizeIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("副行字号 " + SubtitleFontSize.label(subtitleFontSizeIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("副行字号", SubtitleFontSize.label(subtitleFontSizeIndex)) })
                    SubtitleFontSize.LABELS.indices.forEach { i ->
                        TextButton(onClick = { subtitleFontSizeIndex = i; prefs.edit().putInt(SubtitleFontSize.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(SubtitleFontSize.label(i), subtitleFontSizeIndex == i), fontWeight = if (subtitleFontSizeIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (subtitleFontSizeIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("标签芯片字号 " + TagChipFontSize.label(tagChipFontSizeIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("标签芯片字号", TagChipFontSize.label(tagChipFontSizeIndex)) })
                    TagChipFontSize.LABELS.indices.forEach { i ->
                        TextButton(onClick = { tagChipFontSizeIndex = i; prefs.edit().putInt(TagChipFontSize.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(TagChipFontSize.label(i), tagChipFontSizeIndex == i), fontWeight = if (tagChipFontSizeIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (tagChipFontSizeIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("筛选芯片字号 " + FilterChipFontSize.label(filterChipFontSizeIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("筛选芯片字号", FilterChipFontSize.label(filterChipFontSizeIndex)) })
                    FilterChipFontSize.LABELS.indices.forEach { i ->
                        TextButton(onClick = { filterChipFontSizeIndex = i; prefs.edit().putInt(FilterChipFontSize.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(FilterChipFontSize.label(i), filterChipFontSizeIndex == i), fontWeight = if (filterChipFontSizeIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (filterChipFontSizeIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("搜索框字号 " + LibrarySearchFontSize.label(librarySearchFontSizeIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("搜索框字号", LibrarySearchFontSize.label(librarySearchFontSizeIndex)) })
                    LibrarySearchFontSize.LABELS.indices.forEach { i ->
                        TextButton(onClick = { librarySearchFontSizeIndex = i; prefs.edit().putInt(LibrarySearchFontSize.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(LibrarySearchFontSize.label(i), librarySearchFontSizeIndex == i), fontWeight = if (librarySearchFontSizeIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (librarySearchFontSizeIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("顶栏标题字号 " + LibraryTopBarFontSize.label(topBarFontSizeIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("顶栏标题字号", LibraryTopBarFontSize.label(topBarFontSizeIndex)) })
                    LibraryTopBarFontSize.LABELS.indices.forEach { i ->
                        TextButton(onClick = { onTopBarFontSizeChange(i) }) { Text(A11yLabels.optionLabel(LibraryTopBarFontSize.label(i), topBarFontSizeIndex == i), fontWeight = if (topBarFontSizeIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (topBarFontSizeIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("导航字号 " + BottomNavFontSize.label(bottomNavFontSizeIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("导航字号", BottomNavFontSize.label(bottomNavFontSizeIndex)) })
                    BottomNavFontSize.LABELS.indices.forEach { i ->
                        TextButton(onClick = { onBottomNavFontSizeChange(i) }) { Text(A11yLabels.optionLabel(BottomNavFontSize.label(i), bottomNavFontSizeIndex == i), fontWeight = if (bottomNavFontSizeIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (bottomNavFontSizeIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("网格间距 " + GridSpacing.label(gridSpacingIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("网格间距", GridSpacing.label(gridSpacingIndex)) })
                    GridSpacing.LABELS.indices.forEach { i ->
                        TextButton(onClick = { gridSpacingIndex = i; prefs.edit().putInt(GridSpacing.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(GridSpacing.label(i), gridSpacingIndex == i), fontWeight = if (gridSpacingIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (gridSpacingIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("列表间距 " + ListSpacing.label(listSpacingIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("列表间距", ListSpacing.label(listSpacingIndex)) })
                    ListSpacing.LABELS.indices.forEach { i ->
                        TextButton(onClick = { listSpacingIndex = i; prefs.edit().putInt(ListSpacing.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(ListSpacing.label(i), listSpacingIndex == i), fontWeight = if (listSpacingIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (listSpacingIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("数量 " + ContinueLimit.label(continueLimitIndex), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("数量", ContinueLimit.label(continueLimitIndex)) })
                    ContinueLimit.LABELS.indices.forEach { i ->
                        TextButton(onClick = { continueLimitIndex = i; prefs.edit().putInt(ContinueLimit.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(ContinueLimit.label(i), continueLimitIndex == i), fontWeight = if (continueLimitIndex == i) FontWeight.Bold else FontWeight.Normal, color = if (continueLimitIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    }
                }
            }
            items(continuing, key = { "c:" + it.item.key }) { entry ->
                ContinueCard(entry = entry, coverCornerDp = CoverCorner.dpOf(coverCornerIndex).dp, titleLines = GridTitleLines.linesOf(gridTitleLinesIndex), titleFontSizeIndex = gridTitleFontSizeIndex, subtitleFontSizeIndex = subtitleFontSizeIndex, onClick = { onOpenLibraryItem(entry.item) }, onToggleFavorite = { MediaLibrary.setFavorite(entry.item.key, !entry.item.favorite) }, onMarkRead = { MediaLibrary.setReadOverride(entry.item.key, true) }, onRemoveRecord = { MediaLibrary.clearProgress(entry.item.key) })
            }
        }
        if (!hasActiveFilter && recentAdded.isNotEmpty() && !multiSelectMode) {
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("最近添加（" + recentAdded.size + "）") }
            items(recentAdded, key = { "a:" + it.item.key }) { entry ->
                ContinueCard(entry = entry, coverCornerDp = CoverCorner.dpOf(coverCornerIndex).dp, titleLines = GridTitleLines.linesOf(gridTitleLinesIndex), titleFontSizeIndex = gridTitleFontSizeIndex, subtitleFontSizeIndex = subtitleFontSizeIndex, onClick = { onOpenLibraryItem(entry.item) }, onToggleFavorite = { MediaLibrary.setFavorite(entry.item.key, !entry.item.favorite) }, onMarkRead = { MediaLibrary.setReadOverride(entry.item.key, true) }, onRemoveRecord = { MediaLibrary.clearProgress(entry.item.key) })
            }
        }
        if (!hasActiveFilter && smartGroups.isNotEmpty() && !multiSelectMode) {
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("智能分组") }
            items(smartGroups, key = { "sg:" + it.kind.name }) { sg ->
                SmartGroupCard(group = sg, onClick = { onOpenSmartGroup(sg) })
            }
        }
        // 第257批：筛选态下继续与最近添加专区已整体隐藏，最近专区改为同口径隐藏——原筛选时最近区仍显未过滤全量最近列表，与筛选结果区同屏构成同批条目双显且内容不随筛选变化
        if (!hasActiveFilter) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle(if (recentCollapsed) "最近（${recentShown.size}）" else "最近")
                Spacer(Modifier.weight(1f))
                if (recentShown.isNotEmpty()) {
                    TextButton(onClick = { showClearDialog = true }) {
                        Text("清除", style = MaterialTheme.typography.labelMedium)
                    }
                }
                IconButton(
                    onClick = {
                        recentCollapsed = !recentCollapsed
                        prefs.edit().putBoolean(collapseKey, recentCollapsed).apply()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (recentCollapsed) Icons.Filled.KeyboardArrowDown
                        else Icons.Filled.KeyboardArrowUp,
                        contentDescription = if (recentCollapsed) "展开最近" else "收起最近"
                    )
                }
            }
        }
        if (!recentCollapsed) {
            if (recentShown.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyHint(DialogText.recentEmptyLine517(vaultScope, recent.size))
                }
            }
            items(recentShown, key = { "r:" + it.key }) { progress ->
                RecentCard(progress = progress, item = allEntries.firstOrNull { it.item.key == progress.key }?.item, coverCornerDp = CoverCorner.dpOf(coverCornerIndex).dp, titleLines = GridTitleLines.linesOf(gridTitleLinesIndex), titleFontSizeIndex = gridTitleFontSizeIndex, subtitleFontSizeIndex = subtitleFontSizeIndex, onClick = { onOpenRecent(progress) }, onEditCover = { allEntries.firstOrNull { it.item.key == progress.key }?.let { coverEditItem = it.item } }, onRemoveItem = { onRemoveFromLibrary(allEntries.firstOrNull { it.item.key == progress.key }?.item ?: MediaItem(key = progress.key, type = progress.type, title = progress.title, addedAt = 0L)) }, onEditTagsRecent = { allEntries.firstOrNull { it.item.key == progress.key }?.let { tagEditItem = it.item } })
            }
        }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(Modifier.height(4.dp))
            SectionTitle(
                when {
                    hasActiveFilter -> "筛选结果（${filteredUngrouped.size}）"
                    ungrouped.isEmpty() -> "未分组"
                    else -> "未分组（${ungrouped.size}）"
                }
            )
        }
        if (filteredUngrouped.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (hasActiveFilter) {
                    EmptyHint(DialogText.ungroupedEmptyLine517(true, ungrouped.isEmpty(), ungrouped.isEmpty() && allEntries.isNotEmpty()))
                } else if (allEntries.isEmpty()) {
                    EmptyHint(DialogText.ungroupedEmptyLine(false, true))
                } else if (vaultScope) {
                    EmptyHint("还没有未分组的文件。点右上角“添加到媒体库”勾选文件，或在保险箱“加入保险箱分组”对话框里不选分组直接保存。")
                } else {
                    EmptyHint("还没有未分组的文件。点右上角“添加到媒体库”勾选文件，或在文件管理器“加入媒体库”时不选分组直接保存。")
                }
            }
        } else {
            items(filteredUngrouped, key = { "u:" + it.key }) { item ->
                val entryProgress = remember(version, item.key) { MediaLibrary.getProgress(item.key) }
                UngroupedItemCard(
                    item = item,
                    coverCornerDp = CoverCorner.dpOf(coverCornerIndex).dp,
                    titleLines = GridTitleLines.linesOf(gridTitleLinesIndex),
                    titleFontSizeIndex = gridTitleFontSizeIndex,
                    subtitleFontSizeIndex = subtitleFontSizeIndex,
                    progress = entryProgress,
                    selected = item.key in selectedKeys,
                    multiSelectMode = multiSelectMode,
                    onClick = { if (multiSelectMode) toggleSelection(item.key) else onOpenLibraryItem(item) },
                    onLongPress = { toggleSelection(item.key) },
                    onRemove = { onRemoveFromLibrary(item) },
                    onEditTags = { tagEditItem = item },
                    onEditCover = { coverEditItem = item }
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(Modifier.height(4.dp))
            SectionTitle("分组")
        }
        if (groups.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyHint(
                    if (vaultScope) "还没有分组。点右上角 + 新建，或在保险箱内阅读/播放时点“加入保险箱分组”。"
                    else "还没有分组。点右上角 + 新建，或点右上角“添加到媒体库”加入文件后再归入分组。"
                )
            }
        }
        items(groups, key = { "g:" + it.id }) { group ->
            val groupItems = remember(version, group.id, scope) {
                MediaLibrary.groupItems(group.id).filter { MediaLibrary.keyScope(it.key) == scope }
            }
            GroupFolderCard(
                group = group,
                coverCornerDp = CoverCorner.dpOf(coverCornerIndex).dp,
                titleLines = GridTitleLines.linesOf(gridTitleLinesIndex),
                titleFontSizeIndex = gridTitleFontSizeIndex,
                subtitleFontSizeIndex = subtitleFontSizeIndex,
                collageItems = groupItems.take(4),
                itemCount = groupItems.size,
                finishedCount = GroupStats.scopedCounts(MediaLibraryQuery.entries(groupItems, MediaLibrary.progresses(group.type, scope)), scope).finished,
                onClick = { onOpenGroup(group) },
                onRename = { onRename(group) },
                onDelete = { onDelete(group) },
                onFilterByGroup = { onFilterByGroup(group) },
                menuOpen = menuGroupId == group.id,
                onMenuOpenChange = { open -> onMenuGroupIdChange(if (open) group.id else null) }
            )
        }
    }

    if (showBatchRemoveConfirm && selectedKeys.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBatchRemoveConfirm = false },
            title = { Text("移出媒体库") },
            text = { Text("确定把已选的 " + selectedKeys.size + " 项移出媒体库吗？将同时从所有分组中移除，进度、标题与书签一并清理（与单条移出口径一致）。") },
            confirmButton = {
                TextButton(onClick = {
                    showBatchRemoveConfirm = false
                    val removed = MediaLibrary.removeFromLibrary(selectedKeys)
                    android.widget.Toast.makeText(context, BatchEditReport.line("移出媒体库", selectedKeys.size, removed, selectedKeys.size - removed), android.widget.Toast.LENGTH_SHORT).show()
                    exitMultiSelect()
                }) { Text("移出", color = MaterialTheme.colorScheme.error, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = { TextButton(onClick = { showBatchRemoveConfirm = false }) { Text("取消") } }
        )
    }
    if (showBatchGroupPicker && selectedKeys.isNotEmpty()) {
        BatchGroupPickerDialog(type = type, scope = scope, keys = selectedKeys, onDismiss = { showBatchGroupPicker = false }, onSaved = { added -> val ctx = context; android.widget.Toast.makeText(ctx, "加入分组：新增 " + added + " 项（共 " + selectedKeys.size + " 项）", android.widget.Toast.LENGTH_SHORT).show(); exitMultiSelect() })
    }
    tagEditItem?.let { item -> TagEditDialog(item = item, onDismiss = { tagEditItem = null }) }
    if (showBatchTags && selectedKeys.isNotEmpty()) BatchTagsDialog(keys = selectedKeys, onDismiss = { showBatchTags = false }, onSaved = { showBatchTags = false; exitMultiSelect() })
    if (showBatchRating && selectedKeys.isNotEmpty()) BatchRatingDialog(keys = selectedKeys, onDismiss = { showBatchRating = false }, onSaved = { showBatchRating = false; exitMultiSelect() })
    if (showBatchClearProgress && selectedKeys.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBatchClearProgress = false },
            title = { Text("清除进度") },
            text = { Text("确定清除已选的 " + selectedKeys.size + " 项的阅读/观看进度吗？将回到未开始，不影响条目本身、收藏、标签、评分与备注。") },
            confirmButton = {
                TextButton(onClick = {
                    showBatchClearProgress = false
                    val cleared = MediaLibrary.clearProgressForKeys(selectedKeys)
                    android.widget.Toast.makeText(context, BatchEditReport.line("清除进度", selectedKeys.size, cleared, selectedKeys.size - cleared), android.widget.Toast.LENGTH_SHORT).show()
                    exitMultiSelect()
                }) { Text("清除进度", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showBatchClearProgress = false }) { Text("取消") } }
        )
    }
    if (showBatchNote && selectedKeys.isNotEmpty()) BatchNoteDialog(keys = selectedKeys, onDismiss = { showBatchNote = false }, onSaved = { showBatchNote = false; exitMultiSelect() })
    coverEditItem?.let { item -> CustomCoverDialog(item = item, onDismiss = { coverEditItem = null }) }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("清除最近浏览") },
            text = {
                Text("确定清除“${libraryTypeLabel(type)}”的全部最近浏览记录吗？阅读/播放进度会一并清空，分组和文件本身不受影响。")
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearDialog = false
                    MediaLibrary.clearRecent(type, scope)
                }) { Text("清除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            }
        )
    }
}


/** 智能分组卡片（只读自动聚合）：封面拼贴 + 标题 + 计数，无重命名/删除菜单。 */
@Composable
private fun SmartGroupCard(group: SmartGroups.Group, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        GroupCollage(
            items = group.entries.map { it.item }.take(4),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(RoundedCornerShape(CoverCorner.dpOf(CoverCorner.DEFAULT_INDEX).dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(Modifier.height(6.dp))
        CardTitle(group.title, GridTitleLines.DEFAULT_LINES, GridTitleFontSize.DEFAULT_INDEX)
        // 第574批：卡片副行读屏回整句（计数+条件说明不随单行尾截丢失），可见副行文案本体不变
        Text(
            group.count.toString() + " 项 · " + group.subtitle,
            fontSize = SubtitleFontSize.spOf(SubtitleFontSize.DEFAULT_INDEX).sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { contentDescription = SmartGroups.cardSubtitleContentDescription574(group) }
        )
    }
}

/** 智能分组只读详情：可打开阅读/播放，不可移出/改名，顶部标明自动生成。 */
@Composable
private fun SmartGroupDetail(
    group: SmartGroups.Group,
    coverCornerDp: androidx.compose.ui.unit.Dp,
    titleLines: Int,
    titleFontSizeIndex: Int,
    subtitleFontSizeIndex: Int,
    onOpenItem: (MediaItem) -> Unit
) {
    val smartScreenWidthDp = LocalConfiguration.current.screenWidthDp
    // 第186批：智能分组网格同主网格大屏收窄口径
    val smartWidthDp = ResponsiveLayout.effectiveWidthDp(smartScreenWidthDp)
    val smartNeedsCentering = ResponsiveLayout.needsCentering(smartScreenWidthDp)
    val smartColumns = ResponsiveLayout.columnsForWidth(smartWidthDp, 3, 8, 24)
    val smartGridState = rememberLazyGridState()
    LazyVerticalGrid(
        state = smartGridState,
        columns = GridCells.Fixed(smartColumns),
        modifier = Modifier.then(
            if (smartNeedsCentering) Modifier.widthIn(max = smartWidthDp.dp) else Modifier
        ).fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp)) {
                // 第574批：详情头两行读屏合并一条整句（计数+自动生成+只读说明不重复播报「自动生成」两遍），可见两行文案不变
                val smartHeadDesc574 = SmartGroups.detailHeadContentDescription574(group)
                Text(SmartGroups.headerLine(group), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = smartHeadDesc574 })
                Text(SmartGroups.readOnlyHint(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics { })
                Spacer(Modifier.height(4.dp))
                HorizontalDivider()
            }
        }
        if (group.entries.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { EmptyHint("该智能分组暂时没有条目。") }
        }
        items(group.entries, key = { "sgd:" + it.item.key }) { entry ->
            ContinueCard(
                entry = entry,
                coverCornerDp = coverCornerDp,
                titleLines = titleLines,
                titleFontSizeIndex = titleFontSizeIndex,
                subtitleFontSizeIndex = subtitleFontSizeIndex,
                onClick = { onOpenItem(entry.item) },
                onToggleFavorite = { MediaLibrary.setFavorite(entry.item.key, !entry.item.favorite) },
                onMarkRead = { MediaLibrary.setReadOverride(entry.item.key, true) }
            )
        }
    }
}

@Composable
private fun GroupDetail(
    group: MediaGroup,
    version: Int,
    scope: String,
    onOpenItem: (MediaItem) -> Unit,
    onOpenAll: () -> Unit,
    onRemoveItem: (MediaItem) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val items = remember(version, group.id, scope) {
        MediaLibrary.groupItems(group.id).filter { MediaLibrary.keyScope(it.key) == scope }
    }
    var menuKey by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var coverEditItem445 by remember { mutableStateOf<MediaItem?>(null) }
    var pickerItem by remember { mutableStateOf<MediaItem?>(null) }
    val groupContext = LocalContext.current
    val groupUiPrefs = remember { groupContext.getSharedPreferences("library_ui", Context.MODE_PRIVATE) }
    var coverCornerIndexDetail by remember(group.id, scope) { mutableStateOf(CoverCorner.restoreIndex(groupUiPrefs.getInt(CoverCorner.PREF_KEY, CoverCorner.DEFAULT_INDEX))) }
    var gridTitleLinesIndexDetail by remember(group.id, scope) { mutableStateOf(GridTitleLines.restoreIndex(groupUiPrefs.getInt(GridTitleLines.PREF_KEY, GridTitleLines.DEFAULT_INDEX))) }
    var gridTitleFontSizeIndexDetail by remember(group.id, scope) { mutableStateOf(GridTitleFontSize.restoreIndex(groupUiPrefs.getInt(GridTitleFontSize.PREF_KEY, GridTitleFontSize.DEFAULT_INDEX))) }
    var subtitleFontSizeIndexDetail by remember(group.id, scope) { mutableStateOf(SubtitleFontSize.restoreIndex(groupUiPrefs.getInt(SubtitleFontSize.PREF_KEY, SubtitleFontSize.DEFAULT_INDEX))) }
    var groupHeaderFontSizeIndexDetail by remember(group.id, scope) { mutableStateOf(GroupHeaderFontSize.restoreIndex(groupUiPrefs.getInt(GroupHeaderFontSize.PREF_KEY, GroupHeaderFontSize.DEFAULT_INDEX))) }
    var gridSpacingIndexDetail by remember(group.id, scope) { mutableStateOf(GridSpacing.restoreIndex(groupUiPrefs.getInt(GridSpacing.PREF_KEY, GridSpacing.DEFAULT_INDEX))) }
    val groupScope = rememberCoroutineScope()
    val groupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        groupScope.launch(Dispatchers.IO) {
            try {
                val text = GroupExportList.format(scope, group.name, items, MediaLibrary.progresses(group.type, scope))
                groupContext.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { android.widget.Toast.makeText(groupContext, "分组清单已导出", android.widget.Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { android.widget.Toast.makeText(groupContext, "分组清单导出失败：" + (e.message ?: "未知错误"), android.widget.Toast.LENGTH_LONG).show() }
            }
        }
    }
    val detailScreenWidthDp = LocalConfiguration.current.screenWidthDp
    // 第186批：分组详情网格同主网格大屏收窄口径
    val detailWidthDp = ResponsiveLayout.effectiveWidthDp(detailScreenWidthDp)
    val detailNeedsCentering = ResponsiveLayout.needsCentering(detailScreenWidthDp)
    val detailSpacingDp = GridSpacing.horizontalDpOf(gridSpacingIndexDetail)
    val detailColumns = ResponsiveLayout.columnsForWidth(detailWidthDp, 3, detailSpacingDp, 24)
    val detailGridState = rememberLazyGridState()
    LazyVerticalGrid(
        state = detailGridState,
        columns = GridCells.Fixed(detailColumns),
        modifier = Modifier.then(
            if (detailNeedsCentering) Modifier.widthIn(max = detailWidthDp.dp) else Modifier
        ).fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(GridSpacing.horizontalDpOf(gridSpacingIndexDetail).dp),
        verticalArrangement = Arrangement.spacedBy(GridSpacing.verticalDpOf(gridSpacingIndexDetail).dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val detailFinished = GroupStats.scopedCounts(MediaLibraryQuery.entries(items, MediaLibrary.progresses(group.type, scope)), scope).finished
                    Text(
                        GroupStats.groupDetailTitle426(group.name, GroupStats.Count(items.size, detailFinished)),
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = GroupHeaderFontSize.spOf(groupHeaderFontSizeIndexDetail).sp,
                        modifier = Modifier.weight(1f).semantics { contentDescription = GroupStats.groupDetailTitleContentDescription540(group.name, GroupStats.Count(items.size, detailFinished)) },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (group.type == MediaLibrary.TYPE_VIDEO && items.isNotEmpty()) {
                        TextButton(onClick = onOpenAll) { Text("连播") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(onClick = { showAddDialog = true }) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text("添加内容")
                    }
                    Spacer(Modifier.weight(1f))
                    Text("圆角 " + CoverCorner.label(coverCornerIndexDetail), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("圆角", CoverCorner.label(coverCornerIndexDetail)) })
                    CoverCorner.LABELS.indices.forEach { i -> TextButton(onClick = { coverCornerIndexDetail = i; groupUiPrefs.edit().putInt(CoverCorner.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(CoverCorner.label(i), coverCornerIndexDetail == i), fontWeight = if (coverCornerIndexDetail == i) FontWeight.Bold else FontWeight.Normal, color = if (coverCornerIndexDetail == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) } }
                    Spacer(Modifier.width(4.dp))
                    Text("网格标题 " + GridTitleLines.label(gridTitleLinesIndexDetail), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("网格标题", GridTitleLines.label(gridTitleLinesIndexDetail)) })
                    GridTitleLines.LABELS.indices.forEach { i -> TextButton(onClick = { gridTitleLinesIndexDetail = i; groupUiPrefs.edit().putInt(GridTitleLines.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(GridTitleLines.label(i), gridTitleLinesIndexDetail == i), fontWeight = if (gridTitleLinesIndexDetail == i) FontWeight.Bold else FontWeight.Normal, color = if (gridTitleLinesIndexDetail == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) } }
                    Spacer(Modifier.width(4.dp))
                    Text("分组头字号 " + GroupHeaderFontSize.label(groupHeaderFontSizeIndexDetail), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("分组头字号", GroupHeaderFontSize.label(groupHeaderFontSizeIndexDetail)) })
                    GroupHeaderFontSize.LABELS.indices.forEach { i -> TextButton(onClick = { groupHeaderFontSizeIndexDetail = i; groupUiPrefs.edit().putInt(GroupHeaderFontSize.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(GroupHeaderFontSize.label(i), groupHeaderFontSizeIndexDetail == i), fontWeight = if (groupHeaderFontSizeIndexDetail == i) FontWeight.Bold else FontWeight.Normal, color = if (groupHeaderFontSizeIndexDetail == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) } }
                    Spacer(Modifier.width(4.dp))
                    Text("网格标题字号 " + GridTitleFontSize.label(gridTitleFontSizeIndexDetail), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("网格标题字号", GridTitleFontSize.label(gridTitleFontSizeIndexDetail)) })
                    GridTitleFontSize.LABELS.indices.forEach { i -> TextButton(onClick = { gridTitleFontSizeIndexDetail = i; groupUiPrefs.edit().putInt(GridTitleFontSize.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(GridTitleFontSize.label(i), gridTitleFontSizeIndexDetail == i), fontWeight = if (gridTitleFontSizeIndexDetail == i) FontWeight.Bold else FontWeight.Normal, color = if (gridTitleFontSizeIndexDetail == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) } }
                    Spacer(Modifier.width(4.dp))
                    Text("网格间距 " + GridSpacing.label(gridSpacingIndexDetail), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = A11yLabels.optionGroupLabel("网格间距", GridSpacing.label(gridSpacingIndexDetail)) })
                    GridSpacing.LABELS.indices.forEach { i -> TextButton(onClick = { gridSpacingIndexDetail = i; groupUiPrefs.edit().putInt(GridSpacing.PREF_KEY, i).apply() }) { Text(A11yLabels.optionLabel(GridSpacing.label(i), gridSpacingIndexDetail == i), fontWeight = if (gridSpacingIndexDetail == i) FontWeight.Bold else FontWeight.Normal, color = if (gridSpacingIndexDetail == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) } }
                    if (items.isNotEmpty()) TextButton(onClick = { groupExportLauncher.launch("分组清单.txt") }) { Text(if (scope == "vault") "导出清单（脱敏）" else "导出分组清单") }
                    TextButton(onClick = onRename) { Text("重命名") }
                    TextButton(onClick = onDelete) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            HorizontalDivider()
        }
        if (items.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyHint("分组为空。点上方“添加内容”勾选文件，或在查看器里点“加入分组”。")
            }
        }
        items(items, key = { "i:" + it.key }) { item ->
            GroupItemCard(
                item = item,
                coverCornerDp = CoverCorner.dpOf(coverCornerIndexDetail).dp,
                titleLines = GridTitleLines.linesOf(gridTitleLinesIndexDetail),
                titleFontSizeIndex = gridTitleFontSizeIndexDetail,
                subtitleFontSizeIndex = subtitleFontSizeIndexDetail,
                onClick = { onOpenItem(item) },
                onRemove = { onRemoveItem(item) },
                onJoinGroups = { pickerItem = item },
                onEditCover = { coverEditItem445 = item },
                menuOpen = menuKey == item.key,
                onMenuOpenChange = { open -> menuKey = if (open) item.key else null }
            )
        }
    }

    if (showAddDialog) {
        AddToGroupDialog(group = group, onDismiss = { showAddDialog = false })
    }
    pickerItem?.let { item ->
        GroupPickerDialog(
            type = group.type,
            itemKey = item.key,
            itemTitle = item.title,
            onDismiss = { pickerItem = null }
        )
    }
    coverEditItem445?.let { item -> CustomCoverDialog(item = item, onDismiss = { coverEditItem445 = null }) }
}

/** 最近记录的书架卡片：封面 + 角标 + 书名（两行）+ 进度 + 更多菜单（加入分组）。 */
@Composable
private fun RecentCard(progress: MediaProgress, item: MediaItem?, coverCornerDp: androidx.compose.ui.unit.Dp = CoverCorner.dpOf(CoverCorner.DEFAULT_INDEX).dp, titleLines: Int = GridTitleLines.DEFAULT_LINES, titleFontSizeIndex: Int = GridTitleFontSize.DEFAULT_INDEX, subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX, onClick: () -> Unit, onEditCover: () -> Unit = {}, onRemoveItem: () -> Unit = {}, onEditTagsRecent: () -> Unit = {}) {
    var menuOpen by remember { mutableStateOf(false) }
    var showGroupPicker by remember { mutableStateOf(false) }
    var showNote by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showRatingRecent by remember { mutableStateOf(false) }
    // 第503批：继续卡补收藏/已读完状态项（与主卡同源 MediaEntry.readState），item 为 null 时隐藏状态项避免假状态
    val recentHasStatus503 = CardInfoDedup.recentCardHasStatusActions503(item != null)
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        CoverWithBadge(
            key = progress.key,
            type = progress.type,
            title = progress.title,
            vault = progress.key.startsWith("v:"),
            coverCornerDp = coverCornerDp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
        )
        Spacer(Modifier.height(6.dp))
        CardTitle(progress.title, titleLines, titleFontSizeIndex)
        if (item != null) { NoteSummaryText(item, subtitleFontSizeIndex); SizeText(item, subtitleFontSizeIndex) }
        RecentOpenedText(progress.updatedAt, subtitleFontSizeIndex)
        ProgressLine(progress, subtitleFontSizeIndex)
        if (progress.type == MediaLibrary.TYPE_MANGA) {
            val mangaStats = MangaPageSpeed.statsOf(progress.spentMs, progress.value, progress.total)
            val mangaLine = MangaPageSpeed.cardSummaryLine(mangaStats, percentOf(progress) != null)
            if (mangaLine.isNotEmpty()) {
                Text(mangaLine, fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(2.dp))
        // 第557批：手动已读完标记取 MediaEntry.readState 同源（与继续卡 readFinishedContinue393 同口径），
        // 百分比未满时底行补已读完段（393 批继续卡同问题面），满百分进度行已报不复读。
        val recentReadFinished557 = item != null && MediaEntry(item, progress).readState == MediaReadState.FINISHED
        val recentBottomLine557 = CardInfoDedup.recentReadFinishedLine557(recentReadFinished557, percentOf(progress) != null, percentOf(progress) ?: 0, item?.favorite == true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 第557批：底行恒空时不再渲染空 Text（空行占高与继续卡 Spacer 占位口径分叉），非空时同既有底行渲染
            if (CardInfoDedup.showBottomText557(recentBottomLine557)) {
                Text(
                    recentBottomLine557,
                    fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = A11yLabels.itemMoreLabel(progress.title),
                        modifier = Modifier.size(24.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("自定义封面…") },
                        leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                        onClick = { menuOpen = false; onEditCover() }
                    )
                    DropdownMenuItem(
                        text = { Text("刷新封面") },
                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            MediaThumbnails.refresh(progress.key, progress.type)
                        }
                    )
                    if (item?.customCover != null) {
                        DropdownMenuItem(
                            text = { Text("恢复自动封面") },
                            onClick = {
                                menuOpen = false
                                MediaLibrary.setCustomCover(progress.key, null)
                                MediaThumbnails.invalidate(progress.key, progress.type)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (item?.note?.isNotEmpty() == true) "编辑备注" else "添加备注") },
                        leadingIcon = { Icon(Icons.Filled.Note, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            showNote = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("重命名显示名…") },
                        leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            showRename = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("加入分组…") },
                        leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            showGroupPicker = true
                        }
                    )
                    if (recentHasStatus503 && item != null) {
                        DropdownMenuItem(text = { Text(if (item.favorite) "取消收藏" else "收藏") }, leadingIcon = { Icon(if (item.favorite) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = null) }, onClick = { menuOpen = false; MediaLibrary.setFavorite(item.key, !item.favorite) })
                        DropdownMenuItem(text = { Text(if (MediaEntry(item, progress).readState == MediaReadState.FINISHED) "标记未读" else "标记已读完") }, onClick = { menuOpen = false; val fin503 = MediaEntry(item, progress).readState == MediaReadState.FINISHED; MediaLibrary.setReadOverride(item.key, if (fin503) false else true) })
                        DropdownMenuItem(text = { Text("编辑标签") }, leadingIcon = { Icon(Icons.Filled.LocalOffer, contentDescription = null) }, onClick = { menuOpen = false; onEditTagsRecent() })
                        DropdownMenuItem(text = { Text(if (item.rating > 0) "评分（" + item.rating + "/5）" else "评分") }, leadingIcon = { Icon(Icons.Filled.StarBorder, contentDescription = null) }, onClick = { menuOpen = false; showRatingRecent = true })
                    }
                    DropdownMenuItem(text = { Text("移出媒体库", color = MaterialTheme.colorScheme.error) }, leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }, onClick = { menuOpen = false; onRemoveItem() })
                }
            }
        }
    }
    if (showRatingRecent && item != null) RatingDialog(item) { showRatingRecent = false }
    if (showRename) DisplayNameEditDialog(progress.key, progress.title) { showRename = false }
    if (showNote && item != null) NoteEditDialog(item) { showNote = false }
    if (showGroupPicker) {
        GroupPickerDialog(
            type = progress.type,
            itemKey = progress.key,
            itemTitle = progress.title,
            onDismiss = { showGroupPicker = false }
        )
    }
}

@Composable
private fun RatingStars(rating: Int, subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX) {
    if (rating <= 0) return
    Text("★".repeat(rating.coerceIn(1,5)) + "☆".repeat((5-rating).coerceIn(0,5)), fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
}

@Composable
private fun RecentOpenedText(atMs: Long, subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX) {
    val text = RecentOpenedFormat.format(atMs, System.currentTimeMillis())
    if (text.isNotEmpty()) {
        Text(text, fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SizeText(item: MediaItem, subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX) {
    val text = MediaSize.format(item.sizeBytes)
    if (text.isNotEmpty()) {
        Text(text, fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DisplayNameEditDialog(key: String, currentTitle: String, onDismiss: () -> Unit) {
    var text by remember(key, currentTitle) { mutableStateOf(currentTitle) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("重命名显示名") }, text = {
        Column {
            OutlinedTextField(value = text, onValueChange = { text = it.take(DisplayNameValidation.MAX_LENGTH); error = null }, label = { Text("显示名（最多 80 字，不改源文件）") }, maxLines = 2)
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
        }
    }, confirmButton = {
        TextButton(onClick = {
            if (MediaLibrary.renameDisplayName(key, text)) {
                onDismiss()
            } else {
                error = if (DisplayNameValidation.validate(text).status == DisplayNameValidation.Status.EMPTY) "显示名不能为空" else "无法重命名（保险箱条目需先解锁）"
            }
        }) { Text("保存") }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}

@Composable
private fun NoteSummaryText(item: MediaItem, subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX) {
    val summary = EntryNotes.summary(item.note)
    if (summary.isNotEmpty()) {
        Text(summary, fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NoteEditDialog(item: MediaItem, onDismiss: () -> Unit) {
    var text by remember(item.key, item.note) { mutableStateOf(item.note) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("条目备注") }, text = {
        Column {
            OutlinedTextField(value = text, onValueChange = { text = it.take(EntryNotes.MAX_NOTE_CHARS) }, label = { Text("备注（最多 200 字）") }, minLines = 3, maxLines = 6)
            Text("${text.length} / ${EntryNotes.MAX_NOTE_CHARS}", style = MaterialTheme.typography.labelSmall)
        }
    }, confirmButton = { TextButton(onClick = { MediaLibrary.setNote(item.key, text); onDismiss() }) { Text("保存") } }, dismissButton = {
        Row { TextButton(onClick = { MediaLibrary.setNote(item.key, ""); onDismiss() }) { Text("清除备注") }; TextButton(onClick = onDismiss) { Text("取消") } }
    })
}

@Composable
private fun RatingDialog(item: MediaItem, onDismiss: () -> Unit) {
    var current by remember(item.key) { mutableStateOf(item.rating) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("评分") }, text = {
        Column {
            Row {
                for (n in 1..5) {
                    IconButton(onClick = { current = n }, modifier = Modifier.semantics { selected = n == current }) { Icon(if (n <= current) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = A11yLabels.ratingStarLabel(n, current), tint = MaterialTheme.colorScheme.primary) }
                }
            }
            Text(if (current == 0) "未评分" else "$current / 5 星", style = MaterialTheme.typography.labelMedium)
        }
    }, confirmButton = { TextButton(onClick = { MediaLibrary.setRating(item.key, current); onDismiss() }) { Text("保存") } }, dismissButton = {
        Row { TextButton(onClick = { MediaLibrary.setRating(item.key, 0); onDismiss() }) { Text("清除评分") }; TextButton(onClick = onDismiss) { Text("取消") } }
    })
}

/** 未分组条目的书架卡片：封面 + 角标 + 标题 + 更多菜单（加入分组 / 移出媒体库）。 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun UngroupedItemCard(
    item: MediaItem,
    coverCornerDp: androidx.compose.ui.unit.Dp = CoverCorner.dpOf(CoverCorner.DEFAULT_INDEX).dp,
    titleLines: Int = GridTitleLines.DEFAULT_LINES,
    titleFontSizeIndex: Int = GridTitleFontSize.DEFAULT_INDEX,
    subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX,
    progress: MediaProgress? = null,
    selected: Boolean = false,
    multiSelectMode: Boolean = false,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {},
    onRemove: () -> Unit,
    onEditTags: () -> Unit = {},
    onEditCover: () -> Unit = {}
) {
    var menuOpen by remember { mutableStateOf(false) }
    var showGroupPicker by remember { mutableStateOf(false) }
    var showRating by remember { mutableStateOf(false) }
    var showNote by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    val vault = item.key.startsWith("v:")
    // 第189批：悬停给出淡底分辨（选中态优先），右键等同长按打开同一菜单
    var hovered by remember { mutableStateOf(false) }
    val hoverSource = remember { MutableInteractionSource() }
    LaunchedEffect(hoverSource) {
        hoverSource.interactions.collect { interaction ->
            when (interaction) {
                is HoverInteraction.Enter -> hovered = true
                is HoverInteraction.Exit -> hovered = false
            }
        }
    }
    Column(
        modifier = Modifier
            .hoverable(hoverSource)
            .pointerInput(onLongPress) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (PointerInputPolicy.secondaryActsAsLongPress(event.buttons.isSecondaryPressed, event.changes.any { it.pressed })) {
                            onLongPress()
                        }
                    }
                }
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else if (hovered) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.18f) else Color.Transparent, RoundedCornerShape(10.dp))
            .padding(4.dp)
    ) {
        CoverWithBadge(
            key = item.key,
            type = item.type,
            title = item.title,
            vault = vault,
            selected = selected,
            coverCornerDp = coverCornerDp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
        )
        Spacer(Modifier.height(6.dp))
        CardTitle(item.title, titleLines, titleFontSizeIndex)
        NoteSummaryText(item, subtitleFontSizeIndex)
        SizeText(item, subtitleFontSizeIndex)
        RecentOpenedText(progress?.updatedAt ?: item.lastOpenedAt, subtitleFontSizeIndex)
        RatingStars(item.rating, subtitleFontSizeIndex)
        if (item.tags.isNotEmpty()) {
            Text(item.tags.joinToString(" ") { "#$it" }, fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // 第327批：底部行口径与下方 bottomLine 同源——无进度摘要且有累计时长时底部报累计，进度行百分比文案收口。
        val bottomHasSpent327 = progress == null && item.spentMs > 0L
        // 第393批：手动已读完状态传进度行与底部行（percentTextGated 仍只管无百分比时底行累计门控）
        val readFinishedUngrouped393 = MediaEntry(item, progress).readState == MediaReadState.FINISHED
        ProgressLine(progress, subtitleFontSizeIndex, showPercentText = CardInfoDedup.percentTextGatedByBottomSpent(percentOf(progress) ?: 0, bottomHasSpent327).isNotEmpty(), readFinished = readFinishedUngrouped393)
        if (item.type == MediaLibrary.TYPE_MANGA) {
            val mangaStats = MangaPageSpeed.statsOf(item.spentMs, progress?.value ?: 0L, progress?.total ?: 0L)
            val mangaLine = MangaPageSpeed.cardSummaryLine(mangaStats, percentOf(progress) != null)
            if (mangaLine.isNotEmpty()) {
                Text(mangaLine, fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val rawBottomSummary = CardInfoDedup.visibleProgressSummary(progress?.let { progressSummary(it) }, percentOf(progress) != null)
            val bottomSummary = CardInfoDedup.finishedProgressSummary(rawBottomSummary, percentOf(progress) != null && CardInfoDedup.isFinished(percentOf(progress) ?: 0))
            // 第393批：底部行在进度行无百分比文案且手动已读完时补已读完段（进度行已报或自动满百分不补）
            val bottomText = CardInfoDedup.bottomLineWithRead393(item.favorite, readFinishedUngrouped393, CardInfoDedup.percentTextGatedByBottomSpent(percentOf(progress) ?: 0, bottomHasSpent327).isNotEmpty(), bottomSummary, item.spentMs) { MediaLibraryQuery.formatSpent(it) }
            if (CardInfoDedup.hasBottomLine(item.favorite, bottomSummary, item.spentMs)) {
                Text(
                    bottomText,
                    fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            // 第581批：多选态隐藏单卡常驻更多钮（长按与点击均走切换选中，单条菜单与批量语境冲突；非多选原样显）
            Box {
                if (me.zhanghai.android.files.library.TransientSelection.cardMoreMenuVisible581(multiSelectMode)) {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = A11yLabels.itemMoreLabel(item.title),
                        modifier = Modifier.size(24.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (item.favorite) "取消收藏" else "收藏") },
                        leadingIcon = { Icon(if (item.favorite) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            MediaLibrary.setFavorite(item.key, !item.favorite)
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                when (MediaEntry(item, progress).readState) {
                                    MediaReadState.FINISHED -> "标记未读"
                                    else -> "标记已读完"
                                }
                            )
                        },
                        onClick = {
                            menuOpen = false
                            val finished = MediaEntry(item, progress).readState == MediaReadState.FINISHED
                            MediaLibrary.setReadOverride(item.key, if (finished) false else true)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("编辑标签") },
                        leadingIcon = { Icon(Icons.Filled.LocalOffer, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onEditTags()
                        }
                    )
                    DropdownMenuItem(text = { Text(if (item.rating > 0) "评分（${item.rating}/5）" else "评分") }, leadingIcon = { Icon(Icons.Filled.StarBorder, contentDescription = null) }, onClick = { menuOpen = false; showRating = true })
                    DropdownMenuItem(text = { Text(if (item.note.isNotEmpty()) "编辑备注" else "添加备注") }, leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) }, onClick = { menuOpen = false; showNote = true })
                    DropdownMenuItem(
                        text = { Text("重命名显示名…") },
                        leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            showRename = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("加入分组…") },
                        leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            showGroupPicker = true
                        }
                    )
                    // 第445批：主卡菜单补封面三项与续看卡同源（此前仅刷新一项，自定义与恢复入口缺失）
                    DropdownMenuItem(
                        text = { Text("自定义封面…") },
                        leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                        onClick = { menuOpen = false; onEditCover() }
                    )
                    if (item.customCover != null) {
                        DropdownMenuItem(
                            text = { Text("恢复自动封面") },
                            onClick = {
                                menuOpen = false
                                MediaLibrary.setCustomCover(item.key, null)
                                MediaThumbnails.invalidate(item.key, item.type)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("刷新封面") },
                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            MediaThumbnails.refresh(item.key, item.type)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("移出媒体库", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        }
                    )
                }
                }
            }
        }
    }
    if (showRename) DisplayNameEditDialog(item.key, item.title) { showRename = false }
    if (showRating) RatingDialog(item) { showRating = false }
    if (showNote) NoteEditDialog(item) { showNote = false }
    if (showGroupPicker) {
        GroupPickerDialog(
            type = item.type,
            itemKey = item.key,
            itemTitle = item.title,
            onDismiss = { showGroupPicker = false }
        )
    }
}

/** 分组卡片：多封面拼贴 + 分组名 + 共 N 本 + 更多菜单（重命名/删除）。 */
@Composable
private fun GroupFolderCard(
    group: MediaGroup,
    coverCornerDp: androidx.compose.ui.unit.Dp = CoverCorner.dpOf(CoverCorner.DEFAULT_INDEX).dp,
    titleLines: Int = GridTitleLines.DEFAULT_LINES,
    titleFontSizeIndex: Int = GridTitleFontSize.DEFAULT_INDEX,
    subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX,
    collageItems: List<MediaItem>,
    itemCount: Int,
    finishedCount: Int = 0,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onFilterByGroup: () -> Unit = {},
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit
) {
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        GroupCollage(
            items = collageItems,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(RoundedCornerShape(coverCornerDp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(Modifier.height(6.dp))
        CardTitle(group.name, titleLines, titleFontSizeIndex)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                GroupStats.groupCardLine426(GroupStats.Count(itemCount.coerceAtLeast(0), finishedCount.coerceAtLeast(0))),
                fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(
                    onClick = { onMenuOpenChange(true) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = A11yLabels.groupMoreLabel(group.name),
                        modifier = Modifier.size(24.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { onMenuOpenChange(false) }
                ) {
                    DropdownMenuItem(
                        text = { Text("重命名") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                            onMenuOpenChange(false)
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("按此分组筛选条目") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        onClick = {
                            onMenuOpenChange(false)
                            onFilterByGroup()
                        }
                    )
                    DropdownMenuItem(
                        // 第503批：删除分组危险色与普通项（重命名/筛选）区分（CardInfoDedup.dangerMenuItem503 同口径）
                        text = { Text("删除分组", color = if (CardInfoDedup.dangerMenuItem503("删除分组")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = if (CardInfoDedup.dangerMenuItem503("删除分组")) MaterialTheme.colorScheme.error else LocalContentColor.current) },
                        onClick = {
                            onMenuOpenChange(false)
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

/** 分组详情里的条目卡片。 */
@Composable
private fun GroupItemCard(
    item: MediaItem,
    coverCornerDp: androidx.compose.ui.unit.Dp = CoverCorner.dpOf(CoverCorner.DEFAULT_INDEX).dp,
    titleLines: Int = GridTitleLines.DEFAULT_LINES,
    titleFontSizeIndex: Int = GridTitleFontSize.DEFAULT_INDEX,
    subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onJoinGroups: () -> Unit,
    onEditCover: () -> Unit = {},
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit
) {
    val vault = item.key.startsWith("v:")
    var showNoteForGroup by remember { mutableStateOf<MediaItem?>(null) }
    var showRenameForGroup by remember { mutableStateOf(false) }
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        CoverWithBadge(
            key = item.key,
            type = item.type,
            title = item.title,
            vault = vault,
            coverCornerDp = coverCornerDp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
        )
        Spacer(Modifier.height(6.dp))
        CardTitle(item.title, titleLines, titleFontSizeIndex)
        NoteSummaryText(item, subtitleFontSizeIndex)
        SizeText(item, subtitleFontSizeIndex)
        RecentOpenedText(item.lastOpenedAt, subtitleFontSizeIndex)
        // 第393批：组内卡补标记行（收藏与手动已读完同文同序与主卡底行一致），进度条与百分比仍由主卡与继续卡承载、组内不加避免分叉
        val groupMarkText393 = CardInfoDedup.groupMarkLine393(item.favorite, item.readOverride == true)
        if (groupMarkText393.isNotEmpty()) {
            Text(groupMarkText393, fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 第 156 批：来源文字与封面角标重复显示，去其一（角标已常驻）
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(
                    onClick = { onMenuOpenChange(true) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = A11yLabels.itemMoreLabel(item.title),
                        modifier = Modifier.size(24.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { onMenuOpenChange(false) }
                ) {
                    DropdownMenuItem(
                        text = { Text("加入分组…") },
                        leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                        onClick = {
                            onMenuOpenChange(false)
                            onJoinGroups()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (item.note.isNotEmpty()) "编辑备注" else "添加备注") },
                        leadingIcon = { Icon(Icons.Filled.Note, contentDescription = null) },
                        onClick = {
                            onMenuOpenChange(false)
                            showNoteForGroup = item
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("重命名显示名…") },
                        leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                        onClick = {
                            onMenuOpenChange(false)
                            showRenameForGroup = true
                        }
                    )
                    // 第445批：分组卡菜单补封面三项与续看卡同源（此前仅刷新一项，自定义与恢复入口缺失）
                    DropdownMenuItem(
                        text = { Text("自定义封面…") },
                        leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                        onClick = { onMenuOpenChange(false); onEditCover() }
                    )
                    if (item.customCover != null) {
                        DropdownMenuItem(
                            text = { Text("恢复自动封面") },
                            onClick = {
                                onMenuOpenChange(false)
                                MediaLibrary.setCustomCover(item.key, null)
                                MediaThumbnails.invalidate(item.key, item.type)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("刷新封面") },
                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                        onClick = {
                            onMenuOpenChange(false)
                            MediaThumbnails.refresh(item.key, item.type)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("移出分组", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            onMenuOpenChange(false)
                            onRemove()
                        }
                    )
                }
            }
        }
    }
    if (showRenameForGroup) DisplayNameEditDialog(item.key, item.title) { showRenameForGroup = false }
    GroupItemNoteDialog(showNoteForGroup) { showNoteForGroup = null }
}

/** 分组内卡片备注弹窗挂载点（菜单回调置位后渲染）。 */
@Composable
private fun GroupItemNoteDialog(item: MediaItem?, onDismiss: () -> Unit) {
    if (item != null) NoteEditDialog(item, onDismiss)
}

/** 封面 + 右上角来源角标（保险箱 / 本地）。 */
@Composable
private fun CoverWithBadge(
    key: String,
    type: String,
    title: String,
    vault: Boolean,
    selected: Boolean = false,
    coverCornerDp: androidx.compose.ui.unit.Dp = CoverCorner.dpOf(CoverCorner.DEFAULT_INDEX).dp,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        MediaThumbnail(
            key = key,
            type = type,
            title = title,
            cornerRadius = coverCornerDp,
            modifier = Modifier.fillMaxSize(),
            // 第362批：书架卡片封面下方已有同名 CardTitle，封面内不再双报同一标题（拼贴列表格等无下方标题处仍默认显示）
            showCoverTitle = false
        )
        if (selected) {
            // 第387批：选中勾角标加深色描边衬底（亮封面/白底封面上浅色勾难辨）并报选中态，与右侧来源角标异侧不重叠；勾本身语义不变
            Box(modifier = Modifier.align(Alignment.TopStart).padding(4.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(4.dp))) {
                Checkbox(checked = true, onCheckedChange = null, modifier = Modifier.semantics { stateDescription = "已选中" })
            }
        }
        Surface(
            // 第121批：徽章底色为既定深彩色（保险箱橙 4.66 / 本地绿 5.39 对白字均达正文对比度），白字不随主题变、不改；浅彩底改走 BadgeTextColor 深字前的既有口径不变
            color = if (vault) Color(0xFFC2520A) else Color(0xFF1F7A38),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
        ) {
            Text(
                text = if (vault) "保险箱" else "本地",
                color = Color.White,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun CardTitle(title: String, titleLines: Int = GridTitleLines.DEFAULT_LINES, titleFontSizeIndex: Int = GridTitleFontSize.DEFAULT_INDEX) {
    Text(
        text = title,
        modifier = Modifier.semantics { contentDescription = CardInfoDedup.cardTitleContentDescription540(title) },
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        fontSize = GridTitleFontSize.spOf(titleFontSizeIndex).sp,
        lineHeight = GridTitleFontSize.lineHeightSpOf(titleFontSizeIndex).sp,
        maxLines = titleLines.coerceAtLeast(1),
        overflow = TextOverflow.Ellipsis
    )
}

/** 分组拼贴封面：1 个占满，2~4 个按 2x2 排列，空位用底色。 */
@Composable
private fun GroupCollage(items: List<MediaItem>, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        when {
            items.isEmpty() -> {
                Text(
                    "空分组",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            items.size == 1 -> {
                MediaThumbnail(
                    key = items[0].key,
                    type = items[0].type,
                    title = items[0].title,
                    cornerRadius = 0.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CollageCell(items.getOrNull(0), Modifier.weight(1f).fillMaxHeight())
                        CollageCell(items.getOrNull(1), Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CollageCell(items.getOrNull(2), Modifier.weight(1f).fillMaxHeight())
                        CollageCell(items.getOrNull(3), Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun CollageCell(item: MediaItem?, modifier: Modifier = Modifier) {
    if (item == null) {
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    } else {
        MediaThumbnail(
            key = item.key,
            type = item.type,
            title = item.title,
            cornerRadius = 0.dp,
            modifier = modifier
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp)
    )
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

/** 分组重命名（带校验）：校验通过才调用 MediaLibrary.renameGroup；失败返回 null 并保留对话框由调用方提示。
 *  校验在同类型同作用域内进行并排除自身，故原名保存/仅改大小写合法；保险箱条目仅改分组名（按 id 引用），不触及标题。 */
private fun renameGroupWithValidation(group: MediaGroup, rawName: String, type: String, scope: String): String? {
    val others = MediaLibrary.groups(type, scope)
        .filter { it.id != group.id }
        .map { it.name }
    val validation = GroupNameValidation.validate(rawName, others)
    if (validation.status != GroupNameValidation.Status.OK) return null
    return if (MediaLibrary.renameGroup(group.id, validation.normalizedName)) validation.normalizedName else null
}

@Composable
private fun GroupNameDialog(
    title: String,
    initial: String,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("分组名称") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onConfirm(name) }),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name) }) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 进度百分比文本（总量未知时返回 null，卡片不显示条）。 */
private fun percentOf(p: MediaProgress?): Int? {
    if (p == null || p.total <= 0) return null
    // 第120批：与 MediaEntry.percent 同口径四舍五入，避免本地卡片（向下截断）与随机一本/平均百分比显示不一致
    return ((p.value * 100L + p.total / 2L) / p.total).toInt().coerceIn(0, 100)
}

/** 卡片底部进度条（总量已知时）：显示百分比与“已读完”状态。 */
@Composable
private fun ProgressLine(progress: MediaProgress?, subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX, showPercentText: Boolean = true, readFinished: Boolean = false) {
    val pct = percentOf(progress) ?: return
    Spacer(Modifier.height(4.dp))
    LinearProgressIndicator(
        progress = { pct / 100f },
        modifier = Modifier.fillMaxWidth().height(4.dp)
    )
    Spacer(Modifier.height(2.dp))
    // 第327批：底部行已报累计时长（无进度摘要时）时，百分比文案同卡收口不重复报时长类信息；进度条本身保留。
    // 第393批：文案收口时不再渲染空 Text（空行下多占一行高）；手动已读完且百分比未满时报已读完三字与自动满百分口径可辨
    val progressText393 = if (showPercentText) CardInfoDedup.finishedStateText422(pct, readFinished) else ""
    if (progressText393.isNotEmpty()) {
        Text(
            progressText393,
            fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp,
            color = if (CardInfoDedup.isFinished(pct) || readFinished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** 顶部工具条：搜索框 + 状态筛选 + 排序菜单 + 密度切换 + 统计行。 */
@Composable
private fun LibraryToolsBar(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    statsText: String,
    filter: MediaStateFilter,
    onFilterChange: (MediaStateFilter) -> Unit,
    sortOrder: MediaSortOrder,
    onSortChange: (MediaSortOrder) -> Unit,
    columns: Int,
    onColumnsChange: (Int) -> Unit,
    showSortMenu: Boolean,
    onShowSortMenuChange: (Boolean) -> Unit,
    tagChipFontSizeIndex: Int = TagChipFontSize.DEFAULT_INDEX,
    filterChipFontSizeIndex: Int = FilterChipFontSize.DEFAULT_INDEX,
    searchFontSizeIndex: Int = LibrarySearchFontSize.DEFAULT_INDEX,
    tagFilters: List<String> = emptyList(),
    tagCounts: Map<String, Int> = emptyMap(),
    selectedTags: Set<String> = emptySet(),
    onTagsChange: (Set<String>) -> Unit = {},
    onClearTags: () -> Unit = {},
    onlyHighRating: Boolean = false,
    onOnlyHighRatingChange: (Boolean) -> Unit = {},
    favoriteFirst: Boolean = false,
    onFavoriteFirstChange: (Boolean) -> Unit = {},
    groupFilterId: String? = null,
    groupFilterName: String? = null,
    onGroupFilterChange: (String?) -> Unit = {},
    onPickRandom: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)) {
        val showSearchClear375 = LibrarySearchBarUi.shouldShowSearchClear375(query.text)
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = LibrarySearchFontSize.spOf(searchFontSizeIndex).sp),
            placeholder = { Text("搜索标题…", fontSize = LibrarySearchFontSize.spOf(searchFontSizeIndex).sp) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "搜索") },
            trailingIcon = {
                if (showSearchClear375) {
                    IconButton(onClick = { onQueryChange(TextFieldValue("")) }) {
                        Icon(Icons.Filled.Close, contentDescription = "清除搜索")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors()
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MediaStateFilter.values().forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { onFilterChange(f) },
                    label = { Text(filterLabel(f), fontSize = FilterChipFontSize.spOf(filterChipFontSizeIndex).sp) },
                    modifier = Modifier.semantics { LibrarySearchBarUi.filterChipStateDescription546(filterLabel(f), filter == f).let { if (it.isNotEmpty()) stateDescription = it } }
                )
            }
            Spacer(Modifier.width(6.dp))
            Box {
                TextButton(onClick = { onShowSortMenuChange(true) }) {
                    Text(sortLabel(sortOrder), style = MaterialTheme.typography.labelMedium)
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "排序", modifier = Modifier.size(16.dp))
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { onShowSortMenuChange(false) }) {
                    MediaSortOrder.values().forEach { order ->
                        DropdownMenuItem(
                            // 第254批：当前排序已由工具栏按钮名承载，菜单项不再尾拼勾号双显
                            text = { Text(sortLabel(order) + if (order == sortOrder && MediaLibraryQuery.sortMenuShowsCurrentMark()) "  ✓" else "") },
                            onClick = { onShowSortMenuChange(false); onSortChange(order) }
                        )
                    }
                }
            }
            TextButton(onClick = { onColumnsChange(if (columns >= 4) 2 else columns + 1) }) {
                Text("密度 $columns 列", style = MaterialTheme.typography.labelMedium)
            }
            TextButton(onClick = onPickRandom) { Text("随便看看", style = MaterialTheme.typography.labelMedium) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = onlyHighRating, onClick = { onOnlyHighRatingChange(!onlyHighRating) }, label = { Text("只看 4 星以上", fontSize = FilterChipFontSize.spOf(filterChipFontSizeIndex).sp) })
            FilterChip(selected = favoriteFirst, onClick = { onFavoriteFirstChange(!favoriteFirst) }, label = { Text("收藏置顶", fontSize = FilterChipFontSize.spOf(filterChipFontSizeIndex).sp) }, modifier = Modifier.semantics { stateDescription = if (favoriteFirst) "收藏置顶排序，已选中" else "收藏置顶排序，未选中" })
        }
        if (tagFilters.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = selectedTags.isEmpty(), onClick = { onClearTags() }, label = { Text("全部标签", fontSize = TagChipFontSize.spOf(tagChipFontSizeIndex).sp) })
                tagFilters.forEach { t ->
                    val n = TagFilter.normalize(t)
                    val c = MediaLibraryQuery.tagChipCount(tagCounts, t)
                    FilterChip(selected = n in selectedTags, onClick = { onTagsChange(TagFilter.toggle(selectedTags, t)) }, label = { Text(LibrarySearchBarUi.tagChipLabel375(t, c), fontSize = TagChipFontSize.spOf(tagChipFontSizeIndex).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = LibrarySearchBarUi.tagChipContentDescription525(t, c) }) })
                }
                if (selectedTags.isNotEmpty()) {
                    TextButton(onClick = { onClearTags() }) { Text(MediaLibraryQuery.clearTagsButtonText(selectedTags.size), style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
        if (groupFilterName != null) {
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("分组筛选：" + LibrarySearchBarUi.groupFilterName375(groupFilterName), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { contentDescription = LibrarySearchBarUi.groupFilterContentDescription525(groupFilterName) })
                TextButton(onClick = { onGroupFilterChange(null) }) { Text("清除", style = MaterialTheme.typography.labelMedium) }
            }
            Text(LibrarySearchBarUi.groupFilterHint451(true), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        }
        if (statsText.isNotBlank()) {
            Text(statsText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

/** 多选批量条：收藏/取消、标记已读/未读/清除标记、加入分组、移出媒体库（带确认）。 */
@Composable
private fun BatchActionBar(
    count: Int,
    onClose: () -> Unit,
    onFavorite: () -> Unit,
    onUnfavorite: () -> Unit,
    onMarkRead: () -> Unit,
    onMarkUnread: () -> Unit,
    onClearReadMark: () -> Unit,
    onAddToGroup: () -> Unit,
    onRemove: () -> Unit,
    onBatchTags: () -> Unit = {},
    onBatchRating: () -> Unit = {},
    onBatchClearProgress: () -> Unit = {},
    onBatchNote: () -> Unit = {},
    // 第387批：全选互斥钮（多选激活且可见非空时显）与可见计数，口径与保险箱目录同源
    showSelectAll: Boolean = false,
    allSelected: Boolean = false,
    onSelectAllToggle: () -> Unit = {},
    // 第581批：当前可见项数（读屏报全选范围，默认 0 不破既有调用）
    visibleCount581: Int = 0
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        // 第327批：批量条按钮多于一屏时可横向滚动，避免窄屏/大字号下按钮被挤出或与已选计数重叠裁切。
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp)) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "退出多选") }
            // 第387批：已选计数走纯逻辑文案加单行省略（横滑条内长计数不挤出首钮，与操作钮同口径）
            Text(TransientSelection.batchBarCountText387(count), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (showSelectAll) {
                // 第581批：全选钮读屏带可见范围（钮面文案不变）
                TextButton(onClick = onSelectAllToggle, modifier = Modifier.semantics { stateDescription = TransientSelection.selectAllStateDescription581(allSelected, visibleCount581) }) { Text(TransientSelection.selectAllLabel(allSelected), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            TextButton(onClick = onFavorite) { Text("收藏", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            TextButton(onClick = onUnfavorite) { Text("取消收藏", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Box {
                // 第581批：已读下拉钮读屏报下拉入口与展开态（钮面已读加箭头不变）
                TextButton(onClick = { menuOpen = true }, modifier = Modifier.semantics { contentDescription = TransientSelection.readMenuButtonLabel581(menuOpen) }) {
                    Text("已读", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("标记已读完", maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { menuOpen = false; onMarkRead() })
                    DropdownMenuItem(text = { Text("标记未读", maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { menuOpen = false; onMarkUnread() })
                    DropdownMenuItem(text = { Text("清除手动标记", maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { menuOpen = false; onClearReadMark() })
                }
            }
            TextButton(onClick = onAddToGroup) { Text("加入分组", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            TextButton(onClick = onBatchTags) { Text("标签", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            TextButton(onClick = onBatchRating) { Text("评分", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            TextButton(onClick = onBatchClearProgress) { Text("清进度", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            TextButton(onClick = onBatchNote) { Text("备注", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            TextButton(onClick = onRemove) { Text("移出", color = MaterialTheme.colorScheme.error, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** 自定义封面对话框：从系统相册/文件选一张图，压缩后落盘（保险箱条目加密）。 */
@Composable
private fun CustomCoverDialog(item: MediaItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var errorText by remember { mutableStateOf<String?>(null) }
    // 第570批：选图处理忙态——读取/解码/压缩中两钮禁用防连点重复起选图器与中途关窗（纯逻辑同源，文案见下方按钮）
    var coverBusy570 by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coverBusy570 = true
        scope.launch(Dispatchers.IO) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw me.zhanghai.android.files.ui.media.CoverCacheKeys570Unreadable()
                // Batch113: bounds-first sampled decode for custom cover (was full-size decode of arbitrary picked image)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw me.zhanghai.android.files.ui.media.CoverCacheKeys570NotImage()
                val sample = ImageDecodeRules.sampleSize(bounds.outWidth, bounds.outHeight, ImageDecodeRules.MAX_THUMB_EDGE_PX)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: throw me.zhanghai.android.files.ui.media.CoverCacheKeys570NotImage()
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                val ok = MediaLibrary.setCustomCover(item.key, baos.toByteArray())
                withContext(Dispatchers.Main) {
                    coverBusy570 = false
                    if (ok) { MediaThumbnails.invalidate(item.key, item.type); onDismiss() } else errorText = CoverCacheKeys.customCoverPickFailure570(item.title, "save")
                }
            } catch (e: Exception) {
                // 第570批：三类失败分流短句（读不到/非图片各回固定句不带异常全串；其余落盘类回带短名固定句，同 445 短名口径）
                withContext(Dispatchers.Main) {
                    coverBusy570 = false
                    errorText = when (e) {
                        is me.zhanghai.android.files.ui.media.CoverCacheKeys570Unreadable -> CoverCacheKeys.customCoverPickFailure570(item.title, "unreadable")
                        is me.zhanghai.android.files.ui.media.CoverCacheKeys570NotImage -> CoverCacheKeys.customCoverPickFailure570(item.title, "notImage")
                        else -> CoverCacheKeys.customCoverPickFailure570(item.title, "save")
                    }
                }
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义封面") },
        text = {
            Column {
                Text(item.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Text(if (item.key.startsWith("v:")) "所选图片会加密后保存在保险箱媒体库中，不会明文暴露。" else "所选图片会压缩后作为该条目的封面。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // 第570批：失败行补读屏完整句（可见行仍短句，读屏不截断条目名尾段；忙态时失败行不在屏不另报）
                errorText?.let { Spacer(Modifier.height(6.dp)); Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { contentDescription = it }) }
            }
        },
        // 第570批：忙时两钮同禁用（选择图片防连点、取消防中途关窗丢协程回写面），忙态文案改「正在处理…」明示在途
        confirmButton = { TextButton(enabled = !CoverCacheKeys.customCoverBusy570(coverBusy570), onClick = { launcher.launch("image/*") }) { Text(if (coverBusy570) "正在处理…" else "选择图片") } },
        dismissButton = { TextButton(enabled = !CoverCacheKeys.customCoverBusy570(coverBusy570), onClick = onDismiss) { Text("取消") } }
    )
}

/** 标签编辑对话框：逗号分隔输入，保存时规范化。 */
@Composable
private fun TagEditDialog(item: MediaItem, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(item.tags.joinToString(",")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑标签") },
        text = {
            Column {
                Text(item.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("标签（逗号分隔）") }, singleLine = false, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text("最多 8 个，单标签 ≤24 字符；留空则清空。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = text.split(",", "，", "、", " ").filter { it.isNotBlank() }
                MediaLibrary.setTags(listOf(item.key), parsed)
                onDismiss()
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 批量标签对话框：输入标签后对已选条目批量添加（并集）或移除（差集）；规范化复用 BatchTags。 */
@Composable
private fun BatchTagsDialog(keys: Set<String>, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    var text by remember(keys) { mutableStateOf("") }
    val existingTags377 = remember(keys) { BatchTags.normalizeAll(LIB_TYPES.flatMap { (tp, _) -> MediaLibrary.libraryItems(tp, if (keys.any { it.startsWith("v:") }) MediaLibrary.SCOPE_VAULT else MediaLibrary.SCOPE_LOCAL) }.filter { it.key in keys }.flatMap { it.tags }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量标签（已选 ${keys.size} 项）") },
        text = {
            Column {
                if (existingTags377.isEmpty()) Text("已选条目暂无标签。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) else Text("已有标签：" + VaultTags.commonTagsText341(existingTags377), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = BatchTags.existingTagsContentDescription564(existingTags377) })
                Spacer(Modifier.height(8.dp))
                // 第564批：批量标签输入钳长（同保险箱377口径），防超长粘贴撑高多行输入框挤压弹窗按钮
                OutlinedTextField(value = text, onValueChange = { text = BatchTags.clampTagInput564(it) }, label = { Text("标签（逗号分隔）") }, singleLine = false, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text("最多 8 个，单标签 ≤24 字符；添加为与现有标签合并，移除为删去所列标签。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        // 第564批：添加/移除两钮按解析后非空才可点（同保险箱 canSaveBatch377 无动作禁用口径，双钮共用同一输入故一门同值）
        confirmButton = {
            TextButton(enabled = BatchTags.canBatchTagEdit564(BatchTags.parseInput(text).size), onClick = {
                val changed = MediaLibrary.addTagsToItems(keys, BatchTags.parseInput(text))
                val ctx = context
                android.widget.Toast.makeText(ctx, BatchEditReport.line("标签", keys.size, changed, keys.size - changed), android.widget.Toast.LENGTH_SHORT).show()
                onSaved()
            }) { Text("添加标签") }
        },
        dismissButton = {
            Row {
                TextButton(enabled = BatchTags.canBatchTagEdit564(BatchTags.parseInput(text).size), onClick = {
                    val changed = MediaLibrary.removeTagsFromItems(keys, BatchTags.parseInput(text))
                    val ctx = context
                    android.widget.Toast.makeText(ctx, BatchEditReport.line("标签", keys.size, changed, keys.size - changed), android.widget.Toast.LENGTH_SHORT).show()
                    onSaved()
                }) { Text("移除标签") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

/** 批量评分对话框：选 0~5 星（0=清除评分），对已选条目统一设置，单批一次落盘（MediaLibrary.setRatingForKeys）。 */
@Composable
private fun BatchRatingDialog(keys: Set<String>, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    var current by remember(keys) { mutableStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量评分（已选 ${keys.size} 项）") },
        text = {
            Column {
                Row {
                    for (n in 1..5) {
                        IconButton(onClick = { current = n }, modifier = Modifier.semantics { selected = n == current }) { Icon(if (n <= current) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = A11yLabels.ratingStarLabel(n, current), tint = MaterialTheme.colorScheme.primary) }
                    }
                }
                Text(BatchRating.label(current), style = MaterialTheme.typography.labelMedium)
            }
        },
        confirmButton = { TextButton(onClick = { val changed = MediaLibrary.setRatingForKeys(keys, current); val ctx = context; android.widget.Toast.makeText(ctx, BatchEditReport.line("评分", keys.size, changed, keys.size - changed), android.widget.Toast.LENGTH_SHORT).show(); onSaved() }) { Text("保存") } }, dismissButton = {
            Row { TextButton(onClick = { val changed = MediaLibrary.setRatingForKeys(keys, 0); val ctx = context; android.widget.Toast.makeText(ctx, BatchEditReport.line("评分", keys.size, changed, keys.size - changed), android.widget.Toast.LENGTH_SHORT).show(); onSaved() }) { Text("清除评分") }; TextButton(onClick = onDismiss) { Text("取消") } }
        }
    )
}

/** 批量备注对话框：输入统一备注（留空=清除），仅作用于本地条目，保险箱条目跳过（备注密文口径见 BatchNote）。 */
@Composable
private fun BatchNoteDialog(keys: Set<String>, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    var text by remember(keys) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量备注（已选 ${keys.size} 项）") },
        text = {
            Column {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("统一备注（留空清除）") }, singleLine = false, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text("至多 200 字；仅对本地条目生效，保险箱条目跳过。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val changed = MediaLibrary.setNoteForKeys(keys, text)
                val ctx = context
                android.widget.Toast.makeText(ctx, BatchEditReport.line("备注", keys.size, changed, keys.size - changed), android.widget.Toast.LENGTH_SHORT).show()
                onSaved()
            }) { Text("保存") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    val changed = MediaLibrary.setNoteForKeys(keys, "")
                    val ctx = context
                    android.widget.Toast.makeText(ctx, BatchEditReport.line("备注", keys.size, changed, keys.size - changed), android.widget.Toast.LENGTH_SHORT).show()
                    onSaved()
                }) { Text("清除备注") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

/** 批量加入分组对话框：勾选分组（多选），保存后批量加入（不移除原有分组）。 */
@Composable
private fun BatchGroupPickerDialog(
    type: String,
    scope: String,
    keys: Set<String>,
    onDismiss: () -> Unit,
    onSaved: (Int) -> Unit
) {
    val version by MediaLibrary.version.collectAsStateWithLifecycle()
    var checked by remember { mutableStateOf<Set<String>>(emptySet()) }
    val groups = remember(version, type, scope) { MediaLibrary.groups(type, scope) }
    AlertDialog(
        onDismissRequest = onDismiss,
        // 第193批：保险箱作用域的批量分组弹窗补防截屏，本地作用域不补
        properties = DialogProperties(securePolicy = if (SecureDialogRules.shouldSecureScopedDialog(scope)) SecureFlagPolicy.SecureOn else SecureFlagPolicy.SecureOff),
        title = { Text("批量加入分组（已选 ${keys.size} 项）") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (groups.isEmpty()) {
                    Text("还没有分组，请先在媒体库新建分组。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    groups.forEach { g ->
                        val isChecked = g.id in checked
                        Row(modifier = Modifier.fillMaxWidth().clickable { checked = if (isChecked) checked - g.id else checked + g.id }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isChecked, onCheckedChange = { checked = if (isChecked) checked - g.id else checked + g.id })
                            Spacer(Modifier.width(4.dp))
                            Text(DialogText.ellipsizeOneLine(g.name), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            // 第408批：批量选择行同口径已选标记加条目数（与单条选择器分工一致不双报）
                            val state408 = DialogText.groupRowState408(isChecked)
                            if (state408.isNotEmpty()) {
                                Text(state408, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(DialogText.groupRowCount408(MediaLibrary.groupItems(g.id).size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = checked.isNotEmpty(), onClick = {
                var total = 0
                for (gid in checked) total += MediaLibrary.addToGroup(gid, keys)
                onSaved(total)
                onDismiss()
            }) { Text("加入") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}


private fun filterLabel(f: MediaStateFilter): String = when (f) {
    MediaStateFilter.ALL -> "全部"
    MediaStateFilter.UNREAD -> "未开始"
    MediaStateFilter.READING -> "进行中"
    MediaStateFilter.FINISHED -> "已读完"
    MediaStateFilter.FAVORITES -> "收藏"
}

private fun sortLabel(o: MediaSortOrder): String = when (o) {
    MediaSortOrder.ADDED_DESC -> "最近加入"
    MediaSortOrder.TITLE_ASC -> "标题"
    MediaSortOrder.PROGRESS_RECENT -> "最近进度"
    MediaSortOrder.PROGRESS_PERCENT -> "进度%"
    MediaSortOrder.RATING_DESC -> "评分高到低"
    MediaSortOrder.SIZE_DESC -> "大小（大到小）"
}

/** 「继续观看/阅读」卡片：封面 + 标题 + 进度条 + 摘要 + 菜单（收藏/标记已读完/移除记录）。 */
@Composable
private fun ContinueCard(
    entry: MediaEntry,
    coverCornerDp: androidx.compose.ui.unit.Dp = CoverCorner.dpOf(CoverCorner.DEFAULT_INDEX).dp,
    titleLines: Int = GridTitleLines.DEFAULT_LINES,
    titleFontSizeIndex: Int = GridTitleFontSize.DEFAULT_INDEX,
    subtitleFontSizeIndex: Int = SubtitleFontSize.DEFAULT_INDEX,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMarkRead: () -> Unit,
    onRemoveRecord: () -> Unit = {}
) {
    var menuOpen by remember { mutableStateOf(false) }
    val item = entry.item
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        CoverWithBadge(
            key = item.key,
            type = item.type,
            title = item.title,
            vault = item.key.startsWith("v:"),
            coverCornerDp = coverCornerDp,
            modifier = Modifier.fillMaxWidth().aspectRatio(0.7f)
        )
        Spacer(Modifier.height(6.dp))
        CardTitle(item.title, titleLines, titleFontSizeIndex)
        RatingStars(item.rating, subtitleFontSizeIndex)
        // 第371批：继续卡底部已以同源进度摘要报告时百分比文案收口（进度条保留），避免同卡双报同值
        val continueHasPct371 = percentOf(entry.progress) != null
        val continueHasSummary371 = !CardInfoDedup.visibleProgressSummary(entry.progress?.let { progressSummary(it) }, continueHasPct371).isNullOrBlank()
        // 第393批：手动已读完传进度行底行同口径
        val readFinishedContinue393 = entry.readState == MediaReadState.FINISHED
        ProgressLine(entry.progress, subtitleFontSizeIndex, showPercentText = CardInfoDedup.continuePercentText371(percentOf(entry.progress) ?: 0, continueHasSummary371).isNotEmpty(), readFinished = readFinishedContinue393)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 第 106 批：与主卡片同口径——无收藏/进度/累计时不渲染底部行（原无条件 Text + "未开始" 占位每卡多空一行）
            val rawContinueSummary = CardInfoDedup.visibleProgressSummary(entry.progress?.let { progressSummary(it) }, percentOf(entry.progress) != null)
            val continueBottomSummary = CardInfoDedup.finishedProgressSummary(rawContinueSummary, percentOf(entry.progress) != null && CardInfoDedup.isFinished(percentOf(entry.progress) ?: 0))
            // 第393批：手动已读完补段后底部行在无百分比文案时也需渲染（百分比已报时不补且不强渲染空行）
            val continueBottomText393 = CardInfoDedup.bottomLineWithRead393(item.favorite, readFinishedContinue393, CardInfoDedup.continuePercentText371(percentOf(entry.progress) ?: 0, continueHasSummary371).isNotEmpty(), continueBottomSummary, item.spentMs) { MediaLibraryQuery.formatSpent(it) }
            if (continueBottomText393.isNotEmpty()) {
                Text(
                    continueBottomText393,
                    fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = A11yLabels.itemMoreLabel(item.title), modifier = Modifier.size(24.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(if (item.favorite) "取消收藏" else "收藏") },
                        leadingIcon = { Icon(if (item.favorite) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = null) },
                        onClick = { menuOpen = false; onToggleFavorite() }
                    )
                    DropdownMenuItem(
                        text = { Text("标记已读完") },
                        onClick = { menuOpen = false; onMarkRead() }
                    )
                    DropdownMenuItem(
                        text = { Text("移除记录", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; onRemoveRecord() }
                    )
                }
            }
        }
    }
}

private fun progressSummary(progress: MediaProgress): String =
    ProgressSummaryText.summary(progress.type, progress.value, progress.total)

// Batch113: shared formatter instance (was allocated per call site each recomposition)
private val mediaRowTimeFormatter = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)

// 第197批：未知时间（<=0 或超 9999 年）返空串，调用方拼接时省略该段，避免显示 1970 年误导文案
private fun formatTime(time: Long): String =
    if (DateBoundRules.shouldShowTime(time)) mediaRowTimeFormatter.format(Date(time)) else ""

private fun libraryTypeLabel(type: String): String = when (type) {
    MediaLibrary.TYPE_NOVEL -> "小说"
    MediaLibrary.TYPE_MANGA -> "漫画"
    MediaLibrary.TYPE_VIDEO -> "视频"
    MediaLibrary.TYPE_PDF -> "PDF"
    else -> type
}


/** 缓存管理对话框（第 54 批）：后台统计 cacheDir 各分类占用，可单类或全部清理；只清缓存，不碰保险箱加密数据/媒体库/进度。 */
@Composable
private fun AppCacheDialog(onDismiss: () -> Unit, onNotify: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stats by remember { mutableStateOf<List<CacheUsage.Stat>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmCategory by remember { mutableStateOf<CacheUsage.Category?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        busy = true
        stats = withContext(Dispatchers.IO) { AppCacheManager.scan(context.applicationContext) }
        busy = false
    }
    fun doClear(cat: CacheUsage.Category?) {
        scope.launch {
            busy = true
            val res = withContext(Dispatchers.IO) { AppCacheManager.clear(context.applicationContext, cat) }
            stats = withContext(Dispatchers.IO) { AppCacheManager.scan(context.applicationContext) }
            busy = false
            confirmCategory = null
            confirmAll = false
            onNotify("已清理 " + res.deletedDirs + " 项" + (if (res.failedDirs > 0) "，失败 " + res.failedDirs + " 项" else "") + "，约释放 " + CacheUsage.format(res.freedApproxBytes))
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("缓存管理") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                // 第399批：统计中与清理中状态同列承载（清理中不再静默，回空串时不显行避免与合计行双显）
                val cacheStatusLine399 = CacheUsage.statusLine399(busy, stats != null)
                if (cacheStatusLine399.isNotEmpty()) {
                    Text(cacheStatusLine399)
                }
                if (stats == null) {
                } else {
                    val list = stats.orEmpty()
                    Text(CacheUsage.totalLine399(list), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("仅清理应用缓存，不影响保险箱加密数据、媒体库、阅读进度与设置。正在阅读的漫画缓存被清后，下次打开会重新解包。", style = MaterialTheme.typography.bodySmall)
                    list.forEach { st ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.category.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(CacheUsage.format(st.bytes) + " · " + st.fileCount + " 个文件", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(enabled = !busy && st.bytes > 0, onClick = { confirmCategory = st.category }) { Text("清理") }
                        }
                    }
                    TextButton(enabled = CacheUsage.allClearEnabled399(busy, list), onClick = { confirmAll = true }) { Text("全部清理", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("关闭") } },
        dismissButton = {}
    )
    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text("全部清理缓存？") },
            text = { Text("将清理全部三类应用缓存（合计 " + CacheUsage.format(CacheUsage.totalBytes(stats.orEmpty())) + "）。不会删除保险箱加密数据、媒体库条目、阅读进度与偏好设置。") },
            confirmButton = { TextButton(onClick = { doClear(null) }) { Text("清理", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("取消") } }
        )
    }
    confirmCategory?.let { cat ->
        AlertDialog(
            onDismissRequest = { confirmCategory = null },
            title = { Text("清理「" + cat.label + "」？") },
            text = { Text("将删除该分类下的全部缓存文件（" + CacheUsage.format(stats.orEmpty().firstOrNull { it.category == cat }?.bytes ?: 0L) + "），不影响保险箱与媒体库数据。") },
            confirmButton = { TextButton(onClick = { doClear(cat) }) { Text("清理", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmCategory = null }) { Text("取消") } }
        )
    }
}

/** 重复检测对话框（第 55 批）：当前 scope+type 内按规范化标题分组，单选保留一条，其余确认后完整移除媒体库记录（不删源文件/保险箱节点）。 */
@Composable
private fun DuplicateEntriesDialog(type: String, scope: String, onDismiss: () -> Unit, onNotify: (String) -> Unit) {
    val items = remember(type, scope) { MediaLibrary.libraryItems(type, scope) }
    val progressesByKey = remember(type, scope) { MediaLibrary.progresses(type, scope).associateBy { it.key } }
    val groups = remember(items, progressesByKey) {
        DuplicateDetection.findDuplicates(items.map { item ->
            DuplicateDetection.EntryView(
                key = item.key,
                title = item.title,
                scope = scope,
                type = item.type,
                hasProgress = progressesByKey.containsKey(item.key),
                favorite = item.favorite,
                rating = item.rating,
                tagCount = item.tags.size,
                lastOpenedAt = item.lastOpenedAt
            )
        })
    }
    var keepByGroupId by remember(groups) { mutableStateOf(groups.associate { it.groupId to it.suggestedKeepKey }) }
    val removable = DuplicateDetection.removableKeys(groups, keepByGroupId)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重复检测") },
        text = {
            if (groups.isEmpty()) {
                Text(DuplicateDetection.emptyText())
            } else {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    groups.forEach { group ->
                        Text(
                            group.entries.firstOrNull()?.title ?: group.normalizedTitle,
                            modifier = Modifier.padding(top = 10.dp),
                            fontWeight = FontWeight.Bold
                        )
                        group.entries.forEach { entry ->
                            val progress = progressesByKey[entry.key]
                            val summary = buildString {
                                append(if (entry.key.startsWith("v:")) "保险箱" else "本地")
                                append(" · ")
                                append(if (progress != null) progressSummary(progress) else "无进度")
                                if (entry.favorite) append(" · 已收藏")
                                if (entry.rating > 0) append(" · 评分 " + entry.rating)
                                if (entry.tagCount > 0) append(" · " + entry.tagCount + " 个标签")
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { keepByGroupId = keepByGroupId + (group.groupId to entry.key) }
                            ) {
                                RadioButton(selected = keepByGroupId[group.groupId] == entry.key, onClick = { keepByGroupId = keepByGroupId + (group.groupId to entry.key) })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(summary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (entry.key == group.suggestedKeepKey) Text("建议保留", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text(DuplicateDetection.confirmText(removable.size), modifier = Modifier.padding(top = 12.dp))
                }
            }
        },
        confirmButton = {
            if (groups.isEmpty()) {
                TextButton(onClick = onDismiss) { Text("关闭") }
            } else {
                TextButton(
                    enabled = removable.isNotEmpty(),
                    onClick = {
                        val removed = MediaLibrary.removeEntriesCompletely(removable)
                        onDismiss()
                        onNotify("已移除 " + removed + " 条重复记录")
                    }
                ) { Text("移除重复记录", color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = { if (groups.isNotEmpty()) TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
