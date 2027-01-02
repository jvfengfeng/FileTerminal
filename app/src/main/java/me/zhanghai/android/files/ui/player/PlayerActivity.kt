/*
 * 内置视频播放器（Media3 ExoPlayer）：可播放本地视频与保险箱内的加密视频（VaultDataSource），
 * 支持手势（横滑进度 / 左半屏亮度 / 右半屏音量 / 双击暂停）、倍速、画面比例、续播记忆、同目录连播。
 */

package me.zhanghai.android.files.ui.player

import androidx.compose.ui.text.style.TextAlign
import me.zhanghai.android.files.vault.VaultDataSourceFactory
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.core.content.ContentNode
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import me.zhanghai.android.files.ui.reader.ReaderPageLine
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import me.zhanghai.android.files.library.A11yLabels
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import android.content.ContentValues
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.AudioManager
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import me.zhanghai.android.files.library.ErrorMessageRules
import me.zhanghai.android.files.reader.ReaderBounds
import me.zhanghai.android.files.library.VideoBookmark
import me.zhanghai.android.files.library.VideoBookmarks
import me.zhanghai.android.files.library.VideoBookmarkExport
import me.zhanghai.android.files.library.VideoBookmarkNote
import me.zhanghai.android.files.core.ui.AppTheme
import java.io.File
import java.util.Locale

class PlayerActivity : AppActivity() {
    companion object {
        private const val EXTRA_VAULT = "player_vault"
        private const val EXTRA_URIS = "player_uris"
        private const val EXTRA_NAMES = "player_names"
        private const val EXTRA_INDEX = "player_index"

        /** 保险箱内播放：nodes 为同级可播放条目，startIndex 为起始位置。 */
        fun createVaultIntent(context: Context, nodes: List<ContentNode>, startIndex: Int): Intent =
            Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_VAULT, true)
                putStringArrayListExtra(EXTRA_URIS, ArrayList(nodes.map { it.id }))
                putStringArrayListExtra(EXTRA_NAMES, ArrayList(nodes.map { it.name }))
                putExtra(EXTRA_INDEX, startIndex)
            }

        /** 本地文件播放：paths 为绝对路径列表。 */
        fun createLocalIntent(
            context: Context,
            paths: List<String>,
            names: List<String>,
            startIndex: Int
        ): Intent = Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_VAULT, false)
            putStringArrayListExtra(EXTRA_URIS, ArrayList(paths))
            putStringArrayListExtra(EXTRA_NAMES, ArrayList(names))
            putExtra(EXTRA_INDEX, startIndex)
        }
    }

    private var isVault = false

    /** PiP 状态镜像给 Compose：进入 PiP 隐藏控制条/顶栏，退出恢复（播放与进度逻辑不受影响）。 */
    internal var pipState = mutableStateOf(false)
    /** Activity 侧可读的播放器引用（由 PlayerRoot 注册），供 onUserLeaveHint / 小窗按钮判断正在播放与视频尺寸。 */
    internal var pipPlayer: ExoPlayer? = null

    /** 设备是否支持 PiP（API 26+ 且系统功能在）：低版本直接 false，不崩。 */
    internal fun deviceSupportsPip(): Boolean =
        Build.VERSION.SDK_INT >= PictureInPictureSupport.MIN_API_PIP &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    /** 尝试进入小窗：API 26+ 守卫 + 正在播放 + 宽高比钳制；尺寸拿不到时 clampRatio 回退 16:9。 */
    internal fun enterPipIfPlaying(): Boolean {
        if (Build.VERSION.SDK_INT < PictureInPictureSupport.MIN_API_PIP) return false
        val p = pipPlayer ?: return false
        if (!PictureInPictureSupport.canEnterPip(Build.VERSION.SDK_INT, deviceSupportsPip(), true)) return false
        val vs = p.videoSize
        val (w, h) = PictureInPictureSupport.clampRatio(vs.width, vs.height)
        return try {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder().setAspectRatio(Rational(w, h)).build()
            )
        } catch (e: Exception) {
            false
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // 播放中按 Home / 切后台时自动小窗；保险箱视频同样：进入 PiP 不走 onStop，
        // vaultUiCount 不递减、自动上锁不触发（见 docs/build.md 1.8.49 核查结论）。
        // 第413批：自动进小窗加有视频轨门控（纯音频条目 videoSize 为 0 时不进，避免黑窗小窗与底栏小窗钮同框误导）；判定走 PictureInPictureSupport 纯逻辑
        val leavePlayer = pipPlayer
        val leaveHasVideo = leavePlayer != null && leavePlayer.videoSize.width > 0 && leavePlayer.videoSize.height > 0
        if (leavePlayer?.isPlaying == true && PictureInPictureSupport.shouldAutoEnterPipOnLeave413(true, leaveHasVideo, isVault)) enterPipIfPlaying()
    }

    @Suppress("DEPRECATION")
    override fun onPictureInPictureModeChanged(isInPip: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPip, newConfig)
        pipState.value = isInPip
        // 第177批：退出画中画后立即存一次进度（小窗关闭走 onStop 时本就有 ON_STOP 保存，此处补到退出瞬间，
        // 避免小窗展开回全屏的间隙被杀进程丢掉小窗期间的播放位置）；纯进度写入，不改变播放态。
        if (!isInPip) {
            pipPlayer?.let { p ->
                val item = p.currentMediaItem
                val dur = p.duration.takeIf { it > 0L && it != androidx.media3.common.C.TIME_UNSET } ?: 0L
                val pos = p.currentPosition.coerceAtLeast(0L)
                val key = item?.mediaId
                if (key != null && pos > 1000L && p.playbackState != androidx.media3.common.Player.STATE_ENDED && (dur <= 0L || pos < dur - 1000L)) {
                    runCatching {
                        val prefs = applicationContext.getSharedPreferences("player_progress", android.content.Context.MODE_PRIVATE)
                        prefs.edit().putLong(key, pos).apply()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isVault = intent.getBooleanExtra(EXTRA_VAULT, false)
        if (isVault) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val uris = intent.getStringArrayListExtra(EXTRA_URIS) ?: arrayListOf()
        val names = intent.getStringArrayListExtra(EXTRA_NAMES) ?: arrayListOf()
        val index = intent.getIntExtra(EXTRA_INDEX, 0)
        if (uris.isEmpty()) {
            finish()
            return
        }
        setContent {
            AppTheme {
                PlayerRoot(
                    isVault = isVault,
                    ids = uris,
                    names = names,
                    startIndex = index.coerceIn(0, uris.size - 1),
                    onExit = { finish() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (isVault) {
            ContentStores.vault?.onVaultUiStarted()
        }
    }

    override fun onStop() {
        super.onStop()
        if (isVault) {
            ContentStores.vault?.onVaultUiStopped()
        }
    }
}

/** 续播进度存储（SharedPreferences）。 */
private class PlayerProgress(context: Context) {
    val prefs = context.applicationContext
        .getSharedPreferences("player_progress", Context.MODE_PRIVATE)

    fun get(key: String): Long = prefs.getLong(key, 0L)

    fun put(key: String, positionMs: Long) {
        prefs.edit().putLong(key, positionMs).apply()
    }
}

private val SPEEDS = PlaybackSpeed.SPEEDS

@UnstableApi
@Composable
private fun PlayerRoot(
    isVault: Boolean,
    ids: List<String>,
    names: List<String>,
    startIndex: Int,
    onExit: () -> Unit
) {
    val activity = LocalContext.current as Activity
    val unlocked by ContentStores.vaultOrThrow.unlocked.collectAsStateWithLifecycle()
    // 第558批：本会话曾解锁标记（同 VaultActivity everUnlocked420 口径）——播放器冷启动即锁定（从未解锁）不得误报自动上锁
    var everUnlocked558 by remember { mutableStateOf(false) }
    LaunchedEffect(unlocked) { if (unlocked) everUnlocked558 = true }
    if (isVault && !unlocked) {
        // 第558批：锁定 Toast 取真实三参——曾解锁回自动上锁句、从未解锁回已上锁句，不再硬编码恒报自动上锁误报
        val lockedToast558 = me.zhanghai.android.files.vault.PasscodeInputRules.playerLockedToast558(true, everUnlocked558, true)
        LaunchedEffect(Unit) { if (lockedToast558.isNotEmpty()) { android.widget.Toast.makeText(activity, lockedToast558, android.widget.Toast.LENGTH_SHORT).show() }; onExit() }
        return
    }

    val progressStore = remember { PlayerProgress(activity) }
    fun keyOf(id: String): String = (if (isVault) "v:" else "f:") + id

    // 第133批：初始队列去重（同批传入重复 id 按首出现去重，索引随之映射），杜绝同集重复入队/切集死循环
    val dedupIds = VideoQueue.dedup(ids)
    val dedupNames = dedupIds.map { id -> names.getOrElse(ids.indexOf(id)) { id.substringAfterLast('/') } }
    val dedupStart = VideoQueue.restoredStart(ids, startIndex).coerceAtLeast(0)
    // 连播队列（第 57 批）：会话内存可编辑队列，初始为传入列表；须在 buildMediaItems 之前声明以便按新队列重建播放列表
    var queueIds by remember { mutableStateOf<List<String>>(dedupIds) }
    var queueNames by remember { mutableStateOf<List<String>>(dedupNames) }
    var showQueue by remember { mutableStateOf(false) }
    var pendingQueueSync by remember { mutableStateOf(false) }
    // 本地视频：只在同目录文件名层面逐集匹配外挂字幕（.srt/.vtt），不读取正文；保险箱视频不扫描明文字幕。
    // player 在 remember 中以初始 mediaItems 构建，故扫描须在构建 mediaItems 前同步完成（同目录 list 很快）；
    // 发现候选时弹提示，用户确认后以候选字幕重新 setMediaItems（保留当前索引/位置）。
    val subtitleByVideo: Map<String, List<String>> = remember(ids, isVault) {
        if (isVault) emptyMap() else ids.associateWith { id ->
            val parent = File(id).parentFile
            val siblings = parent?.list()?.toList().orEmpty()
            VideoSubtitles.candidatesFor(id, siblings, isVault = false)
                .map { subName -> (parent?.absolutePath ?: "") + "/" + subName }
        }.filterValues { it.isNotEmpty() }
    }
    var subtitlePromptVideo by remember { mutableStateOf<String?>(null) }
    var subtitlePromptedVideos by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 本地外挂字幕 shifted 副本缓存（第 63 批）：按「原字幕路径|延迟ms」键缓存文件内容，供延迟调整后免重复生成；仅本地文件，不触保险箱明文
    val shiftedSubtitleCache = remember { mutableMapOf<String, String>() }
    fun shiftedSubtitleUri(subPath: String, offsetMs: Int): Uri? {
        // 第 170 批：延迟为 0 时也先判编码——非 UTF-8（GBK）字幕写 UTF-8 副本再交给 Media3，避免原文件直读乱码；UTF-8 原件直用原文件。
        if (offsetMs == 0) {
            val probe = try { SubtitleTextCodec.decode(File(subPath).readBytes()) } catch (e: Exception) { null }
            if (probe == null || !SubtitleTextCodec.needsUtf8Copy(probe)) return Uri.fromFile(File(subPath))
            val cacheFile0 = File(activity.cacheDir, "subshift0_" + (subPath.hashCode().toString(16)) + if (subPath.endsWith(".vtt", ignoreCase = true)) ".vtt" else ".srt")
            return try { cacheFile0.writeText(probe.text, Charsets.UTF_8); Uri.fromFile(cacheFile0) } catch (e: Exception) { Uri.fromFile(File(subPath)) }
        }
        val isVtt = subPath.endsWith(".vtt", ignoreCase = true)
        val ext = if (isVtt) ".vtt" else ".srt"
        val cacheFile = File(activity.cacheDir, "subshift_" + (subPath.hashCode().toString(16)) + ext)
        val cacheKey = subPath + "|" + offsetMs
        try {
            val shifted = shiftedSubtitleCache.getOrPut(cacheKey) {
                // 第 170 批：外挂字幕经统一解码器（BOM→严格 UTF-8→GBK→Latin-1）再偏移写 UTF-8 副本；
                // 第 119 批严格 UTF-8 口径对 GBK 字幕失败回退原文件后 Media3 按 UTF-8 解码乱码，现统一恢复口径修复。
                val originalBytes = File(subPath).readBytes()
                val original = SubtitleTextCodec.decode(originalBytes).text
                SubtitleTimeShift.shift(original, isVtt, offsetMs)
            }
            cacheFile.writeText(shifted, Charsets.UTF_8)
            return Uri.fromFile(cacheFile)
        } catch (e: Exception) {
            return Uri.fromFile(File(subPath))
        }
    }
    fun currentSubtitleLanguagePreference(): String = java.util.Locale.getDefault().language.orEmpty()
    fun subtitleDelayFor(id: String): Int = SubtitleDelay.restore(progressStore.prefs.contains(SubtitleDelay.prefKey(keyOf(id))), progressStore.prefs.getLong(SubtitleDelay.prefKey(keyOf(id)), 0L))
    fun buildMediaItems(withSubtitlesFor: String?): List<MediaItem> = queueIds.map { id ->
        val uri = if (isVault) Uri.parse("vault://$id") else Uri.fromFile(File(id))
        val builder = MediaItem.Builder().setUri(uri).setMediaId(keyOf(id))
        if (!isVault && id == withSubtitlesFor) {
            // Media3 1.3.1 的 MediaItem.Builder 无 addSubtitleConfiguration，字幕配置经 setSubtitleConfigurations(List) 一次设置
            val orderedSubs = VideoSubtitles.orderedCandidates(id, subtitleByVideo[id].orEmpty().map { it.substringAfterLast('/') }, false, currentSubtitleLanguagePreference())
            val defaultSubPath = orderedSubs.firstOrNull()?.let { name -> subtitleByVideo[id].orEmpty().firstOrNull { it.substringAfterLast('/') == name } }
            // 第497批：.lrc 同名歌词只供歌词搜索解析（loadExternalSubtitleCues 另路读取），不进 Media3 字幕轨配置。
            val subtitleConfigs = subtitleByVideo[id].orEmpty().filter { subPath497 ->
                !subPath497.lowercase(java.util.Locale.ROOT).endsWith(".lrc")
            }.map { subPath ->
                val subName = subPath.substringAfterLast('/')
                val lang = VideoSubtitles.languageOf(id, subName)
                val mime = VideoSubtitles.mimeTypeFor(subName) ?: MimeTypes.TEXT_VTT
                val delayMs = subtitleDelayFor(id)
                MediaItem.SubtitleConfiguration.Builder(shiftedSubtitleUri(subPath, delayMs) ?: Uri.fromFile(File(subPath)))
                    .setMimeType(mime)
                    .setLabel(subName)
                    .setLanguage(lang.ifEmpty { null })
                    .setSelectionFlags(if (subPath == defaultSubPath) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }
            if (subtitleConfigs.isNotEmpty()) builder.setSubtitleConfigurations(subtitleConfigs)
        }
        builder.build()
    }
    val mediaItems = remember(queueIds) { buildMediaItems(null) }

    // 续播选择：保存位置与目标总时长在“继续播放/从头播放”弹窗出现前均为已知值（见下方 STATE_READY 监听），
    // 判定口径见 ResumePrompt（位置 <=1s 或距结尾 <1s 或总长未知均不提示）；本地与保险箱视频共用同一逻辑
    var resumePromptPosition by remember { mutableStateOf<Long?>(null) }
    var resumePromptShownFor by remember { mutableStateOf<String?>(null) }
    val player = remember {
        val dataSourceFactory: DataSource.Factory =
            if (isVault) VaultDataSourceFactory() else DefaultDataSource.Factory(activity)
        ExoPlayer.Builder(activity)
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(15000, 30000, 1500, 1500).build())
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true
            )
            .build().apply {
                // 第 152 批（CI #267 改用 media3.common.AudioAttributes）：音频焦点（来电/他应用抢焦点自动暂停、恢复焦点自动续播）由 Media3 按 handleAudioFocus 处理；
                // 耳机拔出经下方广播链暂停；保险箱锁定后不继续出声见下方 unlocked 监听。
                setPlaybackSpeed(PlaybackSpeed.restore(progressStore.prefs.getFloat(PlaybackSpeed.PREF_KEY, PlaybackSpeed.DEFAULT_SPEED)))
                volume = GestureLevels.restoreVolume(progressStore.prefs.getInt(GestureLevels.PREF_VOLUME_PERCENT, -1), progressStore.prefs.contains(GestureLevels.PREF_VOLUME_PERCENT))
                repeatMode = if (VideoLoop.restore(progressStore.prefs.contains(VideoLoop.PREF_KEY), progressStore.prefs.getBoolean(VideoLoop.PREF_KEY, false))) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                val startPosition = progressStore.get(keyOf(ids[startIndex]))
                setMediaItems(mediaItems, dedupStart, 0L)
                prepare()
                playWhenReady = true
            }
    }
    // 注册播放器给 Activity，供自动小窗与小窗按钮使用；组合销毁时 DisposableEffect 已 release，Activity 引用随之失效无泄漏放大
    (activity as? PlayerActivity)?.pipPlayer = player

    fun saveProgress() {
        val item = player.currentMediaItem ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration
        val hasDuration = dur > 0L && dur != C.TIME_UNSET
        val key = item.mediaId ?: return
        // 第224批：完成判定走 AudioPlaybackGuard 纯逻辑（ENDED 或结尾内视为完成、不续存中间进度）
        if (pos > 1000L && !AudioPlaybackGuard.isCompletedForProgress(pos, if (hasDuration) dur else 0L, player.playbackState == Player.STATE_ENDED)) {
            progressStore.put(key, pos)
            // 同步到媒体库“最近播放”
            MediaLibrary.setProgress(
                key, MediaLibrary.TYPE_VIDEO,
                queueNames.getOrNull(player.currentMediaItemIndex) ?: key.substringAfterLast('/'),
                pos, null, if (hasDuration) dur else 0L
            )
        }
    }

    LaunchedEffect(player) {
        val attrs = activity.window.attributes
        attrs.screenBrightness = GestureLevels.restoreBrightness(progressStore.prefs.getInt(GestureLevels.PREF_BRIGHTNESS_PERCENT, -1), progressStore.prefs.contains(GestureLevels.PREF_BRIGHTNESS_PERCENT))
        activity.window.attributes = attrs
    }

    // A-B segment loop (batch 60): session memory only, not persisted; cleared on item switch/clear/exit.
    // Declared before DisposableEffect below: local vars cannot be forward-referenced from onDispose.
    var segAms by remember { mutableStateOf(VideoSegmentLoop.UNSET) }
    var segBms by remember { mutableStateOf(VideoSegmentLoop.UNSET) }

    DisposableEffect(player) {
        onDispose {
            segAms = VideoSegmentLoop.UNSET; segBms = VideoSegmentLoop.UNSET
            // 第192批：退出播放器恢复窗口亮度跟随系统(-1)，与三个阅读器口径一致（纯判定见 GestureLevels.exitValue）
            val exitAttrs = activity.window.attributes
            exitAttrs.screenBrightness = GestureLevels.exitValue()
            activity.window.attributes = exitAttrs
            (activity as? PlayerActivity)?.pipPlayer = null
            saveProgress()
            player.release()
        }
    }

    // 第 115 批：切后台/按 Home 进入 ON_STOP 立即存进度（轮询 1 秒空窗内被杀进程会丢最后位置；PiP 模式不走 ON_STOP，播放不受影响）
    val playerLifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(playerLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) saveProgress()
        }
        playerLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { playerLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 第 152 批：耳机拔出（ACTION_AUDIO_BECOMING_NOISY）自动暂停，防外放；销毁时注销、幂等安全
    DisposableEffect(player) {
        val noisyReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                // 第176批：判定走 AudioPlaybackGuard 纯逻辑（拔出且播放中才停），与既有行为一致
                val becameNoisy = intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY
                if (AudioPlaybackGuard.shouldPauseOnBecomingNoisy(player.isPlaying, becameNoisy)) {
                    player.pause()
                }
            }
        }
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        // 第176批：RECEIVER_EXPORTED 仅 API 33+ 要求显式声明；低版本走三参重载（系统广播天然可达），用 try 兜底注册失败不崩
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                activity.registerReceiver(noisyReceiver, filter, android.content.Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION") activity.registerReceiver(noisyReceiver, filter)
            }
        } catch (e: Exception) {
            // 注册失败（极端情形）：耳机拔出自动暂停不可用但不阻塞播放
        }
        onDispose { runCatching { activity.unregisterReceiver(noisyReceiver) } }
    }

    // 第 152 批：保险箱锁定时暂停保险箱播放（不继续出声）；本地条目不干预（纯判定见 AudioPlaybackGuard）
    // 第176批：命中上锁时在暂停基础上释放播放器——根组合在上锁时本就直接退出（见文件顶部 unlocked 守卫），
    // 但根组合退出只销毁 Compose 子树、不保证 player 的 DisposableEffect 先于根组合退出执行释放，
    // 故在此显式释放：停止解码器与缓冲、释放保险箱解密流的明文块引用；随后 exit（根守卫的 LaunchedEffect(onExit) 双保险仍保留）。
    LaunchedEffect(unlocked, isVault) {
        if (AudioPlaybackGuard.shouldReleaseWhenLocked(isVault, unlocked)) {
            // 第288批：释放前先存进度（根守卫退出竞态下 DisposableEffect 的 saveProgress 可能错过，
            // 致上锁瞬间位置丢失）；保险箱条目进度仍走既有 setProgress 口径，仅内存位置不外泄。
            saveProgress()
            player.pause()
            player.release()
            onExit()
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var playbackState by remember { mutableStateOf(Player.STATE_IDLE) }
    var currentIndex by remember { mutableStateOf(dedupStart) }
    // 外挂字幕搜索（第 75 批）：仅本地已加载外挂字幕，读取文本在内存解析，定位 seek 到 cue 开始；保险箱不读明文字幕
    fun currentExternalSubtitlePath(): String? {
        val id = queueIds.getOrElse(currentIndex) { ids[startIndex] }
        return subtitleByVideo[id]?.firstOrNull()
    }
    fun loadExternalSubtitleCues(): List<SubtitleSearch.Cue> {
        if (isVault) return emptyList()
        val path = currentExternalSubtitlePath() ?: return emptyList()
        return try {
            val isVtt = path.endsWith(".vtt", ignoreCase = true)
            val text = SubtitleTextCodec.decode(File(path).readBytes()).text
            SubtitleSearch.parseCues(text, isVtt)
        } catch (e: Exception) { emptyList() }
    }
    var errorText by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    val inPip: Boolean = (activity as? PlayerActivity)?.pipState?.value ?: false
    var interactionTick by remember { mutableStateOf(0) }
    var speed by remember { mutableStateOf(PlaybackSpeed.restore(progressStore.prefs.getFloat(PlaybackSpeed.PREF_KEY, PlaybackSpeed.DEFAULT_SPEED))) }
    var loopEnabled by remember { mutableStateOf(VideoLoop.restore(progressStore.prefs.contains(VideoLoop.PREF_KEY), progressStore.prefs.getBoolean(VideoLoop.PREF_KEY, false))) }
    var autoNextEnabled by remember { mutableStateOf(VideoAutoNext.restore(progressStore.prefs.contains(VideoAutoNext.PREF_KEY), progressStore.prefs.getBoolean(VideoAutoNext.PREF_KEY, VideoAutoNext.DEFAULT_ENABLED))) }
    var subtitleTextSizeIndex by remember { mutableStateOf(SubtitleTextSize.restoreIndex(if (progressStore.prefs.contains(SubtitleTextSize.PREF_KEY)) progressStore.prefs.getInt(SubtitleTextSize.PREF_KEY, SubtitleTextSize.DEFAULT_INDEX) else SubtitleTextSize.DEFAULT_INDEX)) }
    var outroSkipIndex by remember { mutableStateOf(OutroSkip.restoreIndex(progressStore.prefs.getInt(OutroSkip.PREF_KEY, OutroSkip.DEFAULT_INDEX))) }
    var playerTopBarFontSizeIndex by remember { mutableStateOf(PlayerTopBarFontSize.restoreIndex(if (progressStore.prefs.contains(PlayerTopBarFontSize.PREF_KEY)) progressStore.prefs.getInt(PlayerTopBarFontSize.PREF_KEY, PlayerTopBarFontSize.DEFAULT_INDEX) else PlayerTopBarFontSize.DEFAULT_INDEX)) }
    var playerBarFontSizeIndex by remember { mutableStateOf(PlayerBarFontSize.restoreIndex(if (progressStore.prefs.contains(PlayerBarFontSize.PREF_KEY)) progressStore.prefs.getInt(PlayerBarFontSize.PREF_KEY, PlayerBarFontSize.DEFAULT_INDEX) else PlayerBarFontSize.DEFAULT_INDEX)) }
    var episodeFontSizeIndex by remember { mutableStateOf(EpisodeFontSize.restoreIndex(if (progressStore.prefs.contains(EpisodeFontSize.PREF_KEY)) progressStore.prefs.getInt(EpisodeFontSize.PREF_KEY, EpisodeFontSize.DEFAULT_INDEX) else EpisodeFontSize.DEFAULT_INDEX)) }
    var videoBookmarkFontSizeIndex by remember { mutableStateOf(VideoBookmarkFontSize.restoreIndex(if (progressStore.prefs.contains(VideoBookmarkFontSize.PREF_KEY)) progressStore.prefs.getInt(VideoBookmarkFontSize.PREF_KEY, VideoBookmarkFontSize.DEFAULT_INDEX) else VideoBookmarkFontSize.DEFAULT_INDEX)) }
    var settingRowHeightIndex by remember { mutableStateOf(PlayerSettingRowHeight.restoreIndex(if (progressStore.prefs.contains(PlayerSettingRowHeight.PREF_KEY)) progressStore.prefs.getInt(PlayerSettingRowHeight.PREF_KEY, PlayerSettingRowHeight.DEFAULT_INDEX) else PlayerSettingRowHeight.DEFAULT_INDEX)) }
    // 第187批：设置行有效行高随系统字体缩放放大
    val playerFontScale = LocalDensity.current.fontScale
    val playerSettingRowHeightDp = DisplayScaleRules.effectiveRowHeightDp(PlayerSettingRowHeight.dpOf(settingRowHeightIndex), playerFontScale)
    val subtitleBottomInset402 = ResponsiveLayout.bottomSafeInsetDp(
        WindowInsets.systemBars.asPaddingValues().calculateBottomPadding().value.toInt(),
        WindowInsets.displayCutout.asPaddingValues().calculateBottomPadding().value.toInt()
    )
    var videoBookmarkRowHeightIndex by remember { mutableStateOf(VideoBookmarkRowHeight.restoreIndex(if (progressStore.prefs.contains(VideoBookmarkRowHeight.PREF_KEY)) progressStore.prefs.getInt(VideoBookmarkRowHeight.PREF_KEY, VideoBookmarkRowHeight.DEFAULT_INDEX) else VideoBookmarkRowHeight.DEFAULT_INDEX)) }
    // 片尾跳过本集已触发守卫：每集只自动切一次；切集由 onMediaItemTransition 复位为 false，手动拖动中不判定
    var outroSkipFired by remember { mutableStateOf(false) }
    var subtitleEnabled by remember { mutableStateOf(SubtitleToggle.restore(progressStore.prefs.contains(SubtitleToggle.PREF_KEY), progressStore.prefs.getBoolean(SubtitleToggle.PREF_KEY, SubtitleToggle.DEFAULT_ENABLED))) }
    var introSkipIndex by remember { mutableStateOf(IntroSkip.restoreIndex(progressStore.prefs.getInt(IntroSkip.PREF_KEY, IntroSkip.DEFAULT_INDEX))) }
    var hasSubtitleTrack by remember { mutableStateOf(false) }
    // 第413批：当前条目是否有视频轨（供小窗钮显隐与自动进小窗门控，与字幕轨同由 onTracksChanged 更新）
    var hasVideoTrack by remember { mutableStateOf(false) }
    // 第 63 批：当前条目轨道信息（由 onTracksChanged 映射）与字幕来源模式（会话内存、切集重置）
    var currentTrackInfos by remember { mutableStateOf<List<MediaTracks.TrackInfo>>(emptyList()) }
    var subtitleSourceMode by remember { mutableStateOf(SubtitleSourceMode.MODE_NONE) }
    var chosenEmbeddedText by remember { mutableStateOf<MediaTracks.TrackInfo?>(null) }
    var externalSubtitleLoaded by remember { mutableStateOf(false) }
    // 第366批：六菜单互斥共用打开标记（任一菜单打开即收其余，防同行菜单互相遮挡）
    var openMenu366 by remember { mutableStateOf(PlayerControlLayout.MENU_NONE366) }
    val currentSubtitleDelay: Int = subtitleDelayFor(queueIds.getOrElse(currentIndex) { ids[startIndex] })
    // 长按画面临时 2 倍速（不写入倍速记忆）；控制器保存原倍速，松开/取消恢复，菜单改档同步原倍速
    val longPressController = remember { LongPressSpeed.Controller(speed) }
    // 第288批：倍速状态与播放器同步收口——菜单改档后以 speed 状态为准经控制器 effectiveSpeed
    // 套用一次，避免控制器原速与界面 speed 因重组时序漂移至不一致档位（长按中则保持加倍档）。
    LaunchedEffect(speed) {
        player.setPlaybackSpeed(longPressController.onBaseSpeedChanged(speed))
    }
    var longPressBoosting by remember { mutableStateOf(false) }
    var videoResizeMode by remember { mutableStateOf(VideoResizeMode.restore(progressStore.prefs.getInt(VideoResizeMode.PREF_KEY, VideoResizeMode.MODE_FIT))) }
    // 本批新画面比例四档（适配/填充/16:9/4:3）替代旧拉伸入口，独立键 __aspect_index__，旧数据回退适配
    var aspectIndex by remember { mutableStateOf(VideoAspect.restoreIndex(progressStore.prefs.getInt(VideoAspect.PREF_KEY, VideoAspect.DEFAULT_INDEX))) }
    // 第366批：倍速与睡眠菜单并入上方共用打开标记（speedMenu/sleepMenu 布尔删除）
    // 睡眠定时（第 55 批）：仅当前会话内存状态，退出播放器随组合取消，不持久化、不后台残留；分钟定时为系统墙钟截止时刻（手动暂停不取消，到时暂停并清除；重新设档才再计时）
    var sleepOption by remember { mutableStateOf(SleepTimer.OFF) }
    var sleepDeadlineMs by remember { mutableStateOf(0L) }
    // 第127批：睡眠定时冻结剩余（-1=未启用；暂停时捕获、恢复播放重建截止，暂停期间不流逝）
    var sleepFrozenRemainingMs by remember { mutableStateOf(-1L) }
    var sleepWasPlaying by remember { mutableStateOf(false) }
    // 第310批：进度轮询内切歌侦测的上次媒体键（null 表示尚未观测，首次观测只记账不重置睡眠定时）
    var lastSleepMediaKey by remember { mutableStateOf<String?>(null) }
    var showGroups by remember { mutableStateOf(false) }
    var userSeeking by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableStateOf(0f) }
    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var hint by remember { mutableStateOf<String?>(null) }
    fun refreshSubtitleDelayHint() { hint = SubtitleDelay.label(subtitleDelayFor(queueIds.getOrElse(currentIndex) { ids[startIndex] })) }
    var showScreenshotVaultTip by remember { mutableStateOf(false) }
    var screenshotBusy by remember { mutableStateOf(false) }
    // 第215批：截图序号（进程内递增，入文件名防同标题同位置二次截图同名覆盖相册旧图）
    var screenshotSeq by remember { mutableStateOf(0) }
    var showVideoBookmarks by remember { mutableStateOf(false) }
    var showSubtitleSearch by remember { mutableStateOf(false) }
    var subtitleSearchQuery by rememberSaveable { mutableStateOf("") }
    var subtitleSearchSeq by remember { mutableStateOf(0) }
    var showEpisodes by remember { mutableStateOf(false) }
    var videoBookmarkSeq by remember { mutableStateOf(0) }
    var editingVideoBookmark by remember { mutableStateOf<VideoBookmark?>(null) }
    val scope = rememberCoroutineScope()
    // 视频书签导出：文本由 VideoBookmarkExport 生成（保险箱视频只时间点、不含视频名），经系统选择器写到用户自选 .txt
    val videoBookmarkExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bmKey = keyOf(queueIds.getOrElse(currentIndex) { ids[startIndex] })
        val pending = VideoBookmarkExport.format(bmKey, queueNames.getOrNull(currentIndex) ?: "", MediaLibrary.videoBookmarksOf(bmKey))
        scope.launch(Dispatchers.IO) {
            try {
                activity.contentResolver.openOutputStream(uri)?.use { it.write(pending.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { Toast.makeText(activity, "书签已导出", Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { Toast.makeText(activity, ErrorMessageRules.describeFailure("导出书签", null, e), Toast.LENGTH_SHORT).show() }
            }
        }
    }

    // 本地视频截图：以当前播放位置用 MediaMetadataRetriever 取帧写系统相册（MediaStore 两段式，无需存储权限）；
    // 保险箱视频禁止导出明文帧，只弹提示，不执行任何取帧/写盘动作
    fun captureScreenshot() {
        val key = keyOf(queueIds.getOrElse(currentIndex) { ids[startIndex] })
        if (!VideoScreenshot.canScreenshot(key)) { showScreenshotVaultTip = true; return }
        if (screenshotBusy) return
        screenshotBusy = true
        val path = queueIds.getOrElse(currentIndex) { ids[startIndex] }
        val posMs = player.currentPosition.coerceAtLeast(0L)
        val title = queueNames.getOrNull(currentIndex) ?: "视频截图"
        scope.launch {
            val msg = withContext(Dispatchers.IO) {
                var retriever: MediaMetadataRetriever? = null
                try {
                    retriever = MediaMetadataRetriever()
                    retriever.setDataSource(path)
                    val frame = retriever.getFrameAtTime(posMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(0L)
                        ?: return@withContext ErrorMessageRules.describeFailure("截图保存", null, java.io.IOException("无法取得当前帧"))
                    screenshotSeq++
                    val display = VideoScreenshot.displayName(title, posMs, screenshotSeq)
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, display)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FileTerminal")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = activity.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext ErrorMessageRules.describeFailure("截图保存", display, java.io.IOException("无法创建相册文件"))
                    try {
                        val encoded = activity.contentResolver.openOutputStream(uri)?.use { out ->
                            frame.compress(Bitmap.CompressFormat.JPEG, 92, out)
                        } ?: throw IllegalStateException("无法打开输出流")
                        // 第215批：编码返回假视为失败，走下方 catch 删半成品并报错，不假装已保存空图
                        if (!VideoScreenshot.isEncodeSuccess(encoded)) throw IllegalStateException("无法编码截图")
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        activity.contentResolver.update(uri, values, null, null)
                        "已截图保存到相册 Pictures/FileTerminal/" + display
                    } catch (e: Exception) {
                        runCatching { activity.contentResolver.delete(uri, null, null) }
                        ErrorMessageRules.describeFailure("截图保存", display, e)
                    } finally {
                        frame.recycle()
                    }
                } catch (e: Exception) {
                    ErrorMessageRules.describeFailure("截图保存", null, e)
                } finally {
                    runCatching { retriever?.release() }
                }
            }
            screenshotBusy = false
            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
        }
    }

    fun rebuildPlayerFromQueue(preservePosition: Boolean) {
        val cur = VideoQueue.clampIndex(currentIndex, queueIds.size)
        if (cur < 0) return
        val pos = if (preservePosition) player.currentPosition.coerceAtLeast(0L) else AudioPlaybackGuard.residualResumeSeekMs(progressStore.get(keyOf(queueIds[cur])), MediaLibrary.getProgress(keyOf(queueIds[cur]))?.total ?: 0L)
        val wasReady = player.playWhenReady
        player.setMediaItems(buildMediaItems(null), cur, pos)
        player.prepare()
        player.playWhenReady = wasReady
        pendingQueueSync = false
    }

    fun clearSegmentLoop() { segAms = VideoSegmentLoop.UNSET; segBms = VideoSegmentLoop.UNSET }

    fun setSegmentA() {
        val posRaw = if (userSeeking) sliderValue.toLong() else player.currentPosition.coerceAtLeast(0L)
        val durNow = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val pos = VideoSegmentLoop.clampABToDuration(posRaw, VideoSegmentLoop.UNSET, durNow).first
        segAms = pos
        segBms = VideoSegmentLoop.bAfterSettingA(pos, segBms)
        hint = VideoSegmentLoop.segmentLabel(segAms, segBms, ::formatPlayTime)
        interactionTick++
    }

    fun setSegmentB() {
        val pos = if (userSeeking) sliderValue.toLong() else player.currentPosition.coerceAtLeast(0L)
        val durNow = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val accepted = VideoSegmentLoop.acceptedBInDuration(segAms, pos, durNow)
        if (accepted == VideoSegmentLoop.UNSET) {
            hint = if (segAms < 0L) "请先设A点" else "B点须晚于A点"
        } else {
            segBms = accepted
            hint = VideoSegmentLoop.segmentLabel(segAms, segBms, ::formatPlayTime)
        }
        interactionTick++
    }

    fun onQueueRemove(idx: Int) {
        clearSegmentLoop()
        val wasCurrent = idx == currentIndex
        val edited = VideoQueue.removeAt(queueIds, currentIndex, idx)
        val newNames = queueNames.filterIndexed { i, _ -> i != idx }
        queueIds = edited.items
        queueNames = newNames
        currentIndex = edited.currentIndex
        if (wasCurrent) {
            // 移除当前集不打断正在播放：播放器列表先不动，播完由过渡监听按调整后队列跳下一集
            pendingQueueSync = true
            hint = "已从队列移除，当前集播完后跳到队列中的下一集"
        } else {
            rebuildPlayerFromQueue(true)
            hint = "已从队列移除"
        }
    }

    fun onQueueMove(idx: Int, delta: Int) {
        clearSegmentLoop()
        val edited = VideoQueue.moveBy(queueIds, currentIndex, idx, delta)
        if (edited.movedFrom < 0) return
        val newNames = queueNames.toMutableList().apply { val m = removeAt(edited.movedFrom); add(edited.movedTo, m) }
        queueIds = edited.items
        queueNames = newNames
        currentIndex = edited.currentIndex
        if (!pendingQueueSync) rebuildPlayerFromQueue(true)
        hint = "队列顺序已调整"
    }

    fun onQueueClear() {
        clearSegmentLoop()
        val edited = VideoQueue.clearKeepingCurrent(queueIds, currentIndex)
        val keepName = queueNames.getOrElse(VideoQueue.clampIndex(currentIndex, queueNames.size)) { "" }
        queueIds = edited.items
        queueNames = if (edited.items.isEmpty()) emptyList() else listOf(keepName)
        currentIndex = edited.currentIndex
        if (!pendingQueueSync) rebuildPlayerFromQueue(true)
        hint = "队列已清空，只保留当前集"
    }

    // 第 63 批：音轨/内嵌字幕选轨（选内嵌停外挂、选外挂停内嵌；关字幕两者皆停）
    fun applyTextTrackSelection(embeddedTrack: MediaTracks.TrackInfo?) {
        if (!SubtitleToggle.isEffective(subtitleEnabled) && embeddedTrack != null) { hint = SubtitleToggle.label(subtitleEnabled); return }
        val builder = player.trackSelectionParameters.buildUpon()
        if (embeddedTrack == null) {
            // 关闭内嵌字幕：外挂模式下不改变外挂选择；非外挂模式清空内嵌字幕选择并禁用文本轨
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            val wasExternal = SubtitleSourceMode.isExternalActive(subtitleSourceMode)
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !wasExternal)
            subtitleSourceMode = SubtitleSourceMode.closeEmbeddedMode(subtitleSourceMode)
            chosenEmbeddedText = null
            hint = if (wasExternal) "已关闭内嵌字幕（外挂字幕继续）" else SubtitleSourceMode.label(subtitleSourceMode)
        } else {
            val tg = player.currentTracks.groups.getOrNull(embeddedTrack.groupIndex)?.getMediaTrackGroup() ?: return
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.addOverride(TrackSelectionOverride(tg, embeddedTrack.trackIndex))
            subtitleSourceMode = SubtitleSourceMode.modeForEmbeddedSelection()
            chosenEmbeddedText = embeddedTrack
            externalSubtitleLoaded = false
            hint = "已选内嵌字幕（外挂已停）"
        }
        player.setTrackSelectionParameters(builder.build())
    }
    fun applyExternalSubtitleSelection() {
        // 选外挂：停内嵌（清空文本 override 并禁用内嵌轨选择后，只保留外挂轨默认选中需重建条目）
        val wasLoaded = externalSubtitleLoaded
        val builder = player.trackSelectionParameters.buildUpon()
        builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        player.setTrackSelectionParameters(builder.build())
        subtitleSourceMode = SubtitleSourceMode.modeForExternalSelection()
        chosenEmbeddedText = null
        hint = if (wasLoaded) "已选外挂字幕（内嵌已停）" else "当前条目尚未加载外挂字幕"
    }
    fun applyAudioTrackSelection(track: MediaTracks.TrackInfo) {
        val tg = player.currentTracks.groups.getOrNull(track.groupIndex)?.getMediaTrackGroup() ?: return
        val builder = player.trackSelectionParameters.buildUpon()
        builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        builder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
        builder.addOverride(TrackSelectionOverride(tg, track.trackIndex))
        player.setTrackSelectionParameters(builder.build())
        // 第518批：选轨反馈走行首勾同源口径 selectionHint518（勾恒行首可见，长名中段省略），与菜单行 menuText518 一致
        hint = MediaTracks.selectionHint518(track)
    }
    fun applySubtitleDelay(deltaSteps: Int) {
        val id = queueIds.getOrElse(currentIndex) { ids[startIndex] }
        val newDelay = SubtitleDelay.step(subtitleDelayFor(id), deltaSteps)
        progressStore.prefs.edit().putLong(SubtitleDelay.prefKey(keyOf(id)), newDelay.toLong()).apply()
        hint = SubtitleDelay.label(newDelay)
        // 以新延迟的 shifted 副本重建当前条目外挂字幕（保留位置与播放状态）
        val pos = player.currentPosition
        val wasPlaying = player.playWhenReady
        player.setMediaItems(buildMediaItems(id), player.currentMediaItemIndex, pos)
        player.prepare()
        player.playWhenReady = wasPlaying
    }
    fun resetSubtitleDelay() {
        val id = queueIds.getOrElse(currentIndex) { ids[startIndex] }
        progressStore.prefs.edit().putLong(SubtitleDelay.prefKey(keyOf(id)), 0L).apply()
        hint = SubtitleDelay.label(0)
        val pos = player.currentPosition
        val wasPlaying = player.playWhenReady
        player.setMediaItems(buildMediaItems(id), player.currentMediaItemIndex, pos)
        player.prepare()
        player.playWhenReady = wasPlaying
    }

    fun touch() {
        interactionTick++
    }

    fun togglePlay() {
        if (player.playbackState == Player.STATE_ENDED) {
            if (pendingQueueSync) { rebuildPlayerFromQueue(false); player.play(); touch(); return }
            player.seekTo(currentIndex, 0L)
            player.play()
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
        touch()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                // 当前条目是否存在可选字幕轨（供字幕开关禁用口径与可见性判断）
                hasSubtitleTrack = tracks.groups.any { it.type == androidx.media3.common.C.TRACK_TYPE_TEXT && it.length > 0 }
                hasVideoTrack = tracks.groups.any { it.type == androidx.media3.common.C.TRACK_TYPE_VIDEO && it.length > 0 }
                // 第 63 批：映射当前条目轨道信息（语言/标题/声道/角色/选择状态），供选轨菜单；
                // 外挂字幕轨按 label=文件名识别（buildMediaItems 设 label=subName），其余字幕轨视为内嵌
                val infos = ArrayList<MediaTracks.TrackInfo>()
                tracks.groups.forEachIndexed { gi, group ->
                    if (group.type == C.TRACK_TYPE_AUDIO || group.type == C.TRACK_TYPE_TEXT) {
                        for (ti in 0 until group.length) {
                            val fmt = group.getTrackFormat(ti)
                            val isExt = group.type == C.TRACK_TYPE_TEXT && (fmt.label?.endsWith(".srt", ignoreCase = true) == true || fmt.label?.endsWith(".vtt", ignoreCase = true) == true)
                            infos.add(MediaTracks.TrackInfo(group.type, gi, ti, fmt.language ?: "", fmt.label ?: "", fmt.roleFlags, fmt.channelCount, fmt.sampleMimeType ?: "", isExt, group.isTrackSelected(ti), group.isTrackSupported(ti)))
                        }
                    }
                }
                currentTrackInfos = infos
                // 互斥收敛：外挂模式下若追踪到外挂轨被选而内嵌轨未被选等，以播放器实际选择为准微调模式
                val extSel = infos.firstOrNull { it.kind == MediaTracks.KIND_TEXT && it.isExternal && it.isSelected }
                val embSel = infos.firstOrNull { it.kind == MediaTracks.KIND_TEXT && !it.isExternal && it.isSelected }
                if (extSel != null && externalSubtitleLoaded) subtitleSourceMode = SubtitleSourceMode.MODE_EXTERNAL
                else if (embSel != null) subtitleSourceMode = SubtitleSourceMode.MODE_EMBEDDED
            }

            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                if (state == Player.STATE_READY && player.duration == 0L && ReaderBounds.videoZeroDuration(player.duration) && errorText == null) {
                    errorText = "无法播放该视频：文件可能已损坏或时长为零"
                }
                if (state == Player.STATE_READY && resumePromptShownFor == null) {
                    // 首个条目就绪后判断是否弹窗询问续播（只问一次，后续切集沿用各自保存位置自动续播）
                    val startId = ids.getOrNull(startIndex)
                    val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                    val saved = if (startId != null) progressStore.get(keyOf(startId)) else 0L
                    resumePromptShownFor = startId ?: ""
                    if (startId != null && ResumePrompt.shouldPrompt(saved, dur)) {
                        resumePromptPosition = ResumePrompt.resumePosition(saved, dur)
                        player.pause()
                    } else if (startId != null && IntroSkip.shouldSkipForItem(introSkipIndex, saved, dedupStart == player.currentMediaItemIndex)) {
                        // 新打开且无续播进度：自动跳到片头秒数（跳点由 IntroSkip 钳制到总时长-5 秒）；
                        // 仅本分支在首次就绪时执行一次，手动拖回开头不重复跳（无周期监听）
                        val skipPos = IntroSkip.skipPositionMs(introSkipIndex, dur)
                        if (skipPos > 0L) player.seekTo(dedupStart, skipPos)
                    } else if (saved > 0L) {
                        // 不提示时仍按既有续播位置播放（进度为 0 的条目该值为 0，无变化）
                        // 第133批：去重后播放器坐标为 dedupStart
                        player.seekTo(dedupStart, ResumePrompt.resumePosition(saved, dur))
                    }
                    // 首集字幕提示兜底：若过渡监听未触发（如起始集直接就绪），在此补一次（同一集只提示一次）
                    val firstId = ids.getOrNull(startIndex)
                    if (!isVault && firstId != null && subtitlePromptVideo == null && resumePromptPosition == null && subtitleByVideo.containsKey(firstId) && firstId !in subtitlePromptedVideos) {
                        subtitlePromptedVideos = subtitlePromptedVideos + firstId
                        subtitlePromptVideo = firstId
                    }
                }
                if (state == Player.STATE_ENDED) {
                    player.currentMediaItem?.mediaId?.let { key ->
                        val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                        // 零时长（损坏/空文件已就绪即结束）：不写 0/0「已播完」进度，避免误标已读完
                        if (dur > 0L && !ReaderBounds.videoZeroDuration(dur) && AudioPlaybackGuard.isCompletedForProgress(dur, dur, true)) {
                            progressStore.put(key, 0L)
                            MediaLibrary.setProgress(
                                key, MediaLibrary.TYPE_VIDEO,
                                queueNames.getOrNull(currentIndex) ?: key.substringAfterLast('/'),
                                dur, null, dur
                            )
                        }
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // 队列已移除当前集但播放器仍在播原集：播完按调整后队列落位（连播开跳新下一集；连播关/播完本集定时停在本集结尾并同步列表）
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && pendingQueueSync) {
                    pendingQueueSync = false
                    val stopHere = VideoAutoNext.effectiveMode(autoNextEnabled, loopEnabled) == VideoPlayMode.OFF || SleepTimer.isEndOfEpisode(sleepOption)
                    if (SleepTimer.isEndOfEpisode(sleepOption)) { sleepOption = SleepTimer.OFF; sleepDeadlineMs = 0L; sleepFrozenRemainingMs = -1L; hint = "播完本集，睡眠定时到时已暂停" }
                    val cur = VideoQueue.clampIndex(currentIndex, queueIds.size)
                    if (cur >= 0) {
                        val targetKey = keyOf(queueIds[cur])
                        player.setMediaItems(buildMediaItems(null), cur, AudioPlaybackGuard.residualResumeSeekMs(progressStore.get(targetKey), MediaLibrary.getProgress(targetKey)?.total ?: 0L))
                        player.prepare()
                        if (stopHere) player.pause() else player.play()
                        currentIndex = cur
                    }
                    outroSkipFired = false
                    clearSegmentLoop()
                    interactionTick++
                    // 第300批：队列同步切集同样清上一集音轨字幕覆盖与来源模式，防止跨集下标串台
                    runCatching {
                        val resetBuilder2 = player.trackSelectionParameters.buildUpon()
                        resetBuilder2.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                        resetBuilder2.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        resetBuilder2.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                        resetBuilder2.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        player.setTrackSelectionParameters(resetBuilder2.build())
                    }
                    subtitleSourceMode = SubtitleSourceMode.MODE_NONE
                    chosenEmbeddedText = null
                    externalSubtitleLoaded = false
                    currentTrackInfos = emptyList()
                    return
                }
                // 连播关且单曲循环关时，播完当前条目不自动切下一集：回到上一集结尾暂停（互斥口径见 VideoAutoNext）
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && (VideoAutoNext.effectiveMode(autoNextEnabled, loopEnabled) == VideoPlayMode.OFF || SleepTimer.isEndOfEpisode(sleepOption)) && player.currentMediaItemIndex > currentIndex) {
                    val prev = currentIndex
                    player.pause()
                    // 第205批：自动过渡后 player.duration 已是下一集总长，用它 seek 上一集结尾会落错位置（长短集不一致时越界钳制或停在半空）
                    // 改取 Timeline 中上一集窗口时长（窗口不存在/总长非法回 0）落位；口径见 ResumePrompt.previousEpisodeEndSeekMs
                    val prevWindow = androidx.media3.common.Timeline.Window()
                    val prevWindowDuration = if (prev >= 0 && prev < player.currentTimeline.windowCount) player.currentTimeline.getWindow(prev, prevWindow).durationMs else 0L
                    player.seekTo(prev, ResumePrompt.previousEpisodeEndSeekMs(prevWindowDuration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L))
                    currentIndex = prev
                    if (SleepTimer.isEndOfEpisode(sleepOption)) { sleepOption = SleepTimer.OFF; sleepDeadlineMs = 0L; sleepFrozenRemainingMs = -1L; hint = "播完本集，睡眠定时到时已暂停" }
                    clearSegmentLoop()
                    return
                }
                // 第 119 批：切集清上一集音轨/字幕轨 override（override 绑 groupIndex/trackIndex 位置非语言标签，不清即串集到下一集同位置轨）；连外挂来源模式与已加载标志一并复位，新集按默认选轨/字幕提示流程重新判定
                runCatching {
                    val resetBuilder = player.trackSelectionParameters.buildUpon()
                    resetBuilder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    resetBuilder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    resetBuilder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    resetBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    player.setTrackSelectionParameters(resetBuilder.build())
                }
                subtitleSourceMode = SubtitleSourceMode.MODE_NONE
                chosenEmbeddedText = null
                externalSubtitleLoaded = false
                currentTrackInfos = emptyList()
                currentIndex = mediaItem?.let { player.currentMediaItemIndex } ?: 0
                outroSkipFired = false
                clearSegmentLoop()
                interactionTick++
                // 切到本地视频且同目录有同名字幕、尚未提示过该集时，提示可加载（确认后才真正加载）
                val videoId = queueIds.getOrNull(player.currentMediaItemIndex)
                if (!isVault && videoId != null && subtitleByVideo.containsKey(videoId) && videoId !in subtitlePromptedVideos) {
                    subtitlePromptedVideos = subtitlePromptedVideos + videoId
                    subtitlePromptVideo = videoId
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                errorText = "无法播放该视频（${error.errorCodeName}）"
                controlsVisible = true
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    // 观看时长：仅播放中累计（每秒增量），切集后按 mediaId 分别记账
    LaunchedEffect(player) {
        var lastKey: String? = null
        var lastPos = 0L
        while (true) {
            val playing = player.isPlaying
            val curKey = player.currentMediaItem?.mediaId
            val curPos = player.currentPosition.coerceAtLeast(0L)
            if (playing && curKey != null) {
                if (curKey == lastKey) {
                    // 第216批：观看时长按真实墙钟口径记账——位置增量除以倍速（倍速下位置前进快于墙钟，
                    // 原口径把2倍速的10分钟内容记成20分钟壁钟，与阅读前台同为墙钟不一致）
                    val posDelta = curPos - lastPos
                    val wallDelta = MediaLibraryQuery.wallClockSpentMs(posDelta, player.playbackParameters.speed)
                    if (wallDelta in 1..2000) MediaLibrary.addSpentMs(curKey, wallDelta)
                }
            }
            lastKey = curKey; lastPos = curPos
            delay(1000)
        }
    }

    fun switchItem(delta: Int) {
        // 第 115 批：切集前先存当前集进度（此前只靠 1 秒轮询，空窗内切集会丢当前集最后位置）；OuttroSkip 自动切集时当前集已近片尾，saveProgress 的尾 1 秒门槛会跳过写盘不误标已播完
        saveProgress()
        clearSegmentLoop()
        // 第133批：无下一首/上一首时纯逻辑回 -1，不 seek、不空转（空表/单集/已在首尾均如此）；
        // |delta|==1 走 nextIndex 单步口径，选集跳转（|delta|>1）钳制到合法范围（仍保持越界不崩）
        val target = if (kotlin.math.abs(delta) == 1) {
            VideoQueue.nextIndex(currentIndex, queueIds.size, delta)
        } else {
            VideoQueue.clampIndex(currentIndex + delta, queueIds.size)
        }
        if (target < 0 || target == currentIndex) return
        if (pendingQueueSync) {
            currentIndex = target
            rebuildPlayerFromQueue(false)
            player.play()
            touch()
            return
        }
        val next = target
        val key = keyOf(queueIds[next])
        val saved = progressStore.get(key)
        // 第288批：切集续播落点钳制（取 Timeline 中目标集窗口总长，已知时钳尾距内，避免旧进度超新总长落 ENDED）
        val targetWindow = androidx.media3.common.Timeline.Window()
        val savedDuration = if (next >= 0 && next < player.currentTimeline.windowCount) {
            player.currentTimeline.getWindow(next, targetWindow).durationMs
        } else 0L
        val knownDuration = savedDuration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val resumeMs = if (AudioPlaybackGuard.savedPositionIsCompleted(saved, knownDuration)) 0L
            else AudioPlaybackGuard.clampResumeSeekMs(saved, knownDuration)
        player.seekTo(next, resumeMs)
        player.play()
        touch()
    }

    // 进度轮询 + 定期保存续播位置（片尾跳过在轮询内调用 switchItem，故切集函数须声明在前）
    LaunchedEffect(player) {
        var saveCounter = 0
        while (true) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
            position = pos
            duration = dur
            // 第127批：睡眠定时按播放态冻结——暂停瞬间捕获剩余、恢复播放重建截止（旧墙钟口径暂停跨截止后恢复即被误判到时）
            val nowMs = System.currentTimeMillis()
            val playingNow = player.isPlaying
            // 第310批：切歌瞬间把分钟睡眠定时的一拍冻结与恢复重建对齐到新条目：
            // 键变化（同步 seek 切集或自动下一集）时先以新条目全额剩余重置（isTimedMinutes 才走），
            // 并复位上次播放态，避免旧集冻结剩余被带到新集继续走、或旧截止在新集到期误触发后立即重建。
            // 倍速为 ExoPlayer 会话级属性，同步 seek 切歌不改倍速（长按中不降速、松开恢复原速不变）。
            val sleepMediaKey310 = player.currentMediaItem?.mediaId
            if (AudioPlaybackGuard.shouldResetSleepOnItemChange(lastSleepMediaKey, sleepMediaKey310, sleepOption) || AudioPlaybackGuard.shouldResetSleepOnItemChangeUnobserved(lastSleepMediaKey, sleepMediaKey310, sleepOption, sleepDeadlineMs > 0L || sleepFrozenRemainingMs >= 0L)) {
                sleepFrozenRemainingMs = SleepTimer.initialRemainingMs(sleepOption)
                sleepDeadlineMs = if (playingNow) SleepTimer.resumeDeadlineMs(sleepFrozenRemainingMs, nowMs) else 0L
                if (playingNow) sleepFrozenRemainingMs = -1L
                sleepWasPlaying = playingNow
            }
            lastSleepMediaKey = sleepMediaKey310
            if (sleepOption != SleepTimer.OFF && SleepTimer.isTimedMinutes(sleepOption)) {
                if (playingNow && !sleepWasPlaying && sleepFrozenRemainingMs >= 0L) {
                    sleepDeadlineMs = SleepTimer.resumeDeadlineMs(sleepFrozenRemainingMs, nowMs)
                    sleepFrozenRemainingMs = -1L
                } else if (!playingNow && sleepWasPlaying && sleepDeadlineMs > 0L) {
                    sleepFrozenRemainingMs = SleepTimer.freezeRemainingMs(sleepDeadlineMs, nowMs)
                }
            }
            sleepWasPlaying = playingNow
            // 睡眠定时到时：仅播放中判定（暂停中已冻结截止，不再以旧墙钟误判）；到时暂停并提示，清除本次定时
            if (SleepTimer.shouldFireOnPoll(sleepDeadlineMs, nowMs, player.isPlaying)) {
                sleepDeadlineMs = 0L
                sleepFrozenRemainingMs = -1L
                sleepOption = SleepTimer.OFF
                player.pause()
                hint = "睡眠定时到时，已暂停播放"
                controlsVisible = true
                touch()
            }
            // A-B segment loop: active segment reached B while playing and not user-seeking -> seek back to A
            val seg = VideoSegmentLoop.activeSegment(segAms, segBms)
            if (VideoSegmentLoop.shouldLoopBack(pos, seg, player.isPlaying, userSeeking)) {
                player.seekTo(player.currentMediaItemIndex, VideoSegmentLoop.loopBackTarget(seg))
            }
            // 片尾跳过：播放中且非拖动、剩余进入档位阈值且连播开时自动切下一集（每集只触发一次，守卫见 outroSkipFired）
            if (player.isPlaying && !userSeeking && !outroSkipFired && !SleepTimer.isEndOfEpisode(sleepOption) && VideoSegmentLoop.activeSegment(segAms, segBms) == null && OutroSkip.shouldAdvance(outroSkipIndex, pos, dur, currentIndex, queueIds.size, VideoAutoNext.effectiveMode(autoNextEnabled, loopEnabled))) {
                outroSkipFired = true
                switchItem(1)
            }
            if (player.isPlaying) {
                val key = player.currentMediaItem?.mediaId
                if (key != null && dur > 0L && pos < dur - 1000L) {
                    saveCounter++
                    if (saveCounter >= 4) {
                        saveCounter = 0
                        progressStore.put(key, pos)
                        // 同步到媒体库“最近播放”
                        MediaLibrary.setProgress(
                            key, MediaLibrary.TYPE_VIDEO,
                            queueNames.getOrNull(currentIndex) ?: key.substringAfterLast('/'),
                            pos, null, dur
                        )
                    }
                }
            }
            delay(250)
        }
    }

    // 播放中自动隐藏控制栏
    LaunchedEffect(controlsVisible, isPlaying, interactionTick, inPip) {
        if (controlsVisible && !inPip && isPlaying) {
            delay(4000)
            controlsVisible = false
        }
    }

    // 第165批：沉浸态分级——控制栏可见时返回先隐藏控制栏，与阅读器工具栏同口径；画中画直接退出。
    BackHandler {
        when (me.zhanghai.android.files.library.BackLevel.playerAction(controlsVisible, inPip)) {
            me.zhanghai.android.files.library.BackLevel.PlayerAction.HIDE_CONTROLS -> controlsVisible = false
            me.zhanghai.android.files.library.BackLevel.PlayerAction.EXIT -> onExit()
        }
    }

    if (resumePromptPosition != null) {
        val pos = resumePromptPosition!!
        AlertDialog(
            onDismissRequest = {
                // 点外部关闭 = 继续播放（默认续播，不丢失进度）；第133批：去重后播放器坐标 dedupStart
                player.seekTo(dedupStart, pos)
                player.play()
                resumePromptPosition = null
            },
            title = { Text("继续播放？") },
            text = { Text(me.zhanghai.android.files.library.CardInfoDedup.resumePromptText459(pos, player.duration, formatPlayTime(pos))) },
            confirmButton = {
                TextButton(onClick = {
                    player.seekTo(dedupStart, pos)
                    player.play()
                    resumePromptPosition = null
                }) { Text("继续播放") }
            },
            dismissButton = {
                TextButton(onClick = {
                    player.seekTo(dedupStart, ResumePrompt.RESTART_POSITION_MS)
                    player.play()
                    resumePromptPosition = null
                }) { Text("从头播放") }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    // 字幕字号档位：经内部 SubtitleView 的 fractional 字号应用（默认倍率 × 档位倍率）
                    subtitleView?.visibility = if (SubtitleToggle.shouldShow(subtitleEnabled, hasSubtitleTrack)) android.view.View.VISIBLE else android.view.View.GONE
                    subtitleView?.setFractionalTextSize(SubtitleTextSize.fractionOf(subtitleTextSizeIndex))
                    this.player = player
                }
            },
            update = { view ->
                view.subtitleView?.visibility = if (SubtitleToggle.shouldShow(subtitleEnabled, hasSubtitleTrack)) android.view.View.VISIBLE else android.view.View.GONE
                view.subtitleView?.setFractionalTextSize(SubtitleTextSize.fractionOf(subtitleTextSizeIndex))
                view.resizeMode = VideoAspect.media3Mode(aspectIndex)
                if (view.player !== player) {
                    view.player = player
                }
            },
            modifier = Modifier.fillMaxSize().padding(bottom = PlayerControlLayout.subtitleBottomPaddingDp402(controlsVisible, inPip, playerSettingRowHeightDp, subtitleBottomInset402).dp).then(VideoAspect.aspectRatio(aspectIndex)?.let { Modifier.padding(horizontal = 16.dp).aspectRatio(it) } ?: Modifier)
        )

        // 第465批：纯音频封面占位——无视频轨时画面全黑，中央只剩曲名与大图标辨识在播内容，与控制栏分离不叠放。
        // 曲名取既有队列展示名（内存态，不落盘），保险箱音频同样走内存名；有视频轨与画中画恒不显。
        if (!inPip && AudioPlaybackGuard.shouldShowAudioCover465(hasVideoTrack) && errorText == null) {
            Column(
                modifier = Modifier.align(Alignment.Center).semantics(mergeDescendants = true) { contentDescription = AudioPlaybackGuard.audioCoverContentDescription465(queueNames.getOrNull(currentIndex)) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(96.dp))
                val coverTitle465 = queueNames.getOrNull(currentIndex)?.trim().orEmpty()
                if (coverTitle465.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    // 第562批：曲名可见行补未截断读屏（465容器描述只播一次，长名尾截后聚焦行内只剩尾），与容器描述同源不双报正文
                    Text(coverTitle465, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp).semantics { contentDescription = AudioPlaybackGuard.audioCoverTitleVisibleText562(queueNames.getOrNull(currentIndex)) })
                }
            }
        }

        // 手势层：单击显隐控制 / 双击播放暂停 / 横滑进度 / 竖滑亮度或音量
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(player) {
                    detectTapGestures(
                        onTap = {
                            if (!inPip && me.zhanghai.android.files.ui.reader.GestureSwipeGate.playerTapAllowsToggle(userSeeking)) { controlsVisible = !controlsVisible; touch() }
                        },
                        onDoubleTap = { if (!userSeeking) togglePlay() },
                        onLongPress = {
                            // 长按加速在滑杆拖动中不触发，避免与拖动进度叠加（第274批）
                            if (!userSeeking) {
                            // 长按加速：系统长按时长到达后临时 2 倍速（状态逻辑见 LongPressSpeed）；松开由 onPress 的等待协程恢复
                            longPressController.onBaseSpeedChanged(speed)
                            longPressController.onPress()
                            longPressBoosting = true
                            hint = PlaybackSpeed.boostHint526(speed, longPressController.effectiveSpeed).ifEmpty { null }
                            player.setPlaybackSpeed(longPressController.effectiveSpeed)
                            }
                        },
                        onPress = { offset ->
                            try {
                                tryAwaitRelease()
                            } finally {
                                // 松开/取消时在同一手势层内恢复原倍速（短按未加速时 onRelease 仅复位控制器、不改播放器）
                                if (longPressBoosting) {
                                    longPressBoosting = false
                                    player.setPlaybackSpeed(longPressController.onRelease())
                                    if (hint?.startsWith("加速中") == true) hint = null
                                } else {
                                    longPressController.onRelease()
                                }
                            }
                        }
                    )
                }
                .pointerInput(player) {
                    var startPosition = 0L
                    var accumulated = 0f
                    var target = 0L
                    detectHorizontalDragGestures(
                        onDragStart = {
                            if (!me.zhanghai.android.files.ui.reader.GestureSwipeGate.playerSeekAllowsScrub(userSeeking)) return@detectHorizontalDragGestures
                            startPosition = player.currentPosition.coerceAtLeast(0L)
                            accumulated = 0f
                            target = startPosition
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (!me.zhanghai.android.files.ui.reader.GestureSwipeGate.playerSeekAllowsScrub(userSeeking)) return@detectHorizontalDragGestures
                            change.consume()
                            accumulated += dragAmount
                            target = PlayerSeekScrub.targetMs(startPosition, accumulated, size.width, duration)
                            seekPreviewMs = target
                        },
                        onDragEnd = {
                            if (seekPreviewMs != null) {
                                player.seekTo(target)
                            }
                            seekPreviewMs = null
                            touch()
                        },
                        onDragCancel = { seekPreviewMs = null }
                    )
                }
                .pointerInput(player) {
                    var isLeft = false
                    var startValue = 0f
                    var currentValue = 0f
                    detectVerticalDragGestures(
                        onDragStart = { offset: Offset ->
                            if (!me.zhanghai.android.files.ui.reader.GestureSwipeGate.playerDragAllowsLayerGesture(userSeeking)) return@detectVerticalDragGestures
                            isLeft = offset.x < size.width / 2f
                            startValue = if (isLeft) {
                                val attrs = activity.window.attributes
                                // 第192批：竖滑起点跟随系统时从默认档起滑（纯判定见 GestureLevels.dragStartBrightness）
                                GestureLevels.dragStartBrightness(attrs.screenBrightness)
                            } else {
                                player.volume
                            }
                            currentValue = startValue
                        },
                        onVerticalDrag = { change, dragAmount ->
                            // 第369批：横滑预览在显时竖滑让位，不在预览下方另产亮度/音量反馈同框
                            if (PlayerControlLayout.verticalGestureBlockedBySeekPreview369(seekPreviewMs != null)) return@detectVerticalDragGestures
                            if (!me.zhanghai.android.files.ui.reader.GestureSwipeGate.playerDragAllowsLayerGesture(userSeeking)) return@detectVerticalDragGestures
                            change.consume()
                            val ratio = PlayerSeekScrub.verticalDelta(dragAmount, size.height)
                            currentValue = GestureLevels.afterDrag(currentValue, ratio, isLeft)
                            if (isLeft) {
                                val attrs = activity.window.attributes
                                attrs.screenBrightness = GestureLevels.clampBrightness(currentValue)
                                activity.window.attributes = attrs
                                progressStore.prefs.edit().putInt(GestureLevels.PREF_BRIGHTNESS_PERCENT, GestureLevels.toPercent(currentValue, true)).apply()
                                hint = "亮度 " + GestureLevels.percentText(currentValue, true)
                            } else {
                                player.volume = GestureLevels.clampVolume(currentValue)
                                progressStore.prefs.edit().putInt(GestureLevels.PREF_VOLUME_PERCENT, GestureLevels.toPercent(currentValue, false)).apply()
                                hint = "音量 " + GestureLevels.percentText(currentValue, false)
                            }
                        },
                        // 第369批：松手只清竖滑自身亮度/音量提示，长按加速等同槽其它文案保留至其自身释放口径
                        onDragEnd = { hint = PlayerControlLayout.hintAfterVerticalDrag369(hint) },
                        onDragCancel = { hint = PlayerControlLayout.hintAfterVerticalDrag369(hint) }
                    )
                }
        )

        // 第355批与第358批共用：播放器安全边距统一前置声明（顶栏、底栏与中央拖动预览气泡三处共用同一计算口径；原顶栏与底栏各自后置声明致气泡分支引用不到，CI #544 修复后统一在此声明一次）
        val playerSideInset355 = ResponsiveLayout.landscapeSafeInsetDp(
            LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp,
            WindowInsets.displayCutout.asPaddingValues().calculateLeftPadding(LayoutDirection.Ltr).value.toInt(),
            WindowInsets.displayCutout.asPaddingValues().calculateRightPadding(LayoutDirection.Ltr).value.toInt()
        )
        val playerBottomInset355 = ResponsiveLayout.bottomSafeInsetDp(
            WindowInsets.systemBars.asPaddingValues().calculateBottomPadding().value.toInt(),
            WindowInsets.displayCutout.asPaddingValues().calculateBottomPadding().value.toInt()
        )

        // 中央提示：拖动进度 / 手势提示 / 错误 / 重播
        // 第177批：画中画小窗内隐藏中央提示（含错误文案与返回按钮区）与进度预览条，只留视频画面；
        // 普通态行为不变。判定走 PictureInPictureSupport 纯逻辑（四参手工可复算）。
        val showSeekPreview = seekPreviewMs
        if (!inPip) when {
            errorText != null -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(errorText!!, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { onExit() }) { Text("返回", color = Color.White) }
                }
            }
            showSeekPreview != null -> {
                // 第358批：拖动目标气泡以左右占位比例跟随拇指（fraction 0 时气泡贴左、1 时贴右，两端以 ResponsiveLayout.bubbleInsetDp 的同口径由占位自然内缩防溢出截断）；控件可见时只显目标时间（previewLine 同口径不变）
                val bubbleFraction358 = if (duration > 0L) (showSeekPreview!!.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = (12 + playerSideInset355).dp, end = (12 + playerSideInset355).dp, bottom = (96 + playerBottomInset355).dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.weight(bubbleFraction358))
                    Text(
                        PlayerControlLayout.previewLine(showSeekPreview!!, duration, longPressController.effectiveSpeed, controlsVisible),
                        color = Color.White,
                        fontSize = (PlayerBarFontSize.spOf(playerBarFontSizeIndex) + 6).sp,
                        maxLines = 1,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    Spacer(Modifier.weight(1f - bubbleFraction358))
                }
            }
            hint != null -> {
                // 第558批：中央长提示四边收口（40字截断+屏幕90%宽度上限），整行仅经读屏描述不落盘；短提示文案与原样式不变
                Text(
                    PlayerControlLayout.centerHintText558(hint),
                    color = Color.White,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = (LocalConfiguration.current.screenWidthDp * 0.9f).dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .semantics { contentDescription = PlayerControlLayout.centerHintContentDescription558(hint) }
                )
            }
        }

        if (controlsVisible && !inPip && errorText == null) {
            // 顶部栏（横屏挖孔让位与状态栏顶距口径见 PlayerRoot 前置的 playerSideInset355 与 statusBars 兜底）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(start = (4 + playerSideInset355).dp, end = (4 + playerSideInset355).dp, top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    touch()
                    onExit()
                }) {
                    val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                    Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = Color.White, modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) })
                }
                Text(
                    text = queueNames.getOrNull(currentIndex) ?: "",
                    color = Color.White,
                    fontSize = PlayerTopBarFontSize.spOf(playerTopBarFontSizeIndex).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).clickable { playerTopBarFontSizeIndex = PlayerTopBarFontSize.next(playerTopBarFontSizeIndex); progressStore.prefs.edit().putInt(PlayerTopBarFontSize.PREF_KEY, playerTopBarFontSizeIndex).apply(); hint = PlayerTopBarFontSize.label(playerTopBarFontSizeIndex); touch() }
                )
                IconButton(onClick = { captureScreenshot() }, enabled = !screenshotBusy) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = if (VideoScreenshot.canScreenshot(keyOf(queueIds.getOrElse(currentIndex) { ids[startIndex] }))) "截图保存到相册" else "保险箱视频禁止截图", tint = Color.White)
                }
                IconButton(onClick = { if (playbackState != Player.STATE_IDLE) { val bmKey = keyOf(queueIds.getOrElse(currentIndex) { ids[startIndex] }); val added = MediaLibrary.addVideoBookmark(bmKey, VideoBookmark(player.currentPosition.coerceAtLeast(0L), System.currentTimeMillis())); hint = if (added) "已添加时间书签 " + VideoBookmarks.formatTime(player.currentPosition) else "该时间点已存书签"; videoBookmarkSeq++ }; touch() }) {
                    Icon(Icons.Filled.BookmarkBorder, contentDescription = "添加时间书签", tint = Color.White)
                }
                Box {
                    IconButton(onClick = { openMenu366 = PlayerControlLayout.MENU_TOP_MORE366; touch() }) { Icon(Icons.Filled.MoreVert, contentDescription = "更多", tint = Color.White) }
                    DropdownMenu(expanded = PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_TOP_MORE366, openMenu366), onDismissRequest = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_TOP_MORE366, openMenu366) }) {
                        DropdownMenuItem(text = { Text("书签列表") }, onClick = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_TOP_MORE366, openMenu366); showVideoBookmarks = true; touch() })
                        DropdownMenuItem(text = { Text("加入分组") }, leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) }, onClick = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_TOP_MORE366, openMenu366); showGroups = true; touch() })
                    }
                }
                TextButton(onClick = { showQueue = true; touch() }) {
                    // 第242批：多集时按钮只显「队列」，总数仅计数文本出现一次
                    Text(VideoQueue.topBarQueueButtonText(queueIds.size), color = Color.White)
                }
                if (queueIds.size > 1) {
                    Text(
                        VideoQueue.topBarCounterText(currentIndex, queueIds.size),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(end = 12.dp).clickable { showEpisodes = true; touch() }
                    )
                }
            }

            // 第465批：缓冲期间中央播控钮隐藏（第264批），原只剩系统转圈无文字反馈；此块以纯逻辑判定补缓冲中文案加转圈，双通道报缓冲态。
            if (playbackState == Player.STATE_BUFFERING && !AudioPlaybackGuard.shouldShowAudioCover465(hasVideoTrack)) {
                Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    Spacer(Modifier.height(8.dp))
                    Text("缓冲中…", color = Color.White, maxLines = 1)
                }
            }

            // 第238批：中央提示在显期间隐藏中央播放钮，避免同位叠放（长按加速/亮度音量/倍速反馈提示期间）；第264批：缓冲期间同样隐藏（缓冲指示与播控钮同居中央）
            if (PlayerControlLayout.shouldShowCenterPlayButton413(hint != null, showSeekPreview != null, playbackState == Player.STATE_BUFFERING, inPip)) IconButton(
                onClick = { togglePlay() },
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .background(Color.Black.copy(alpha = 0.4f), androidx.compose.foundation.shape.CircleShape)
            ) {
                Icon(
                    imageVector = when {
                        playbackState == Player.STATE_ENDED -> Icons.Filled.Replay
                        isPlaying -> Icons.Filled.Pause
                        else -> Icons.Filled.PlayArrow
                    },
                    contentDescription = if (isPlaying) "暂停" else "播放",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }

            // 底部栏（手势条与挖孔底部让位口径见 PlayerRoot 前置的 playerBottomInset355）
            if (PlayerControlLayout.shouldShowBottomBar413(inPip)) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(start = (12 + playerSideInset355).dp, end = (12 + playerSideInset355).dp, top = 4.dp, bottom = (4 + playerBottomInset355).dp)
            ) {
                Slider(
                    value = if (userSeeking) sliderValue else position.coerceAtMost(
                        duration.coerceAtLeast(1L)
                    ).toFloat(),
                    onValueChange = { value ->
                        userSeeking = true
                        sliderValue = value
                        touch()
                    },
                    onValueChangeFinished = {
                        // 第 152 批：时长未知（duration 为 0 回退）时不执行越界 seek（滑杆已禁用，此处为双保险钳制）
                        val seekTarget = AudioPlaybackGuard.seekTargetMs(sliderValue.toLong(), duration, player.currentPosition)
                        if (AudioPlaybackGuard.isSeekEnabled(duration)) player.seekTo(seekTarget)
                        userSeeking = false
                        saveProgress()
                        touch()
                    },
                    valueRange = 0f..(duration.coerceAtLeast(1L)).toFloat(),
                    enabled = AudioPlaybackGuard.isSeekEnabled(duration),
                    // 第154批：滑杆状态描述报已播/总长（标准 Slider 只报百分比，读屏需时长数值）
                    modifier = Modifier.fillMaxWidth().semantics {
                        stateDescription = A11yLabels.playbackProgressLabel(
                            if (userSeeking) sliderValue.toLong() else position, duration
                        )
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // 第358批：滑杆拖动时主时间行与拖动气泡同值双报——以纯逻辑判定，拖动且气泡在显时主行让位（气泡为空时主行照常回显防无读数）
                    val showMainTime358 = ResponsiveLayout.showMainProgressWhileDragging(userSeeking, if (userSeeking) RemainingTime.format(sliderValue.toLong()) else "")
                    Text(
                        if (showMainTime358) RemainingTime.controlLine(if (userSeeking) sliderValue.toLong() else position, duration, longPressController.effectiveSpeed) else RemainingTime.format(sliderValue.toLong()),
                        color = Color.White,
                        fontSize = PlayerBarFontSize.spOf(playerBarFontSizeIndex).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).widthIn(min = ResponsiveLayout.minTimeTextWidthDp(ResponsiveLayout.MIN_TIME_TEXT_WIDTH_DP).dp).clickable { playerBarFontSizeIndex = PlayerBarFontSize.next(playerBarFontSizeIndex); progressStore.prefs.edit().putInt(PlayerBarFontSize.PREF_KEY, playerBarFontSizeIndex).apply(); hint = PlayerBarFontSize.label(playerBarFontSizeIndex); touch() }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = playerSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                        if (queueIds.size > 1) {
                            IconButton(
                                onClick = { switchItem(-1) },
                                enabled = currentIndex > 0
                            ) {
                                val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                                Icon(
                                    Icons.Filled.KeyboardArrowLeft,
                                    contentDescription = "上一个", modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) },
                                    tint = if (currentIndex > 0) Color.White else Color(0xFFE0E0E0)
                                )
                            }
                            IconButton(
                                onClick = { switchItem(1) },
                                enabled = currentIndex < queueIds.size - 1
                            ) {
                                val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                                Icon(
                                    Icons.Filled.KeyboardArrowRight,
                                    contentDescription = "下一个", modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) },
                                    tint = if (currentIndex < queueIds.size - 1) Color.White else Color(0xFFE0E0E0)
                                )
                            }
                        }
                        if (PictureInPictureSupport.shouldShowPipButton413((activity as? PlayerActivity)?.deviceSupportsPip() == true, isPlaying, hasVideoTrack)) {
                            TextButton(onClick = { (activity as? PlayerActivity)?.enterPipIfPlaying(); touch() }) {
                                Text("小窗", color = Color.White)
                            }
                        }
                        Box {
                            TextButton(onClick = {
                                openMenu366 = PlayerControlLayout.MENU_SPEED366
                                touch()
                            }, modifier = Modifier.semantics { stateDescription = PlaybackSpeed.buttonStateDescription526(speed, longPressBoosting) }) {
                                Text(
                                    // 第242批：加速中的倍速只由中央提示显示，底栏按钮仅显原倍速避免同值双显
                                    PlaybackSpeed.buttonText(speed, longPressBoosting),
                                    color = Color.White
                                )
                            }
                            DropdownMenu(
                                expanded = PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_SPEED366, openMenu366),
                                onDismissRequest = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_SPEED366, openMenu366) }
                            ) {
                                SPEEDS.forEach { value ->
                                    // 第394批：倍速菜单补无障碍选中态与单行省略（与轨道菜单第385批同口径）
                                    DropdownMenuItem(
                                        modifier = Modifier.semantics { stateDescription = SleepTimer.menuStateDescription394(value == speed) },
                                        text = {
                                            Text(
                                                PlaybackSpeed.menuText431(value, value == speed),
                                                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        },
                                        onClick = {
                                            speed = value
                                            progressStore.prefs.edit().putFloat(PlaybackSpeed.PREF_KEY, PlaybackSpeed.restore(value)).apply()
                                            player.setPlaybackSpeed(longPressController.onBaseSpeedChanged(value))
                                            openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_SPEED366, openMenu366)
                                            touch()
                                        }
                                    )
                                }
                            }
                        }
                        Box {
                            // 第562批：睡眠钮补开关态读屏（文案报剩余/关闭不变），与倍速钮526状态描述同分工
                            // 第566批：睡眠钮讲解名补参数归属「睡眠定时，<文案>」（562 状态描述不变），与设A/设B 同批收口
                            // 第572批：钮讲解名补真实剩余分钟尾缀（566 静态档位名为底，分钟档以 394 实算剩余尾缀还剩 N 分钟，562 状态不变）
                            TextButton(onClick = { openMenu366 = PlayerControlLayout.MENU_SLEEP366; touch() }, modifier = Modifier.semantics { contentDescription = SleepTimer.sleepButtonDescription572(sleepOption, SleepTimer.displayRemainingMs394(sleepDeadlineMs, sleepFrozenRemainingMs, player.isPlaying, System.currentTimeMillis())); stateDescription = AudioPlaybackGuard.sleepButtonStateDescription562(sleepOption) }) {
                                // 第394批：暂停中按钮剩余读冻结值（与恢复重建截止同源），播放中读墙钟截止剩余
                                Text(SleepTimer.buttonText(sleepOption, SleepTimer.displayRemainingMs394(sleepDeadlineMs, sleepFrozenRemainingMs, player.isPlaying, System.currentTimeMillis())), color = if (sleepOption != SleepTimer.OFF) Color(0xFFA8C7FA) else Color.White)
                            }
                            DropdownMenu(expanded = PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_SLEEP366, openMenu366), onDismissRequest = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_SLEEP366, openMenu366) }) {
                                SleepTimer.OPTIONS.forEach { value ->
                                    // 第394批：睡眠菜单补无障碍选中态与单行省略（与轨道菜单第385批同口径）
                                    DropdownMenuItem(
                                        modifier = Modifier.semantics { stateDescription = SleepTimer.menuStateDescription394(value == sleepOption) },
                                        text = { Text(SleepTimer.label(value) + if (value == sleepOption) "  ✓" else "", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                                        onClick = {
                                            sleepOption = value
                                            // 第127批：分钟档先记冻结剩余（暂停中设定不流逝）；播放中立即重建截止，暂停中待恢复播放再重建
                                            sleepFrozenRemainingMs = SleepTimer.initialRemainingMs(value)
                                            sleepDeadlineMs = if (SleepTimer.isTimedMinutes(value) && player.isPlaying) SleepTimer.resumeDeadlineMs(sleepFrozenRemainingMs, System.currentTimeMillis()) else 0L
                                            if (SleepTimer.isTimedMinutes(value) && player.isPlaying) { sleepFrozenRemainingMs = -1L }
                                            sleepWasPlaying = player.isPlaying
                                            openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_SLEEP366, openMenu366)
                                            // 第572批：选档回执分在播已计时与暂停待计时（127 冻结口径下暂停设定不流逝），不再仅回档位名
                                            hint = SleepTimer.sleepArmedHint572(value, player.isPlaying)
                                            touch()
                                        }
                                    )
                                }
                            }
                        }
                        TextButton(onClick = {
                            aspectIndex = VideoAspect.next(aspectIndex)
                            progressStore.prefs.edit().putInt(VideoAspect.PREF_KEY, aspectIndex).apply()
                            hint = VideoAspect.label(aspectIndex)
                            touch()
                        }) {
                            Text(VideoAspect.label(aspectIndex), color = if (aspectIndex != VideoAspect.DEFAULT_INDEX) Color(0xFFA8C7FA) else Color.White)
                        }
                        // 第566批：设A/设B 钮补讲解名与已设/未设状态（此前仅 tint 色差，读屏只播两字分不清点状态），可见文案与本体不变
                        TextButton(onClick = { setSegmentA() }, modifier = Modifier.semantics { contentDescription = VideoSegmentLoop.setPointDescription566(true, segAms >= 0L, segAms, ::formatPlayTime); stateDescription = VideoSegmentLoop.pointStateDescription566(segAms >= 0L) }) {
                            Text("设A", color = if (segAms >= 0L) Color(0xFFA8C7FA) else Color.White)
                        }
                        TextButton(onClick = { setSegmentB() }, modifier = Modifier.semantics { contentDescription = VideoSegmentLoop.setPointDescription566(false, segBms >= 0L, segBms, ::formatPlayTime); stateDescription = VideoSegmentLoop.pointStateDescription566(segBms >= 0L) }) {
                            Text("设B", color = if (segBms >= 0L) Color(0xFFA8C7FA) else Color.White)
                        }
                        TextButton(enabled = SubtitleToggle.isButtonEnabled(hasSubtitleTrack), modifier = Modifier.semantics { stateDescription = SubtitleToggle.subtitleToggleStateDescription465(subtitleEnabled) }, onClick = {
                            subtitleEnabled = SubtitleToggle.next(subtitleEnabled)
                            progressStore.prefs.edit().putBoolean(SubtitleToggle.PREF_KEY, subtitleEnabled).apply()
                            hint = SubtitleToggle.label(subtitleEnabled)
                            touch()
                        }) {
                            Text(SubtitleToggle.label(subtitleEnabled), color = if (!subtitleEnabled) Color(0xFFE0E0E0) else Color.White)
                        }
                        IconButton(onClick = { showSubtitleSearch = true; touch() }) {
                            Icon(Icons.Filled.Search, contentDescription = "搜索字幕台词", tint = if (externalSubtitleLoaded) Color.White else Color(0xFFE0E0E0))
                        }
                        Box {
                            // 第577批：延迟钮补读屏说明可调性（未加载外挂不可调时读屏可达），钮文案与禁用门不变
                            val delay490577 = currentSubtitleDelay
                            TextButton(enabled = SubtitleDelay.isAdjustable(SubtitleSourceMode.isDelayAdjustableExternalLoaded(externalSubtitleLoaded)), onClick = { openMenu366 = PlayerControlLayout.MENU_DELAY366; touch() }, modifier = Modifier.semantics { contentDescription = SubtitleDelay.delayButtonContentDescription577(delay490577, externalSubtitleLoaded) }) {
                                Text(SubtitleDelay.label(currentSubtitleDelay), color = if (currentSubtitleDelay != 0) Color(0xFFA8C7FA) else Color.White)
                            }
                            DropdownMenu(expanded = PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_DELAY366, openMenu366), onDismissRequest = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_DELAY366, openMenu366) }) {
                                // 第577批：端点行禁用（已达低端时减档行不可点，与 519 步进端点同口径）
                                DropdownMenuItem(enabled = SubtitleDelay.delayStepRowEnabled577(currentSubtitleDelay, -1), text = { Text(SubtitleDelay.label(SubtitleDelay.step(currentSubtitleDelay, -1)), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }, onClick = { applySubtitleDelay(-1); openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_DELAY366, openMenu366); touch() })
                                DropdownMenuItem(enabled = SubtitleDelay.delayStepRowEnabled577(currentSubtitleDelay, 1), text = { Text(SubtitleDelay.label(SubtitleDelay.step(currentSubtitleDelay, 1)), maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { applySubtitleDelay(1); openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_DELAY366, openMenu366); touch() })
                                DropdownMenuItem(text = { Text(SubtitleDelay.resetLabel(), maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { resetSubtitleDelay(); openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_DELAY366, openMenu366); touch() })
                            }
                        }
                        Box {
                            TextButton(enabled = MediaTracks.isTrackMenuOpenable385(currentTrackInfos), onClick = { openMenu366 = PlayerControlLayout.MENU_TRACK366; touch() }) {
                                Text(MediaTracks.trackButtonHint431(currentTrackInfos, subtitleSourceMode), color = if (MediaTracks.isTrackMenuEnabled(currentTrackInfos)) Color(0xFFA8C7FA) else Color(0xFFE0E0E0), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            DropdownMenu(expanded = PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_TRACK366, openMenu366), onDismissRequest = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_TRACK366, openMenu366) }) {
                                if (!MediaTracks.isTrackMenuEnabled(currentTrackInfos)) {
                                    DropdownMenuItem(text = { Text(MediaTracks.menuHint(currentTrackInfos)) }, onClick = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_TRACK366, openMenu366) })
                                } else {
                                    MediaTracks.audioTracks(currentTrackInfos).forEachIndexed { idx, tr ->
                                        DropdownMenuItem(modifier = Modifier.semantics { stateDescription = MediaTracks.trackMenuStateDescription385(tr.isSelected) }, text = { Text(MediaTracks.menuText518(tr, idx, tr.isSelected), maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { applyAudioTrackSelection(tr); openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_TRACK366, openMenu366); touch() })
                                    }
                                    MediaTracks.embeddedTextTracks(currentTrackInfos).forEachIndexed { idx, tr ->
                                        DropdownMenuItem(modifier = Modifier.semantics { stateDescription = MediaTracks.trackMenuStateDescription385(MediaTracks.embeddedTextMenuChecked(tr, subtitleSourceMode)) }, text = { Text(MediaTracks.menuText518(tr, idx, MediaTracks.embeddedTextMenuChecked(tr, subtitleSourceMode)), maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { applyTextTrackSelection(tr); openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_TRACK366, openMenu366); touch() })
                                    }
                                    if (externalSubtitleLoaded) {
                                        DropdownMenuItem(modifier = Modifier.semantics { stateDescription = MediaTracks.trackMenuStateDescription385(SubtitleSourceMode.isExternalActive(subtitleSourceMode)) }, text = { Text(MediaTracks.externalMenuText366(subtitleSourceMode), maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { applyExternalSubtitleSelection(); openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_TRACK366, openMenu366); touch() })
                                    }
                                    DropdownMenuItem(modifier = Modifier.semantics { stateDescription = MediaTracks.trackMenuStateDescription385(subtitleSourceMode == SubtitleSourceMode.MODE_NONE) }, text = { Text(MediaTracks.closeMenuText385(subtitleSourceMode), maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { applyTextTrackSelection(null); openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_TRACK366, openMenu366); touch() })
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { openMenu366 = PlayerControlLayout.MENU_BOTTOM_MORE366; touch() }) { Icon(Icons.Filled.MoreVert, contentDescription = "更多设置", tint = Color.White) }
                            DropdownMenu(expanded = PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_BOTTOM_MORE366, openMenu366), onDismissRequest = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_BOTTOM_MORE366, openMenu366) }) {
                                DropdownMenuItem(modifier = Modifier.semantics { stateDescription = QueueDrawerUi376.modeMenuState447(loopEnabled) }, text = { Text(QueueDrawerUi376.modeMenuText447(VideoLoop.label(loopEnabled), loopEnabled), maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = {
                                    openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_BOTTOM_MORE366, openMenu366)
                                    loopEnabled = VideoLoop.next(loopEnabled)
                                    if (loopEnabled) { autoNextEnabled = VideoAutoNext.autoNextAfterEnablingLoop(); progressStore.prefs.edit().putBoolean(VideoAutoNext.PREF_KEY, autoNextEnabled).apply() }
                                    player.repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                    progressStore.prefs.edit().putBoolean(VideoLoop.PREF_KEY, loopEnabled).apply()
                                    hint = VideoAutoNext.effectiveLabel(autoNextEnabled, loopEnabled); touch()
                                })
                                // 第566批：清除片段行补「清除片段，」动作讲解（行文案只报片段本身，读屏不知点击为清除），与设A/设B 同批收口
                                DropdownMenuItem(modifier = Modifier.semantics { contentDescription = VideoSegmentLoop.clearSegmentDescription566(segAms, segBms, ::formatPlayTime) }, text = { Text(VideoSegmentLoop.segmentLabel(segAms, segBms, ::formatPlayTime)) }, onClick = { openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_BOTTOM_MORE366, openMenu366); clearSegmentLoop(); hint = VideoSegmentLoop.segmentLabel(segAms, segBms, ::formatPlayTime); touch() })
                                DropdownMenuItem(text = { Text(SubtitleTextSize.label(subtitleTextSizeIndex)) }, onClick = {
                                    openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_BOTTOM_MORE366, openMenu366)
                                    subtitleTextSizeIndex = SubtitleTextSize.next(subtitleTextSizeIndex)
                                    progressStore.prefs.edit().putInt(SubtitleTextSize.PREF_KEY, subtitleTextSizeIndex).apply()
                                    hint = SubtitleTextSize.label(subtitleTextSizeIndex); touch()
                                })
                                DropdownMenuItem(text = { Text(OutroSkip.label(outroSkipIndex)) }, onClick = {
                                    openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_BOTTOM_MORE366, openMenu366)
                                    outroSkipIndex = OutroSkip.step(outroSkipIndex, 1)
                                    progressStore.prefs.edit().putInt(OutroSkip.PREF_KEY, outroSkipIndex).apply()
                                    hint = OutroSkip.label(outroSkipIndex); touch()
                                })
                                DropdownMenuItem(text = { Text(IntroSkip.label(introSkipIndex)) }, onClick = {
                                    openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_BOTTOM_MORE366, openMenu366)
                                    introSkipIndex = IntroSkip.step(introSkipIndex, 1)
                                    progressStore.prefs.edit().putInt(IntroSkip.PREF_KEY, introSkipIndex).apply()
                                    hint = IntroSkip.label(introSkipIndex); touch()
                                })
                                DropdownMenuItem(text = { Text(PlayerSettingRowHeight.label(settingRowHeightIndex)) }, onClick = {
                                    openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_BOTTOM_MORE366, openMenu366)
                                    settingRowHeightIndex = PlayerSettingRowHeight.next(settingRowHeightIndex)
                                    progressStore.prefs.edit().putInt(PlayerSettingRowHeight.PREF_KEY, settingRowHeightIndex).apply()
                                    hint = PlayerSettingRowHeight.label(settingRowHeightIndex); touch()
                                })
                                DropdownMenuItem(modifier = Modifier.semantics { stateDescription = QueueDrawerUi376.modeMenuState447(autoNextEnabled && !loopEnabled) }, text = { Text(QueueDrawerUi376.modeMenuText447(if (autoNextEnabled && !loopEnabled) VideoAutoNext.LABEL_ON else VideoAutoNext.LABEL_OFF, autoNextEnabled && !loopEnabled), maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = {
                                    openMenu366 = PlayerControlLayout.dismissMenu366(PlayerControlLayout.MENU_BOTTOM_MORE366, openMenu366)
                                    autoNextEnabled = !autoNextEnabled
                                    if (autoNextEnabled) { loopEnabled = VideoAutoNext.loopAfterEnablingAutoNext(); player.repeatMode = Player.REPEAT_MODE_OFF; progressStore.prefs.edit().putBoolean(VideoLoop.PREF_KEY, loopEnabled).apply() }
                                    progressStore.prefs.edit().putBoolean(VideoAutoNext.PREF_KEY, autoNextEnabled).apply()
                                    hint = VideoAutoNext.effectiveLabel(autoNextEnabled, loopEnabled); touch()
                                })
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showSubtitleSearch) {
        val cues = remember(showSubtitleSearch, currentIndex, subtitleSearchSeq) { loadExternalSubtitleCues() }
        val hasExternal = currentExternalSubtitlePath() != null
        val hits = remember(cues, subtitleSearchQuery) { SubtitleSearch.search(cues, subtitleSearchQuery) }
        AlertDialog(
            onDismissRequest = { showSubtitleSearch = false },
            title = { Text("搜索字幕台词") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!hasExternal || cues.isEmpty()) {
                        Text(if (isVault) "保险箱视频不加载外挂字幕，无法搜索。" else if (!hasExternal) "当前集未加载外挂字幕，无法搜索台词。" else SubtitleTextCodec.noCuesHint())
                    } else {
                        OutlinedTextField(value = subtitleSearchQuery, onValueChange = { subtitleSearchQuery = it }, label = { Text("台词关键词") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        val summary = SubtitleSearch.resultSummary(subtitleSearchQuery, hits.size, cues.size)
                        if (summary.isNotEmpty()) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        if (SubtitleSearch.normalizeKeyword(subtitleSearchQuery).isNotEmpty() && hits.isEmpty()) {
                            Text(SubtitleSearch.noResultLine532(subtitleSearchQuery))
                        } else if (hits.isNotEmpty()) {
                            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                                for (hit in hits) {
                                    TextButton(modifier = Modifier.semantics { contentDescription = SubtitleSearch.hitRowContentDescription532(SubtitleSearch.hitLine(hit)) }, onClick = {
                                        player.seekTo(player.currentMediaItemIndex, SubtitleSearch.seekTargetMs(hit, currentSubtitleDelay))
                                        player.play()
                                        showSubtitleSearch = false
                                        touch()
                                    }) { Text(SubtitleSearch.hitLine(hit), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSubtitleSearch = false }) { Text("关闭") } }
        )
    }

    if (subtitlePromptVideo != null) {
        val videoId = subtitlePromptVideo!!
        val candidates = subtitleByVideo[videoId].orEmpty()
        AlertDialog(
            onDismissRequest = { subtitlePromptVideo = null },
            title = { Text("发现同名字幕") },
            text = { Text("同目录发现 " + candidates.size + " 个同名字幕或歌词文件（.srt/.vtt/.lrc），是否加载？\n\n" + candidates.joinToString("\n") { it.substringAfterLast('/') }) },
            confirmButton = {
                TextButton(onClick = {
                    subtitlePromptVideo = null
                    val pos = player.currentPosition
                    val index = player.currentMediaItemIndex
                    externalSubtitleLoaded = true
                    subtitleSourceMode = SubtitleSourceMode.modeForExternalSelection()
                    player.setMediaItems(buildMediaItems(videoId), index, pos)
                    player.prepare()
                    player.play()
                }) { Text("加载字幕") }
            },
            dismissButton = { TextButton(onClick = { subtitlePromptVideo = null }) { Text("不加载") } }
        )
    }

    if (showScreenshotVaultTip) {
        AlertDialog(onDismissRequest = { showScreenshotVaultTip = false }, title = { Text("保险箱视频") }, text = { Text("为保护保险箱内容，只有本地视频才可截图保存到相册；保险箱中的视频禁止截图导出明文帧（可使用保险箱的导出功能导出整个文件）。") }, confirmButton = { TextButton(onClick = { showScreenshotVaultTip = false }) { Text("知道了") } })
    }

    if (showEpisodes) {
        AlertDialog(onDismissRequest = { showEpisodes = false }, title = { Text(QueueDrawerUi376.queueTitle543("选集", queueIds.size), modifier = Modifier.semantics { contentDescription = QueueDrawerUi376.queueTitleWithCurrent601("选集", queueIds.size, currentIndex) }) }, text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("选集字号", modifier = Modifier.weight(1f))
                    TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(episodeFontSizeIndex, EpisodeFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("选集字号", -1, EpisodeFontSize.label(episodeFontSizeIndex), ReaderPageLine.mangaStepIsMin519(episodeFontSizeIndex, EpisodeFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(episodeFontSizeIndex, EpisodeFontSize.LABELS.size)) }, onClick = { episodeFontSizeIndex = EpisodeFontSize.step(episodeFontSizeIndex, -1); progressStore.prefs.edit().putInt(EpisodeFontSize.PREF_KEY, episodeFontSizeIndex).apply() }) { Text("－") }
                    Text(EpisodeFontSize.label(episodeFontSizeIndex))
                    TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(episodeFontSizeIndex, EpisodeFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("选集字号", 1, EpisodeFontSize.label(episodeFontSizeIndex), ReaderPageLine.mangaStepIsMin519(episodeFontSizeIndex, EpisodeFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(episodeFontSizeIndex, EpisodeFontSize.LABELS.size)) }, onClick = { episodeFontSizeIndex = EpisodeFontSize.step(episodeFontSizeIndex, 1); progressStore.prefs.edit().putInt(EpisodeFontSize.PREF_KEY, episodeFontSizeIndex).apply() }) { Text("＋") }
                }
                val episodeListState522 = rememberLazyListState()
                LaunchedEffect(showEpisodes) { if (showEpisodes) { val t522 = QueueDrawerUi376.queueScrollTarget522(currentIndex, queueIds.size); if (t522 >= 0) episodeListState522.scrollToItem(t522) } }
                LazyColumn(state = episodeListState522, modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                    items(queueIds.indices.toList(), key = { it }) { idx ->
                        val isCurrent376 = idx == currentIndex
                        val epDur543 = QueueDrawerUi376.queueDurationText447(if (idx >= 0 && idx < player.currentTimeline.windowCount) player.currentTimeline.getWindow(idx, androidx.media3.common.Timeline.Window()).durationMs else 0L, !pendingQueueSync)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = QueueDrawerUi376.rowHighlightAlpha376(isCurrent376))).semantics { stateDescription = QueueDrawerUi376.queueRowStateDescription402(isCurrent376, isPlaying); contentDescription = QueueDrawerUi376.queueRowContentDescription543(idx, queueNames.getOrNull(idx) ?: keyOf(queueIds[idx]).substringAfterLast('/'), epDur543) }.clickable {
                            if (idx != currentIndex) switchItem(idx - currentIndex)
                            showEpisodes = false
                            touch()
                        }.padding(vertical = 8.dp)) {
                            Text((idx + 1).toString(), fontSize = EpisodeFontSize.spOf(episodeFontSizeIndex).sp, color = if (idx == currentIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(36.dp))
                            Text(queueNames.getOrNull(idx) ?: keyOf(queueIds[idx]).substringAfterLast('/'), fontSize = EpisodeFontSize.spOf(episodeFontSizeIndex).sp, color = if (idx == currentIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (epDur543.isNotEmpty()) Text(epDur543, fontSize = EpisodeFontSize.spOf(episodeFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val epMarker402 = QueueDrawerUi376.queueCurrentMarker402(isCurrent376, isPlaying)
                            if (epMarker402.isNotEmpty()) Text(epMarker402, fontSize = EpisodeFontSize.spOf(episodeFontSizeIndex).sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { showEpisodes = false }) { Text("关闭") } })
    }

    if (showQueue) {
        AlertDialog(onDismissRequest = { showQueue = false }, title = { Text(QueueDrawerUi376.queueTitle543("连播队列", queueIds.size), modifier = Modifier.semantics { contentDescription = QueueDrawerUi376.queueTitleWithCurrent601("连播队列", queueIds.size, currentIndex) }) }, text = {
            Column {
                if (!VideoQueue.canManage(queueIds.size)) {
                    Text(VideoQueue.emptyText(queueIds.size))
                } else {
                    val queueListState522 = rememberLazyListState()
                    LaunchedEffect(showQueue) { if (showQueue) { val t522 = QueueDrawerUi376.queueScrollTarget522(currentIndex, queueIds.size); if (t522 >= 0) queueListState522.scrollToItem(t522) } }
                    LazyColumn(state = queueListState522, modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(420, LocalConfiguration.current.screenHeightDp).dp)) {
                        items(queueIds.indices.toList(), key = { it }) { idx ->
                            val isQueueCurrent376 = idx == currentIndex
                            val epDurQ543 = QueueDrawerUi376.queueDurationText447(if (idx >= 0 && idx < player.currentTimeline.windowCount) player.currentTimeline.getWindow(idx, androidx.media3.common.Timeline.Window()).durationMs else 0L, !pendingQueueSync)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = QueueDrawerUi376.rowHighlightAlpha376(isQueueCurrent376))).semantics { stateDescription = QueueDrawerUi376.queueRowStateDescription402(isQueueCurrent376, isPlaying); contentDescription = QueueDrawerUi376.queueRowContentDescription543(idx, queueNames.getOrNull(idx) ?: keyOf(queueIds[idx]).substringAfterLast('/'), epDurQ543) }.padding(vertical = 6.dp)) {
                                Text((idx + 1).toString(), color = if (idx == currentIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(36.dp))
                                Text(queueNames.getOrNull(idx) ?: keyOf(queueIds[idx]).substringAfterLast('/'), color = if (idx == currentIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (epDurQ543.isNotEmpty()) Text(epDurQ543, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val qMarker402 = QueueDrawerUi376.queueCurrentMarker402(isQueueCurrent376, isPlaying)
                                if (qMarker402.isNotEmpty()) Text(qMarker402, color = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = { onQueueMove(idx, -1); touch() }, enabled = idx > 0) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = QueueDrawerUi376.queueActionContentDescription601("上移", idx, queueNames.getOrNull(idx) ?: keyOf(queueIds[idx]).substringAfterLast('/'), idx > 0, if (idx > 0) "" else "已是第一集"), tint = if (idx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant) }
                                IconButton(onClick = { onQueueMove(idx, 1); touch() }, enabled = idx < queueIds.size - 1) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = QueueDrawerUi376.queueActionContentDescription601("下移", idx, queueNames.getOrNull(idx) ?: keyOf(queueIds[idx]).substringAfterLast('/'), idx < queueIds.size - 1, if (idx < queueIds.size - 1) "" else "已是最后一集"), tint = if (idx < queueIds.size - 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant) }
                                IconButton(onClick = { onQueueRemove(idx); touch() }, enabled = queueIds.size > 1) { Icon(Icons.Filled.Delete, contentDescription = QueueDrawerUi376.queueActionContentDescription601("移除", idx, queueNames.getOrNull(idx) ?: keyOf(queueIds[idx]).substringAfterLast('/'), queueIds.size > 1, if (queueIds.size > 1) "" else "队列只有一集，不能移除"), tint = if (queueIds.size > 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                    }
                    TextButton(onClick = { onQueueClear(); touch() }) { Text("清空队列（只留当前集）") }
                }
            }
        }, confirmButton = { TextButton(onClick = { showQueue = false }) { Text("关闭") } })
    }

    if (showVideoBookmarks) {
        val bmKey = (if (isVault) "v:" else "f:") + queueIds.getOrElse(currentIndex) { ids[startIndex] }
        val list = remember(videoBookmarkSeq, showVideoBookmarks, currentIndex) { MediaLibrary.videoBookmarksOf(bmKey) }
        AlertDialog(onDismissRequest = { showVideoBookmarks = false }, title = { Text("时间书签（${list.size}）") }, text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("书签字号", modifier = Modifier.weight(1f))
                    TextButton(onClick = { videoBookmarkFontSizeIndex = VideoBookmarkFontSize.step(videoBookmarkFontSizeIndex, -1); progressStore.prefs.edit().putInt(VideoBookmarkFontSize.PREF_KEY, videoBookmarkFontSizeIndex).apply() }) { Text("－") }
                    Text(VideoBookmarkFontSize.label(videoBookmarkFontSizeIndex))
                    TextButton(onClick = { videoBookmarkFontSizeIndex = VideoBookmarkFontSize.step(videoBookmarkFontSizeIndex, 1); progressStore.prefs.edit().putInt(VideoBookmarkFontSize.PREF_KEY, videoBookmarkFontSizeIndex).apply() }) { Text("＋") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("书签行高", modifier = Modifier.weight(1f))
                    TextButton(onClick = { videoBookmarkRowHeightIndex = VideoBookmarkRowHeight.step(videoBookmarkRowHeightIndex, -1); progressStore.prefs.edit().putInt(VideoBookmarkRowHeight.PREF_KEY, videoBookmarkRowHeightIndex).apply() }) { Text("－") }
                    Text(VideoBookmarkRowHeight.label(videoBookmarkRowHeightIndex))
                    TextButton(onClick = { videoBookmarkRowHeightIndex = VideoBookmarkRowHeight.step(videoBookmarkRowHeightIndex, 1); progressStore.prefs.edit().putInt(VideoBookmarkRowHeight.PREF_KEY, videoBookmarkRowHeightIndex).apply() }) { Text("＋") }
                }
                if (list.isEmpty()) Text("暂无书签。点下方或顶栏书签按钮在当前位置添加。") else LazyColumn(modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                items(list, key = { it.positionMs }) { b ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = VideoBookmarkRowHeight.dpOf(videoBookmarkRowHeightIndex).dp).fillMaxWidth().padding(vertical = 8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(VideoBookmarks.formatTime(b.positionMs), style = MaterialTheme.typography.labelLarge, fontSize = VideoBookmarkFontSize.spOf(videoBookmarkFontSizeIndex).sp, modifier = Modifier.clickable { player.seekTo(b.positionMs.coerceAtLeast(0L)); showVideoBookmarks = false; touch() })
                            if (VideoBookmarkNote.summary(b.note).isNotEmpty()) Text(VideoBookmarkNote.summary(b.note), fontSize = VideoBookmarkFontSize.secondarySp(videoBookmarkFontSizeIndex).sp, color = Color(0xFFE0E0E0), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (VideoBookmarkNote.canEdit(bmKey)) TextButton(onClick = { editingVideoBookmark = b }) { Text("备注") }
                        TextButton(onClick = { MediaLibrary.removeVideoBookmark(bmKey, b); videoBookmarkSeq++ }) { Text("删除", color = Color.Red) }
                    }
                }
                }
            }
        }, confirmButton = {
            Row {
                TextButton(onClick = { videoBookmarkExportLauncher.launch("视频书签清单.txt") }) { Text("导出") }
                TextButton(onClick = { showVideoBookmarks = false }) { Text("关闭") }
            }
        })
    }

    if (editingVideoBookmark != null) {
        val target = editingVideoBookmark!!
        val bmKey = (if (isVault) "v:" else "f:") + queueIds.getOrElse(currentIndex) { ids[startIndex] }
        var noteText by remember(target.positionMs, target.note) { mutableStateOf(target.note) }
        AlertDialog(onDismissRequest = { editingVideoBookmark = null }, title = { Text("书签备注 · " + VideoBookmarks.formatTime(target.positionMs)) }, text = {
            OutlinedTextField(value = noteText, onValueChange = { noteText = it }, label = { Text("备注（200 字以内，空=清除）") }, modifier = Modifier.fillMaxWidth())
        }, confirmButton = {
            TextButton(onClick = { if (MediaLibrary.setVideoBookmarkNote(bmKey, target, noteText)) { videoBookmarkSeq++ }; editingVideoBookmark = null; touch() }) { Text("保存") }
        }, dismissButton = { TextButton(onClick = { editingVideoBookmark = null }) { Text("取消") } })
    }

    if (showGroups) {
        val key = (if (isVault) "v:" else "f:") + queueIds.getOrElse(currentIndex) { ids[startIndex] }
        GroupPickerDialog(
            type = MediaLibrary.TYPE_VIDEO,
            itemKey = key,
            itemTitle = queueNames.getOrNull(currentIndex) ?: "",
            onDismiss = { showGroups = false }
        )
    }
}

private fun speedLabel(value: Float): String = PlaybackSpeed.formatSpeedLabel(value)

private fun formatPlayTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}
