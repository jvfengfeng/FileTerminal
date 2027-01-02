/*
 * 保险箱界面：设置暗码 / 解锁 / 浏览 / 移入确认 / 预览。
 * 仅从文件管理器内的显式操作（移入保险箱）或搜索框暗码进入；窗口始终禁止截屏。
 */

package me.zhanghai.android.files.ui.vault

import me.zhanghai.android.files.vault.VaultUnlockError
import me.zhanghai.android.files.vault.VaultChangePasscodeResult
import me.zhanghai.android.files.vault.PasscodeChange
import me.zhanghai.android.files.vault.VaultIntegrity
import me.zhanghai.android.files.vault.VaultVerifyProgress
import me.zhanghai.android.files.vault.VaultRenameStatus
import me.zhanghai.android.files.vault.VaultNode
import me.zhanghai.android.files.filelist.RestoreStateRules
import me.zhanghai.android.files.vault.VaultManager
import me.zhanghai.android.files.reader.ImageDecodeRules
import me.zhanghai.android.files.viewer.text.TextEncodingRules
import me.zhanghai.android.files.vault.VaultBackupRules
import me.zhanghai.android.files.vault.VaultBatchOps
import me.zhanghai.android.files.vault.VaultBatchRename
import me.zhanghai.android.files.vault.VaultTags
import me.zhanghai.android.files.vault.VaultTagUi377
import me.zhanghai.android.files.vault.VaultImportCheck
import me.zhanghai.android.files.vault.VaultExportCheck
import me.zhanghai.android.files.library.FavoriteDirectories
import me.zhanghai.android.files.library.MediaSize
import me.zhanghai.android.files.library.LoadFeedback
import me.zhanghai.android.files.library.VaultFavoriteDirectories
import me.zhanghai.android.files.vault.IngestResult
import me.zhanghai.android.files.vault.IngestProgress
import me.zhanghai.android.files.vault.VaultSearch
import me.zhanghai.android.files.vault.SearchKeywordGuard
import me.zhanghai.android.files.vault.VaultTrash
import me.zhanghai.android.files.vault.VaultTrashReminder
import me.zhanghai.android.files.vault.VaultRowInfo
import me.zhanghai.android.files.vault.UnlockAuditLog
import me.zhanghai.android.files.util.ClipboardPasteRules
import me.zhanghai.android.files.vault.VaultSpaceAnalysis
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Search
import me.zhanghai.android.files.core.media.MediaFileClassifier
import me.zhanghai.android.files.core.media.OpenRouteGuard
import me.zhanghai.android.files.ui.player.PlayerActivity
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.hoverable
import me.zhanghai.android.files.ui.PointerInputPolicy
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import me.zhanghai.android.files.ui.ImeConfirmPolicy
import me.zhanghai.android.files.ui.VaultTaskGuard
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import me.zhanghai.android.files.library.DisplayScaleRules
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.app.AppActivity
import me.zhanghai.android.files.reader.BookLoader
import me.zhanghai.android.files.reader.MangaBooks
import me.zhanghai.android.files.ui.reader.MangaReaderActivity
import me.zhanghai.android.files.ui.media.GroupPickerDialog
import me.zhanghai.android.files.ui.media.FileHashDialog
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.library.TransientSelection
import me.zhanghai.android.files.library.DialogText
import me.zhanghai.android.files.library.TrashRules
import me.zhanghai.android.files.library.ResponsiveLayout
import me.zhanghai.android.files.library.A11yLabels
import me.zhanghai.android.files.ui.media.MediaLibraryActivity
import me.zhanghai.android.files.library.MediaScanner
import me.zhanghai.android.files.ui.reader.NovelReaderActivity
import me.zhanghai.android.files.ui.reader.PdfReaderActivity
import me.zhanghai.android.files.core.ui.AppTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class VaultActivity : AppActivity() {
    companion object {
        private const val EXTRA_PATHS = "vault_paths"
        private const val EXTRA_FROM_ENTRY = "vault_from_entry"

        fun createIntent(context: Context, paths: List<String>?, fromEntry: Boolean): Intent =
            Intent(context, VaultActivity::class.java).apply {
                if (paths != null) {
                    putStringArrayListExtra(EXTRA_PATHS, ArrayList(paths))
                }
                putExtra(EXTRA_FROM_ENTRY, fromEntry)
            }
    }

    override fun onStart() {
        super.onStart()
        VaultManager.onVaultUiStarted()
    }

    override fun onStop() {
        super.onStop()
        VaultManager.onVaultUiStopped()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val fromEntry = intent.getBooleanExtra(EXTRA_FROM_ENTRY, false)
        val incoming = intent.getStringArrayListExtra(EXTRA_PATHS)?.map { File(it) } ?: emptyList()
        setContent {
            AppTheme {
                VaultRoot(fromEntry = fromEntry, incomingFiles = incoming)
            }
        }
    }

}

@Composable
private fun VaultRoot(fromEntry: Boolean, incomingFiles: List<File>) {
    val activity = LocalContext.current as Activity
    val hasVault by VaultManager.hasVault.collectAsStateWithLifecycle()
    val unlocked by VaultManager.unlocked.collectAsStateWithLifecycle()
    val progress by VaultManager.progress.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // 从暗门进来但会话已锁（例如后台超时）：直接退出回表面身份
    if (fromEntry && !unlocked) {
        LaunchedEffect(Unit) {
            activity.finish()
        }
        return
    }

    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // B420 throttle countdown tick: recompute remaining seconds once per second only while the locked unlock screen shows a throttle error; attempt execution and audit unchanged
    var throttleTick420 by remember { mutableStateOf(0L) }
    var everUnlocked420 by remember { mutableStateOf(false) }
    LaunchedEffect(unlocked) {
        if (unlocked) everUnlocked420 = true
    }
    LaunchedEffect(error, unlocked) {
        while (!unlocked && me.zhanghai.android.files.vault.PasscodeInputRules.throttleTicking423(error, VaultManager.lastUnlockError.name, VaultManager.unlockRemainingSeconds())) {
            kotlinx.coroutines.delay(1000L)
            throttleTick420 = VaultManager.unlockRemainingSeconds()
            val refreshed420 = me.zhanghai.android.files.vault.PasscodeInputRules.appendFreeAttempts386(me.zhanghai.android.files.vault.PasscodeInputRules.unlockFailureLine(VaultManager.lastUnlockError.name, throttleTick420), VaultManager.unlockConsecutiveFailures(), VaultManager.unlockFreeFailureLimit())
            if (refreshed420 != error) {
                error = refreshed420
            }
            if (VaultManager.unlockRemainingSeconds() <= 0L) {
                error = null
                break
            }
        }
    }
    var ingestHandled by rememberSaveable { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            !hasVault -> SetupPasscodeScreen(
                busy = busy,
                error = error,
                onCreate = { passcode ->
                    if (!busy) {
                        scope.launch {
                            busy = true
                            error = null
                            val ok = withContext(Dispatchers.IO) {
                                try {
                                    VaultManager.createVault(passcode)
                                } catch (e: Exception) {
                                    false
                                }
                            }
                            busy = false
                            if (!ok) {
                                error = if (VaultManager.lastCreateOutOfMemory) {
                                    "设备可用内存不足，无法创建保险箱"
                                } else {
                                    "创建失败，请重试"
                                }
                            }
                        }
                    }
                }
            )

            !unlocked -> UnlockScreen(
                busy = busy,
                error = error,
                wasUnlockedSession420 = everUnlocked420,
                onUnlock = { passcode ->
                    if (!busy) {
                        scope.launch {
                            busy = true
                            error = null
                            val ok = withContext(Dispatchers.IO) {
                                try {
                                    VaultManager.unlock(passcode)
                                } catch (e: Exception) {
                                    false
                                }
                            }
                            busy = false
                            if (!ok) {
                                // 第363批：解锁失败收口单句——节流时不再拼暗码不正确同义双报，余文案原样（节流秒数与审计口径不变）
                                error = me.zhanghai.android.files.vault.PasscodeInputRules.appendFreeAttempts386(me.zhanghai.android.files.vault.PasscodeInputRules.unlockFailureLine(VaultManager.lastUnlockError.name, VaultManager.unlockRemainingSeconds()), VaultManager.unlockConsecutiveFailures(), VaultManager.unlockFreeFailureLimit())
                            }
                        }
                    }
                }
            )

            else -> VaultBrowserScreen(
                pendingFiles = if (ingestHandled) emptyList() else incomingFiles,
                onPendingConsumed = { ingestHandled = true },
                progress = progress,
                onExit = { activity.finish() }
            )
        }
    }
}

// ---------------- 设置暗码 ----------------

@Composable
private fun SetupPasscodeScreen(busy: Boolean, error: String?, onCreate: (String) -> Unit) {
    var passcode by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val valid = VaultManager.isValidPasscode(passcode) && passcode == confirm

    Column(
        modifier = Modifier
            .fillMaxSize()
            // 第188批：键盘让位——滚动列加 imePadding，键盘弹出时底部按钮不被遮（与 Manifest adjustResize 双保险，收起后自动回落无残留空白）
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Icon(
            Icons.Filled.Lock,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text("设置保险箱暗码", style = MaterialTheme.typography.headlineSmall)
        Text(
            "暗码同时用于在文件管理器搜索框里进入保险箱，请设置只有你知道的字符；纯数字暗码容易被快速破解，尽量混入字母或符号。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = passcode,
            onValueChange = { if (me.zhanghai.android.files.vault.PasscodeInputRules.acceptsChange(passcode, it)) passcode = it },
            label = { Text("暗码") },
            singleLine = true,
            enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
            visualTransformation = if (visible) androidx.compose.ui.text.input.VisualTransformation.None
            else PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = confirm,
            onValueChange = { if (me.zhanghai.android.files.vault.PasscodeInputRules.acceptsChange(confirm, it)) confirm = it },
            label = { Text("再输入一次") },
            singleLine = true,
            enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (valid && !busy) onCreate(passcode) }),
            visualTransformation = if (visible) androidx.compose.ui.text.input.VisualTransformation.None
            else PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        // 第268批：长度提示单一口径——不足 6 位时在字段下方以错误色单行提示（与创建按钮禁用态同义但不复述说明段）
        if (!VaultManager.isValidPasscode(passcode) && passcode.isNotEmpty()) {
            Text("暗码至少 6 位", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = visible, onCheckedChange = { visible = it }, enabled = !busy, modifier = Modifier.semantics { stateDescription = A11yLabels.switchStateLabel("显示暗码", visible) })
            Spacer(Modifier.width(12.dp))
            Text("显示暗码")
        }
        if (VaultRowInfo.unlockErrorText333(error).isNotEmpty()) {
            // 第333批：长错误提示两行省略加宽上限，长串不撑出屏外挤压下方按钮（错误文案与节流口径不变）
            // 第580批：创建屏错误行补整行读屏（未截断，与解锁屏556同口径），可见截断不变
            Text(me.zhanghai.android.files.vault.PasscodeInputRules.errorEllipsisText423(error), color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 560.dp).semantics { contentDescription = me.zhanghai.android.files.vault.PasscodeInputRules.errorContentDescription556(error) })
        }
        Card(
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Text(
                "请牢记暗码：没有找回功能，忘记暗码后保险箱内的数据将永久无法恢复；卸载应用或清除应用数据也会永久丢失保险箱内容。",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
        Button(
            onClick = { onCreate(passcode) },
            enabled = valid && !busy,
            // 第580批：创建钮禁用原因读屏（ busy、不足下限、两次不一致三闸同源报具体原因，与501及530同分工）
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = me.zhanghai.android.files.vault.PasscodeInputRules.createButtonStateDescription580(VaultManager.isValidPasscode(passcode), passcode == confirm, busy) }
        ) {
            if (busy) {
                CircularProgressIndicator(
                    // 第580批：内嵌忙碌圈讲解名（正在创建），与钮文案同词不另报进度
                    modifier = Modifier.size(18.dp).semantics { contentDescription = me.zhanghai.android.files.vault.PasscodeInputRules.busyIndicatorContentDescription580(true) },
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(if (busy) "正在创建…" else "创建保险箱")
        }
    }
}

// ---------------- 解锁 ----------------

@Composable
private fun UnlockScreen(busy: Boolean, error: String?, wasUnlockedSession420: Boolean = false, onUnlock: (String) -> Unit) {
    var passcode by remember { mutableStateOf("") }
    // 第580批：解锁字段显隐切换态（与创建屏同口径，默认遮罩，显隐不改变粘贴拒绝与下限）
    var unlockVisible580 by remember { mutableStateOf(false) }
    // 第363批：本轮提交在途标记（键盘 Done 与解锁按钮共用同一闸，双入口连按只提交一次；busy 落回 false 时由下方 LaunchedEffect 清标记）
    var unlockInFlight363 by remember { mutableStateOf(false) }
    // 第501批：节流剩余状态声明在可用性之前——本地每秒刷新与 VaultManager 真实剩余同步，节流期按钮禁用不矛盾
    var throttleRemaining501 by remember { mutableStateOf(VaultManager.unlockRemainingSeconds()) }
    LaunchedEffect(Unit) {
        while (true) {
            throttleRemaining501 = VaultManager.unlockRemainingSeconds()
            delay(1000L)
        }
    }
    val canSubmitUnlock363 = me.zhanghai.android.files.vault.PasscodeInputRules.canSubmitUnlock501(passcode.isEmpty(), busy, unlockInFlight363, throttleRemaining501)
    fun dispatchUnlock363() {
        if (canSubmitUnlock363) {
            unlockInFlight363 = true
            onUnlock(passcode)
        }
    }
    LaunchedEffect(busy) {
        if (!busy) unlockInFlight363 = false
    }
    // 第501批：真实失败结算才清框；节流倒计时每秒刷新错误行（上次错误非空仍处节流）不再连带清掉正在输入的下一轮暗码（修输入冲突）
    var lastError501 by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(error) {
        val tick501 = !lastError501.isNullOrBlank() && me.zhanghai.android.files.vault.PasscodeInputRules.isThrottleError423(VaultManager.lastUnlockError.name)
        if (me.zhanghai.android.files.vault.PasscodeInputRules.shouldClearPasscodeOnError501(tick501, !error.isNullOrBlank())) {
            passcode = ""
        }
        lastError501 = error
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            // 第188批：键盘让位——滚动列加 imePadding，键盘弹出时底部按钮不被遮（与 Manifest adjustResize 双保险，收起后自动回落无残留空白）
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        // 第501批：标题唯一承载锁定原因（自动上锁时标题即明示），不再另起一行重复自动上锁提示（修重复显示）
        Text(me.zhanghai.android.files.vault.PasscodeInputRules.lockedTitle501(wasUnlockedSession420), style = MaterialTheme.typography.headlineSmall)
        Text(me.zhanghai.android.files.vault.PasscodeInputRules.unlockIntroLine386(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = passcode,
            onValueChange = { if (me.zhanghai.android.files.vault.PasscodeInputRules.acceptsChange(passcode, it)) passcode = it },
            label = { Text("暗码") },
            singleLine = true,
            enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { dispatchUnlock363() }),
            // 第580批：解锁字段按显隐切换遮罩（与创建屏视觉变换同口径）
            visualTransformation = if (me.zhanghai.android.files.vault.PasscodeInputRules.unlockFieldPlain580(unlockVisible580)) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        // 第580批：解锁屏补显示暗码开关（与创建屏同一行形态与读屏口径，忙碌时禁用）
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = unlockVisible580, onCheckedChange = { unlockVisible580 = it }, enabled = !busy, modifier = Modifier.semantics { stateDescription = A11yLabels.switchStateLabel("显示暗码", unlockVisible580) })
            Spacer(Modifier.width(12.dp))
            Text("显示暗码")
        }
        val unlockErrorName556 = VaultManager.lastUnlockError.name
        val errKind423 = me.zhanghai.android.files.vault.PasscodeInputRules.errorLineKind423(unlockErrorName556)
        // 第556批：节流错误行以每秒刷新的实时剩余重算（结算时冻结的旧秒数与按钮状态描述打架）；非节流错误原样
        val liveError556 = me.zhanghai.android.files.vault.PasscodeInputRules.liveErrorLine556(error, unlockErrorName556, throttleRemaining501)
        // 第501批：错误槽固定占位一行高——无错误时以等高空行占位，错误出现/消失不再推挤输入框与按钮（修布局跳动）；
        // 错误与清空提示互斥渲染（清空提示仅在非错误错后空框时显示，错误行在屏时不再同帧双行）
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp)) {
            if (VaultRowInfo.unlockErrorText333(liveError556).isNotEmpty()) {
                // B423: throttle (waiting) in secondary color, wrong vs fatal in error color; fatal copy stays single line via pure ellipsis gate
                val errColor423 = if (errKind423 == "throttle") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                // 第556批：可见行仍走 40 字截断（423批），读屏 contentDescription 用未截断整行（尾部秒数/剩余次数不丢）
                Text(me.zhanghai.android.files.vault.PasscodeInputRules.errorEllipsisText423(liveError556), color = errColor423, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 560.dp).semantics { contentDescription = me.zhanghai.android.files.vault.PasscodeInputRules.errorContentDescription556(liveError556) })
            }
            // 第501批：原「暗码已在输入框清空」行与错误行同帧双显（同义重复且推高布局），错误句本身即含重新输入语义，故合并去掉该行，仅错误行承载（correctedFieldVisible423 纯逻辑保留兼容）
        }
        Button(
            onClick = { dispatchUnlock363() },
            enabled = canSubmitUnlock363,
            // 第386批：解锁按钮无障碍状态——禁用原因（空码请输入暗码、忙碌正在解锁、可提交可点击）由纯逻辑单报，按钮视觉禁用态（灰）不变
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = me.zhanghai.android.files.vault.PasscodeInputRules.unlockButtonState501(passcode.isEmpty(), busy, unlockInFlight363, throttleRemaining501) }
        ) {
            if (busy) {
                CircularProgressIndicator(
                    // 第580批：内嵌忙碌圈讲解名（正在解锁），与钮文案同词
                    modifier = Modifier.size(18.dp).semantics { contentDescription = me.zhanghai.android.files.vault.PasscodeInputRules.busyIndicatorContentDescription580(false) },
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(if (busy) "正在解锁…" else "解锁")
        }
    }
}

// ---------------- 浏览 ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultBrowserScreen(
    pendingFiles: List<File>,
    onPendingConsumed: () -> Unit,
    progress: IngestProgress?,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val version by VaultManager.version.collectAsStateWithLifecycle()
    val unlocked by VaultManager.unlocked.collectAsStateWithLifecycle()
    var currentDirId by rememberSaveable { mutableStateOf<String?>(null) }
    var previewNodeId by rememberSaveable { mutableStateOf<String?>(null) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameNode by remember { mutableStateOf<VaultNode?>(null) }
    var hashNode by remember { mutableStateOf<VaultNode?>(null) }
    var moveNodes by remember { mutableStateOf<List<VaultNode>>(emptyList()) }
    var deleteNode by remember { mutableStateOf<VaultNode?>(null) }
    var confirmIngest by remember { mutableStateOf(pendingFiles.isNotEmpty()) }
    var ingestStrategy by remember { mutableStateOf(VaultImportCheck.Strategy.AUTO_RENAME) }
    var groupPickerType by remember { mutableStateOf<String?>(null) }
    var groupPickerNode by remember { mutableStateOf<VaultNode?>(null) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    // 第123批：保险箱搜索态改 remember（不再 rememberSaveable）——lock 时 VaultBrowserScreen 经 UnlockScreen 门控卸载，rememberSaveable 会把搜索词经系统 Bundle 带出锁定态、解锁后恢复旧词；改 remember 后卸载即丢，旋转由竖屏锁定兜底无损
    var showSearch by remember { mutableStateOf(false) }
    var showChangePasscode by remember { mutableStateOf(false) }
    var showVerify by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var showBatchExportConfirm by remember { mutableStateOf(false) }
    var showBatchRename by remember { mutableStateOf(false) }
    var showBatchTagEdit by remember { mutableStateOf(false) }
    var singleTagEditNodeId by remember { mutableStateOf<String?>(null) }
    var batchTagAddText by remember { mutableStateOf("") }
    var batchTagRemoveText by remember { mutableStateOf("") }
    var batchTagNoteText by remember { mutableStateOf("") }
    var batchTagEditNote by remember { mutableStateOf(false) }
    var showVaultFavorites by remember { mutableStateOf(false) }
    var favSeq by remember { mutableStateOf(0) }
    var batchRenamePrefix by remember { mutableStateOf("") }
    var batchRenameSuffix by remember { mutableStateOf("") }
    var batchRenameFind by remember { mutableStateOf("") }
    var batchRenameReplace by remember { mutableStateOf("") }
    var batchRenameSeqEnabled by remember { mutableStateOf(false) }
    var batchRenameSeqStart by remember { mutableStateOf("1") }
    var batchRenameSeqWidth by remember { mutableStateOf("2") }
    var batchBusyText by remember { mutableStateOf<String?>(null) }
    var batchBusyDone by remember { mutableStateOf(0) }
    var batchBusyTotal by remember { mutableStateOf(0) }
    var backupBusyDone by remember { mutableStateOf(0L) }
    var backupBusyTotal by remember { mutableStateOf(0L) }
    var backupCancelling by remember { mutableStateOf(false) }
    var exportStrategy by remember { mutableStateOf(VaultExportCheck.Strategy.AUTO_RENAME) }
    var searchQuery by remember { mutableStateOf(SearchKeywordGuard.cleared()) }
    // 第188批：搜索框字段态（含组合 composition）；组合中只更新字段不触发过滤，上屏后才提交为搜索词
    var searchFieldValue by remember { mutableStateOf(TextFieldValue()) }
    var showBackupConfirm by remember { mutableStateOf(false) }
    var backupBusyText by remember { mutableStateOf<String?>(null) }
    var batchCancelRequested by remember { mutableStateOf(false) }
    var batchCancelling by remember { mutableStateOf(false) }
    var backupCancelRequested by remember { mutableStateOf(false) }
    var pendingImportFile by remember { mutableStateOf<File?>(null) }
    var pendingImportManifest by remember { mutableStateOf<VaultBackupRules.Manifest?>(null) }
    var pendingImportName by remember { mutableStateOf("") }
    var showImportConfirm by remember { mutableStateOf(false) }
    var showRollbackDeleteConfirm by remember { mutableStateOf(false) }
    var showTrash by remember { mutableStateOf(false) }
    var showUnlockLog by remember { mutableStateOf(false) }
    var showSpaceAnalysis by remember { mutableStateOf(false) }
    var spaceSeq by remember { mutableStateOf(0) }
    var unlockLogSeq by remember { mutableStateOf(0) }
    var confirmClearUnlockLog by remember { mutableStateOf(false) }
    var trashSeq by remember { mutableStateOf(0) }
    var purgeTrashNode by remember { mutableStateOf<VaultNode?>(null) }
    var confirmEmptyTrash by remember { mutableStateOf(false) }
    var confirmPurgeExpired by remember { mutableStateOf(false) }
    var rollbackDirForDelete by remember { mutableStateOf<File?>(null) }


    // 加密备份导入选取：系统文件选择器（不申请存储权限）；选中后先校验再滚确认框
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // 第 111 批：校验/导出/导入互斥，运行中再次选文件直接拒绝（不覆盖 backupCancelRequested/进度状态）
        if (!VaultTaskGuard.canValidateBackup(backupBusyText)) return@rememberLauncherForActivityResult
        // 第382批：校验与导入均无字节回调，此前同一 busy 状态残留上次导出的 done/total，
        // 校验期 fraction 会沿用旧值误显百分比；开工前统一清零走不确定型进度条
        backupBusyDone = 0L; backupBusyTotal = 0L
        backupBusyText = "正在校验备份完整性…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val srcFile = copyUriToCache(context, uri)
                    if (srcFile == null) {
                        VaultManager.BackupImportResult.Failed("无法读取所选文件")
                    } else {
                        pendingImportFile = srcFile
                        val v = VaultManager.validateBackupZip(srcFile) { backupCancelRequested }
                        pendingImportName = srcFile.name
                        v
                    }
                } catch (e: Exception) {
                    VaultManager.BackupImportResult.Failed("校验备份失败：${e.message ?: "未知错误"}")
                }
            }
            backupBusyText = null
            when (result) {
                is VaultManager.BackupImportResult.Validated -> {
                    pendingImportManifest = result.manifest
                    showImportConfirm = true
                }
                is VaultManager.BackupImportResult.Failed -> {
                    // 第221批：校验失败时待确认副本一并删除（原仅清引用，密文副本留 cache 至手动清缓存；不删源备份文件）
                    pendingImportFile?.let { f -> runCatching { f.delete() } }
                    pendingImportFile = null
                    // B437：校验期取消经 Failed 回传，用户点取消后补「已取消校验」反馈而非静默消失
                    snackbarHostState.showSnackbar(if (backupCancelRequested) VaultBackupRules.backupCancelledText437("validate") else VaultBackupRules.displayFailure341(result.message))
                }
            }
        }
    }

    fun startBackupExport() {
        // 第 111 批：备份导出重复启动防护（与校验共用同一 busy 状态，避免并发写同一目标 zip/tmp 快照互相覆盖）
        if (!VaultTaskGuard.canStartBackupExport(backupBusyText)) return
        backupCancelRequested = false; backupCancelling = false; backupBusyDone = 0L; backupBusyTotal = 0L
        backupBusyText = "正在导出加密备份…"
        scope.launch {
            val destDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
            // 第164批：同秒连点两次导出的文件名时间戳相同会直接覆盖上一份备份，先解析空位名再导出。
            val desiredName = "FileTerminal-vault-backup-$stamp.zip"
            val fileName = VaultBackupRules.uniqueBackupFileName(desiredName) { candidate -> java.io.File(destDir, candidate).exists() }
            val result = withContext(Dispatchers.IO) {
                VaultManager.exportEncryptedBackup(destDir, fileName, onProgress = { prog ->
                    scope.launch(Dispatchers.Main) {
                        backupBusyDone = prog.doneBytes; backupBusyTotal = prog.totalBytes; backupBusyText = LoadFeedback.backupProgressText341(prog.currentName)
                    }
                }) { backupCancelRequested }
            }
            backupBusyText = null
            when (result) {
                is VaultManager.BackupExportResult.Success -> snackbarHostState.showSnackbar(VaultBackupRules.exportSuccessText508(result.file.name, result.fileCount, result.totalBytes))
                is VaultManager.BackupExportResult.Failed -> snackbarHostState.showSnackbar(VaultBackupRules.displayFailure341(result.message))
                VaultManager.BackupExportResult.Cancelled -> snackbarHostState.showSnackbar(VaultBackupRules.backupCancelledText437("export"))
            }
        }
    }

    BackHandler {
        if (showSearch) {
            showSearch = false
            searchQuery = SearchKeywordGuard.cleared(); searchFieldValue = TextFieldValue()
        } else if (selectionMode) {
            selectionMode = false
            selectedIds = emptySet()
        } else if (currentDirId != null) {
            currentDirId = VaultManager.path(currentDirId).dropLast(1).lastOrNull()?.id
        } else {
            onExit()
        }
    }

    val children = remember(version, currentDirId) { VaultManager.listChildren(currentDirId) }
    // Batch113: directory child counts once per version (was listChildren per visible row during bind/scroll)
    val childCounts = remember(version, currentDirId) {
        VaultRowInfo.childCountsOf(children.filter { it.isDirectory }.map { it.id to VaultManager.listChildren(it.id).size })
    }
    // 保险箱内搜索结果：仅解锁后基于内存索引计算（VaultBrowserScreen 只在已解锁时渲染），
    // 查询变化或索引变化时重算；搜索界面关闭后结果随分支销毁，不向外泄露任何文件名
    val searchHits = remember(showSearch, searchQuery, version) {
        if (showSearch) VaultSearch.search(VaultManager.listAllNodes(), VaultSearch.normalizeKeyword(searchQuery)) else emptyList()
    }
    // 第143批：命中总数与 searchHits 同一 remember 键同步计算（截断提示用），避免界面正文每次重组重复遍历索引
    val searchMatchCount = remember(showSearch, searchQuery, version) {
        if (showSearch) VaultSearch.countMatches(VaultManager.listAllNodes(), searchQuery) else 0
    }
    val selectedNodes = children.filter { it.id in selectedIds }
    val selectedHasMedia = remember(version, selectedNodes) {
        selectedNodes.any { vaultNodeMediaType(it) != null }
    }
    val trail = remember(version, currentDirId) { VaultManager.path(currentDirId) }
    val title = trail.lastOrNull()?.name ?: "保险箱"
    val previewNode = previewNodeId?.let { findNode(it) }

    // 切换目录或列表变化后，退出多选并清理已不存在的选中项
    LaunchedEffect(currentDirId) {
        selectionMode = false
        selectedIds = emptySet()
    }
    // 第 162 批：进程重建恢复后先校验恢复的目录与多选是否仍存活。currentDirId 在上锁/节点删除后
    // 可能指向已不存在的目录，children 为空时 trail/title 回落根而 currentDirId 仍非空致返回栈错乱；
    // 多选 ids 同理可能含已删节点。存活目录集合由内存索引算出，校验失败回落根并关闭多选。
    LaunchedEffect(version, unlocked) {
        if (!unlocked) return@LaunchedEffect
        val aliveDirIds = VaultManager.listAllNodes().filter { it.isDirectory }.map { it.id }.toSet()
        val restoredDir = RestoreStateRules.restoreVaultDirId(currentDirId, aliveDirIds)
        if (restoredDir != currentDirId) {
            currentDirId = restoredDir
        }
    }
    LaunchedEffect(version, children, selectionMode, selectedIds) {
        if (selectedIds.isEmpty() && !selectionMode) return@LaunchedEffect
        val aliveIds = children.map { it.id }.toSet()
        val restored = RestoreStateRules.restoreVaultSelection(selectedIds, aliveIds)
        if (restored.first != selectedIds || restored.second != selectionMode) {
            selectedIds = restored.first
            selectionMode = restored.second
        }
    }
    // 第123批：锁定（unlocked 变 false）时清搜索词，防止已保存状态在解锁后恢复保险箱搜索词
    LaunchedEffect(unlocked) {
        if (!unlocked) {
            searchQuery = SearchKeywordGuard.clearedOnLock(MediaLibrary.SCOPE_VAULT, unlocked, searchQuery)
            searchFieldValue = TextFieldValue(SearchKeywordGuard.clearedOnLock(MediaLibrary.SCOPE_VAULT, unlocked, searchQuery))
            showSearch = false
        }
    }
    LaunchedEffect(version, children) {
        if (selectedIds.isNotEmpty()) {
            val alive = children.map { it.id }.toSet()
            val pruned = TransientSelection.pruned(selectedIds, alive)
            if (pruned.size != selectedIds.size) {
                selectedIds = pruned
                if (!TransientSelection.isActive(pruned)) selectionMode = false
            }
        }
    }

    if (previewNode != null) {
        PreviewScreen(node = previewNode, onBack = { previewNodeId = null })
        return
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (selectionMode) VaultRowInfo.selectionCountLine368(selectedNodes.size) else title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        // 容量统计只在解锁后的浏览器界面计算（VaultManager.stats 对锁定/无索引返回 null，界面不显数字）
                        val stats = remember(version) { VaultManager.stats() }
                        // 第353批：顶栏双行在大字体下溢出64dp容器，副行改走归一字号显隐纯逻辑（容量改由空间分析对话框同源可达），主行仍单行省略
                        if (!selectionMode && currentDirId == null && stats != null && DisplayScaleRules.topBarSubtitleVisible353(LocalDensity.current.fontScale, true)) {
                            // 第246批：搜索态统计行只报占用量（计数交命中行），非搜索态保留全量计数行
                            Text(
                                if (showSearch) VaultRowInfo.statsLineWithoutCounts(formatSize(stats.plaintextBytes), formatSize(stats.ciphertextBytes))
                                else "${stats.folderCount} 个文件夹，${stats.fileCount} 个文件 · 明文 ${formatSize(stats.plaintextBytes)} · 密文 ${formatSize(stats.ciphertextBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                // 第353批：副行补单行省略兜底，大字体临界下不折行撑高顶栏（显隐由上行纯逻辑控制）
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        when {
                            showSearch -> {
                                showSearch = false
                                searchQuery = SearchKeywordGuard.cleared(); searchFieldValue = TextFieldValue()
                            }
                            selectionMode -> {
                                selectionMode = false
                                selectedIds = emptySet()
                            }
                            currentDirId != null ->
                                currentDirId = VaultManager.path(currentDirId).dropLast(1).lastOrNull()?.id
                            else -> onExit()
                        }
                    }) {
                        if (selectionMode) {
                            Icon(Icons.Filled.Close, contentDescription = "退出多选")
                        } else {
                            val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                            Icon(Icons.Filled.ArrowBack, contentDescription = "返回", modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) })
                        }
                    }
                },
                actions = {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    if (selectionMode) {
                        // 第122批：全选判定走纯函数（可见=当前 children 且无筛选叠加；搜索结果列表不走本栏全选），与 selectAll 并集口径同源，避免计数与实际选中大小在 selectedIds 含失效 id 时不一致（pruned 后 selectedNodes.size==children.size 才算全选）
                        val allSelected = TransientSelection.isAllSelected(selectedIds, children.map { it.id })
                        TextButton(onClick = {
                            selectedIds = if (allSelected) emptySet() else TransientSelection.selectAll(selectedIds, children.map { it.id })
                        }) {
                            // 第259批：全选入口文案走纯逻辑统一口径（已全选显取消语义、未全选显全选），与多选计数显隐同源
                            Text(TransientSelection.selectAllLabel(allSelected))
                        }
                        IconButton(
                            enabled = selectedHasMedia,
                            onClick = {
                                val result = addVaultNodesToMediaLibrary(selectedNodes)
                                if (result.added + result.alreadyPresent > 0) {
                                    selectionMode = false
                                    selectedIds = emptySet()
                                }
                                scope.launch { snackbarHostState.showSnackbar(result.message()) }
                            }
                        ) {
                            Icon(Icons.Filled.LibraryAdd, contentDescription = "加入媒体库")
                        }
                        TextButton(
                            enabled = selectedNodes.isNotEmpty(),
                            onClick = { moveNodes = selectedNodes }
                        ) {
                            Text("移动到…")
                        }
                        var batchMoreOpen by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { batchMoreOpen = true }, enabled = selectedNodes.isNotEmpty()) { Icon(Icons.Filled.MoreVert, contentDescription = "批量更多") }
                            DropdownMenu(expanded = batchMoreOpen, onDismissRequest = { batchMoreOpen = false }) {
                                DropdownMenuItem(text = { Text("批量重命名") }, onClick = { batchMoreOpen = false; showBatchRename = true })
                                DropdownMenuItem(text = { Text("标签/备注") }, onClick = { batchMoreOpen = false; showBatchTagEdit = true })
                            }
                        }
                        IconButton(
                            enabled = selectedNodes.isNotEmpty(),
                            onClick = { showBatchExportConfirm = true }
                        ) { Icon(Icons.Filled.Download, contentDescription = "批量导出") }
                        if (VaultRowInfo.hasDangerousSelectionAction368(selectedNodes.size)) {
                            // 第368批：导出与删除分簇——删除为危险动作，两钮间加竖分隔避免同排混淆误点
                            VerticalDivider(modifier = Modifier.height(24.dp))
                        }
                        IconButton(
                            enabled = selectedNodes.isNotEmpty(),
                            onClick = { showBatchDeleteConfirm = true }
                        ) { Icon(Icons.Filled.Delete, contentDescription = "批量删除", tint = MaterialTheme.colorScheme.error) }
                    } else {
                        IconButton(onClick = { showSearch = !showSearch; if (!showSearch) searchQuery = SearchKeywordGuard.cleared(); searchFieldValue = TextFieldValue() }) {
                            Icon(Icons.Filled.Search, contentDescription = "在保险箱内搜索")
                        }
                        IconButton(onClick = { showNewFolderDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = "新建文件夹")
                        }
                        IconButton(onClick = {
                            context.startActivity(
                                MediaLibraryActivity.createIntent(
                                    context, MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT
                                )
                            )
                        }) {
                            Icon(Icons.Filled.LibraryAdd, contentDescription = "媒体库")
                        }
                        IconButton(onClick = {
                            VaultManager.lock()
                            onExit()
                        }) {
                            Icon(Icons.Filled.Lock, contentDescription = "立即上锁")
                        }
                        var backupMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { backupMenuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "更多")
                            }
                            DropdownMenu(expanded = backupMenuOpen, onDismissRequest = { backupMenuOpen = false }) {
                                DropdownMenuItem(text = { Text("修改暗码") }, leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) }, onClick = { backupMenuOpen = false; showChangePasscode = true })
                                DropdownMenuItem(text = { Text("完整性校验") }, leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) }, onClick = { backupMenuOpen = false; showVerify = true })
                                DropdownMenuItem(text = { Text("回收站") }, leadingIcon = { Icon(Icons.Filled.RestoreFromTrash, contentDescription = null) }, onClick = { backupMenuOpen = false; scope.launch { withContext(Dispatchers.IO) { VaultManager.purgeExpiredTrashOutcome() }; trashSeq++; showTrash = true } })
                                DropdownMenuItem(text = { Text("解锁记录") }, leadingIcon = { Icon(Icons.Filled.History, contentDescription = null) }, onClick = { backupMenuOpen = false; unlockLogSeq++; showUnlockLog = true })
                                DropdownMenuItem(text = { Text("空间分析") }, leadingIcon = { Icon(Icons.Filled.Storage, contentDescription = null) }, onClick = { backupMenuOpen = false; spaceSeq++; showSpaceAnalysis = true })
                                DropdownMenuItem(text = { Text("常用目录收藏") }, leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null) }, onClick = { backupMenuOpen = false; showVaultFavorites = true })
                                DropdownMenuItem(
                                    text = { Text("导出加密备份") },
                                    leadingIcon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                                    onClick = { backupMenuOpen = false; showBackupConfirm = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("导入加密备份") },
                                    leadingIcon = { Icon(Icons.Filled.FileUpload, contentDescription = null) },
                                    onClick = { backupMenuOpen = false; importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }
                                )
                            }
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
            if (VaultManager.lastUnlockHadFailureSinceLastSuccess) {
                Text(
                    "提示：上次成功解锁前有失败尝试，点顶部「解锁记录」查看详情。",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            if (showSearch) {
                Column(modifier = Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = searchFieldValue,
                        onValueChange = { field ->
                            searchFieldValue = field
                            if (ImeConfirmPolicy.shouldCommitSearchText(field.composition != null)) searchQuery = field.text
                        },
                        label = { Text(VaultSearch.searchFieldLabel452()) },
                        singleLine = true,
                        trailingIcon = {
                            val showVaultClear403 = searchFieldValue.text.isNotEmpty()
                            if (showVaultClear403) {
                                IconButton(onClick = { searchQuery = SearchKeywordGuard.cleared(); searchFieldValue = TextFieldValue() }) {
                                    Icon(Icons.Filled.Close, contentDescription = "清除搜索")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    if (VaultSearch.normalizeKeyword(searchQuery).isEmpty()) {
                        Text(
                            VaultSearch.searchEmptyGuide452(searchQuery),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    } else if (searchHits.isEmpty()) {
                        Text(
                            VaultSearch.searchEmptyGuide452(searchQuery),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    } else {
                        val matchCount = searchMatchCount
                        Text(
                            VaultSearch.matchCountLine(matchCount, searchHits.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        LazyColumn(modifier = Modifier.fillMaxSize().heightIn(max = 700.dp)) {
                            items(searchHits, key = { it.node.id }) { hit ->
                                Column(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        if (hit.node.isDirectory) {
                                            currentDirId = hit.node.id
                                        } else {
                                            currentDirId = hit.node.parentId
                                            previewNodeId = hit.node.id
                                        }
                                        showSearch = false
                                        searchQuery = SearchKeywordGuard.cleared(); searchFieldValue = TextFieldValue()
                                    }.padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    // 第246批：命中行长名手动截断保留扩展名（Compose 省略截去尾段扩展名不利同前缀区分）
                                    Text(VaultSearch.displayHitName(hit.node.name), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        VaultSearch.hitSecondaryLine452(hit.pathLabel, VaultSearch.hitTagsText452(hit.node.tags)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            } else if (children.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        VaultSearch.vaultFolderEmptyHint(currentDirId == null),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                    if (VaultSearch.emptyStateHasIngestGuide368(true, false)) {
                        // 第368批：空状态补可点导入引导——根目录走文件管理移入说明、子目录走新建文件夹入口
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { showNewFolderDialog = true }) {
                            Text(VaultSearch.emptyGuideButtonText401())
                        }
                    }
                }
            } else {
                LazyColumn(state = rememberLazyListState(),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(children, key = { it.id }) { node ->
                        val mediaType = remember(node.id, node.name, node.isDirectory, version) {
                            vaultNodeMediaType(node)
                        }
                        VaultNodeRow(
                            node = node,
                            childCount = if (node.isDirectory) (childCounts[node.id] ?: 0) else 0,
                            selectionMode = selectionMode,
                            selected = node.id in selectedIds,
                            onLongClick = {
                                selectionMode = true
                                selectedIds = if (node.id in selectedIds) selectedIds - node.id
                                else selectedIds + node.id
                            },
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (node.id in selectedIds) selectedIds - node.id
                                    else selectedIds + node.id
                                } else when {
                                    node.isDirectory -> currentDirId = node.id
                                    isVideoFile(node.name) -> {
                                        val videos = VaultManager.listChildren(currentDirId)
                                            .filter { !it.isDirectory && isVideoFile(it.name) }
                                        val start = videos.indexOfFirst { it.id == node.id }
                                            .coerceAtLeast(0)
                                        context.startActivity(
                                            PlayerActivity.createVaultIntent(context, videos, start)
                                        )
                                    }
                                    MangaBooks.extensionOf(node.name) == "pdf" -> {
                                        context.startActivity(
                                            PdfReaderActivity.createVaultIntent(context, node.id, node.name)
                                        )
                                    }
                                    MangaBooks.isMangaFile(node.name) -> {
                                        context.startActivity(
                                            MangaReaderActivity.createVaultIntent(context, node.id, node.name)
                                        )
                                    }
                                    // 第124批：音频与本地一致进内置播放器（此前保险箱音频掉进未知分支只能先导出），播放器保险箱入口按 nodeId 解密不落明文
                                    OpenRouteGuard.isAudioRouteExtension(MangaBooks.extensionOf(node.name)) -> {
                                        val audios = VaultManager.listChildren(currentDirId)
                                            .filter { !it.isDirectory && OpenRouteGuard.isAudioRouteExtension(MangaBooks.extensionOf(it.name)) }
                                        val start = audios.indexOfFirst { it.id == node.id }
                                            .coerceAtLeast(0)
                                        context.startActivity(
                                            PlayerActivity.createVaultIntent(context, audios, start)
                                        )
                                    }
                                    BookLoader.isNovelFile(node.name) -> {
                                        context.startActivity(
                                            NovelReaderActivity.createVaultIntent(context, node.id, node.name)
                                        )
                                    }
                                    isImageFile(node.name) -> previewNodeId = node.id
                                    // 第124批：纯文本（含 .ts 代码，本地同走文本编辑器）进既有内置预览，不再掉进未知类型提示
                                    isTextFile(node.name) -> previewNodeId = node.id
                                    else -> scope.launch {
                                        snackbarHostState.showSnackbar("暂不支持内置打开该类型，请先导出后用其他应用打开")
                                    }
                                }
                            },
                            onExport = {
                                scope.launch {
                                    var exportFailure: String? = null
                                    val target = withContext(Dispatchers.IO) {
                                        val downloads = android.os.Environment.getExternalStoragePublicDirectory(
                                            android.os.Environment.DIRECTORY_DOWNLOADS
                                        )
                                        try {
                                            val exported = VaultManager.export(node.id, downloads)
                                            if (exported == null) exportFailure = VaultManager.consumeLastExportFailure()
                                            exported
                                        } catch (e: Exception) {
                                            exportFailure = e.message
                                            null
                                        }
                                    }
                                    snackbarHostState.showSnackbar(
                                        if (target != null) "已导出到 Download/${target.name}" else VaultExportCheck.failureReason(exportFailure)
                                    )
                                }
                            },
                            onRename = { renameNode = node },
                            onTagEdit = { singleTagEditNodeId = node.id },
                            onHashCheck = { hashNode = node },
                            onMove = { moveNodes = listOf(node) },
                            onDelete = { deleteNode = node },
                            onTogglePin = {
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) { VaultManager.togglePin(node.id) }
                                    snackbarHostState.showSnackbar(if (ok) (if (node.pinnedAt > 0L) "已取消置顶" else "已置顶") else "置顶操作失败")
                                }
                            },
                            onJoinGroup = mediaType?.let { type ->
                                {
                                    groupPickerType = type
                                    groupPickerNode = node
                                }
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }

            }
            if (progress != null) {
                // 不可取消的全屏对话框：拦截全部触摸与返回键，避免导入期间操作穿透到下方列表或顶栏
                Dialog(
                    onDismissRequest = {},
                    properties = DialogProperties(
                        dismissOnBackPress = false,
                        dismissOnClickOutside = false,
                        usePlatformDefaultWidth = false,
                        // 第193批：导入进度全屏弹窗显示文件名与路径，补防截屏（Dialog 窗口不继承宿主防护）
                        securePolicy = SecureFlagPolicy.SecureOn
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (progress.totalBytes > 0L) {
                                    val fraction = (progress.processedBytes.toFloat() / progress.totalBytes)
                                        .coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = fraction,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    CircularProgressIndicator()
                                }
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    if (progress.preparing) "正在统计文件…" else "正在加密并移入保险箱…",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(4.dp))
                                if (progress.preparing) {
                                    Text(
                                        "共 ${progress.total} 项，统计完成后开始加密",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        VaultRowInfo.ingestCurrentLine333(VaultRowInfo.ingestCurrentName506(progress.currentName), progress.index, progress.total),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (progress.totalBytes > 0L) {
                                    Spacer(Modifier.height(8.dp))
                                    val processed = progress.processedBytes.coerceAtMost(progress.totalBytes)
                                    val speed = progress.bytesPerSecond
                                    val remain = progress.totalBytes - processed
                                    val speedText =
                                        if (speed > 0L) " · ${formatSize(speed)}/s" else ""
                                    val etaText =
                                        if (speed > 0L && remain > 0L) {
                                            " · 剩余约 ${formatEta(remain / speed)}"
                                        } else {
                                            ""
                                        }
                                    Text(
                                        "已处理 ${formatSize(processed)} / ${formatSize(progress.totalBytes)}（${VaultRowInfo.ingestPercent506(processed, progress.totalBytes) ?: 0}%）$speedText$etaText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                var cancelling by remember { mutableStateOf(false) }
                                TextButton(
                                    enabled = !cancelling,
                                    onClick = {
                                        cancelling = true
                                        VaultManager.cancelIngest()
                                    }
                                ) {
                                    Text(if (cancelling) "正在取消…" else "取消导入")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 导入冲突预检（第 75 批）：在对话框外计算（确认按钮同作用域可用），只用内存索引名与文件元数据，不读盘内容
    val ingestExistingRootNames = remember(version, confirmIngest) { if (confirmIngest) VaultManager.listChildren(null).map { it.name }.toSet() else emptySet() }
    val ingestEntries = remember(pendingFiles) {
        pendingFiles.map { f -> VaultImportCheck.Entry(f.name, if (f.isDirectory) 0L else f.length(), f.isDirectory, try { java.nio.file.Files.isSymbolicLink(f.toPath()) } catch (e: Exception) { false }) }
    }
    val checkedEntries = remember(ingestEntries, ingestExistingRootNames, ingestStrategy) { VaultImportCheck.checkAll(ingestEntries, ingestExistingRootNames, ingestStrategy) }

    if (confirmIngest) {
        AlertDialog(
            onDismissRequest = {
                if (progress == null) {
                    confirmIngest = false
                    onPendingConsumed()
                }
            },
            title = { Text("移入保险箱") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(VaultImportCheck.importHeaderLine563(checkedEntries, pendingFiles.size))
                    // 第444批：顶部不再复述前6项文件名（与下方预检全量列表重复、长名硬裁无省略），只留预检列表一行作准绳
                    val topNames444 = VaultImportCheck.topNames444(pendingFiles.map { it.name })
                    if (topNames444.isNotEmpty()) Text(
                        topNames444.joinToString("\n") { "· " + it } +
                            if (pendingFiles.size > 6) "\n· …" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 7,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        for (strat in VaultImportCheck.Strategy.values()) {
                            TextButton(modifier = Modifier.semantics { stateDescription = VaultImportCheck.strategyStateDescription534(strat, ingestStrategy) }, onClick = { ingestStrategy = strat }) { Text((if (ingestStrategy == strat) "✓ " else "") + strat.label) }
                        }
                    }
                    Column(modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                        for (checked in checkedEntries) {
                            Text(VaultImportCheck.lineOf(checked), style = MaterialTheme.typography.bodySmall, color = if (checked.shouldImport) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = VaultImportCheck.checkedRowContentDescription534(checked) })
                        }
                    }
                    Text(
                        "移入后只能凭暗码在保险箱内访问；请确认没有其他应用或电脑正在使用这些文件，且已做好备份。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = progress == null && VaultImportCheck.canConfirm444(checkedEntries),
                    onClick = {
                        val toImport = pendingFiles.filterIndexed { idx, _ -> checkedEntries.getOrNull(idx)?.shouldImport == true }
                        val renameMap = pendingFiles.mapIndexedNotNull { idx, f ->
                            val checked = checkedEntries.getOrNull(idx)
                            if (checked?.importName != null && checked.importName != f.name) f.absolutePath to checked.importName!! else null
                        }.toMap()
                        confirmIngest = false
                        onPendingConsumed()
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                try {
                                    VaultManager.ingest(toImport, renameMap)
                                } catch (t: Throwable) {
                                    val reason = VaultImportCheck.importFailureDetail(t)
                                    IngestResult(0, toImport.map { "${it.name}（$reason）" })
                                }
                            }
                            val pendingAfterCancel = if (result.cancelled) VaultImportCheck.pendingAfterCancel(toImport.size, result.imported, result.failed.size) else 0
                            val summary = VaultImportCheck.summarize(checkedEntries, result.imported, result.failed.size, pendingAfterCancel)
                            val message = buildString {
                                append(summary.line())
                                if (result.cancelled && pendingAfterCancel == 0) append("（已取消，剩余条目未处理）")
                                if (result.failed.isNotEmpty()) {
                                    append("：")
                                    append(VaultRowInfo.ingestFailedNamesText506(result.failed))
                                }
                            }
                            snackbarHostState.showSnackbar(message)
                        }
                    }
                ) { Text(DialogText.buttonLabelWhenTitleEquals("移入保险箱", "移入保险箱")) }
            },
            dismissButton = {
                TextButton(
                    enabled = progress == null,
                    onClick = {
                        confirmIngest = false
                        onPendingConsumed()
                    }
                ) { Text("取消") }
            }
        )
    }

    if (showChangePasscode) {
        ChangePasscodeDialog(
            onDismiss = { showChangePasscode = false },
            onResult = { result ->
                showChangePasscode = false
                val message = when (result) {
                    VaultChangePasscodeResult.SUCCESS -> "暗码已修改，下次解锁请用新暗码"
                    VaultChangePasscodeResult.WRONG_OLD_PASSCODE -> "旧暗码不正确"
                    VaultChangePasscodeResult.NEW_TOO_SHORT -> "新暗码至少 6 位"
                    VaultChangePasscodeResult.SAME_AS_OLD -> "新暗码不能与旧暗码相同"
                    VaultChangePasscodeResult.NOT_UNLOCKED_OR_NO_VAULT -> "保险箱未解锁或不存在"
                    VaultChangePasscodeResult.TOO_MANY_ATTEMPTS -> me.zhanghai.android.files.vault.PasscodeInputRules.changePasscodeThrottledLine(VaultManager.unlockRemainingSeconds())
                    VaultChangePasscodeResult.WRITE_FAILED -> "修改失败：头部保存失败，旧暗码仍然有效"
                }
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        )
    }

    if (showVerify) {
        VaultVerifyDialog(onDismiss = { showVerify = false })
    }

    if (showNewFolderDialog) {
        NameDialog(
            title = "新建文件夹",
            initial = "",
            confirmText = "创建",
            onConfirm = { name ->
                showNewFolderDialog = false
                if (VaultManager.createDirectory(currentDirId, name)) {
                    scope.launch { snackbarHostState.showSnackbar("已创建") }
                } else {
                    scope.launch { snackbarHostState.showSnackbar("创建失败，请检查名称或存储空间") }
                }
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    hashNode?.let { node ->
        // 保险箱哈希弹窗：解密流计算（不落明文）；中途上锁由 FileHashDialog 内部安全中止。
        LaunchedEffect(node.id) {
            FileHashDialog.createVaultDialog(context, node.name, node.id, node.size).show()
            hashNode = null
        }
    }

    renameNode?.let { node ->
        NameDialog(
            title = "重命名",
            initial = node.name,
            confirmText = "保存",
            onConfirm = { name ->
                renameNode = null
                val result = VaultManager.rename(node.id, name)
                val message = when (result.status) {
                    VaultRenameStatus.RENAMED ->
                        if (result.finalName != name.trim()) {
                            "名称冲突，已重命名为 ${result.finalName}"
                        } else {
                            "已重命名"
                        }
                    VaultRenameStatus.UNCHANGED -> "名称未修改"
                    VaultRenameStatus.CONFLICT -> "名称冲突，文件未修改"
                    VaultRenameStatus.INVALID -> "名称无效"
                    VaultRenameStatus.FAILED -> "重命名失败，请检查存储空间"
                }
                scope.launch { snackbarHostState.showSnackbar(message) }
            },
            onDismiss = { renameNode = null }
        )
    }

    deleteNode?.let { node ->
        AlertDialog(
            onDismissRequest = { deleteNode = null },
            title = { Text("移入回收站") },
            text = {
                Text(VaultBatchOps.singleDeleteConfirmText442(node.name, node.isDirectory))
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteNode = null
                    if (VaultManager.delete(node.id)) {
                        // 第442批：成功提示带已截断名（删除后该行已不在列表，与行名不同时在场不双报）
                        scope.launch { snackbarHostState.showSnackbar(DialogText.trashSuccessText442(DialogText.confirmNameText337(node.name))) }
                    } else {
                        scope.launch { snackbarHostState.showSnackbar("删除失败，请检查存储空间") }
                    }
                }) { Text("移入回收站") }
            },
            dismissButton = {
                TextButton(onClick = { deleteNode = null }) { Text("取消") }
            }
        )
    }


    if (showTrash) {
        val items = remember(version, trashSeq, showTrash) { VaultManager.trashItems() }
        val nowForTrash = System.currentTimeMillis()
        val trashEntries = items.map { node ->
            VaultTrashReminder.Entry(node.id, node.size, node.isDirectory, node.trashedAt)
        }
        // 第129批：占用按子树口径（文件夹整棵计入），与实际占用一致
        val trashSubtreeById457 = remember(version, trashSeq, showTrash) { VaultManager.trashSubtreeById() }
        val trashReminder = VaultTrashReminder.summarizeWithSubtrees(trashEntries, trashSubtreeById457, nowForTrash)
        val trashListState539 = rememberLazyListState()
        LaunchedEffect(showTrash, items) {
            if (showTrash) {
                val t539 = VaultTrash.trashScrollTarget539(items, nowForTrash)
                if (t539 >= 0) trashListState539.scrollToItem(t539)
            }
        }
        AlertDialog(
            onDismissRequest = { showTrash = false },
            title = { Text("回收站（" + items.size + "）") },
            text = {
                Column {
                    if (items.isNotEmpty()) TextButton(onClick = { confirmEmptyTrash = true }) { Text("清空回收站", color = MaterialTheme.colorScheme.error) }
                    // 第244批：标题已带条数（回收站(N)），提醒行不再重复总数，只报占用与最旧/过期状态
                    // 第392批：空回收站提醒行回空串只留空态文一处承载（防同义双显），非空提醒行口径不变
                    Text(VaultTrashReminder.reminderLineWithoutCountOnce392(trashReminder) { formatSize(it) }, style = MaterialTheme.typography.bodyMedium)
                    if (VaultTrashReminder.shouldShowPurgeExpired457(trashReminder)) TextButton(onClick = { confirmPurgeExpired = true }) { Text("一键清空过期条目（" + trashReminder.expiredCount + "）", color = MaterialTheme.colorScheme.error) }
                    if (VaultTrash.isEmptyTrash505(items.size)) Text("回收站是空的。删除的保险箱文件会在这里保留 30 天。") else LazyColumn(state = trashListState539, modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                    items(items, key = { it.id }) { node ->
                        val delText505raw = if (node.trashedAt > 0L) java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT).format(java.util.Date(node.trashedAt)) else ""
                        val delText = VaultTrash.sublineDateText505(delText505raw)
                        val subtree457 = trashSubtreeById457[node.id]
                        val folderInfo457: String? = if (node.isDirectory && subtree457 != null) {
                            subtree457.first.toString() + " 个文件 · " + formatSize(subtree457.second)
                        } else null
                        val subline457 = VaultTrash.rowSubline457(if (node.isDirectory) "文件夹" else formatSize(node.size), folderInfo457, delText, node.trashedAt, nowForTrash)
                        val statusError457 = VaultTrash.statusUsesError457(node.trashedAt, nowForTrash)
                        val trashRowDesc539 = VaultTrash.trashRowContentDescription539(node.name, subline457)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().semantics { contentDescription = trashRowDesc539 }.padding(vertical = 8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(DialogText.ellipsizeOneLine(node.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(subline457, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (statusError457) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            }
                            TextButton(onClick = {
                                val oldName = node.name
                                if (VaultManager.restoreFromTrash(node.id)) {
                                    // 第282批：恢复改名时标题跟随（仅当库内标题还是原名，自定义显示名不覆盖）；解锁态才可改名
                                    val restored = VaultManager.findNode(node.id)
                                    if (restored != null) {
                                        val key = "v:" + node.id
                                        val libTitle = MediaLibrary.titleOf(key)
                                        if (TrashRules.restoreTitleNeedsUpdate(restored.name, libTitle) && libTitle == oldName) MediaLibrary.renameDisplayName(key, restored.name)
                                    }
                                    trashSeq++; scope.launch { snackbarHostState.showSnackbar("已恢复") } }
                                else scope.launch { snackbarHostState.showSnackbar("恢复失败，请检查存储空间") }
                            }, modifier = Modifier.semantics { contentDescription = VaultTrash.restoreButtonContentDescription550(node.name) }) { Text("恢复") }
                            TextButton(onClick = { purgeTrashNode = node }, modifier = Modifier.semantics { contentDescription = VaultTrash.purgeButtonContentDescription550(node.name) }) { Text("彻底删除", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTrash = false }) { Text("关闭") } }
        )
    }

    purgeTrashNode?.let { node ->
        AlertDialog(
            onDismissRequest = { purgeTrashNode = null },
            title = { Text("彻底删除") },
            text = { Text("确定彻底删除“" + DialogText.confirmNameText337(node.name) + "”吗？此操作不可恢复。", modifier = Modifier.semantics { contentDescription = VaultTrash.purgeConfirmContentDescription550(node.name) }) },
            confirmButton = {
                TextButton(onClick = {
                    purgeTrashNode = null
                    // 第480批：媒体库登记由生产入口 purgeSubtreeLocked 落盘成功后经组合根回调统一清理，界面不再手动配对
                    if (VaultManager.purgeTrashItem(node.id)) {
                        trashSeq++
                        scope.launch { snackbarHostState.showSnackbar("已彻底删除") }
                    } else scope.launch { snackbarHostState.showSnackbar("删除失败，请检查存储空间") }
                }) { Text("彻底删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { purgeTrashNode = null }) { Text("取消") } }
        )
    }

    if (confirmEmptyTrash) {
        AlertDialog(
            onDismissRequest = { confirmEmptyTrash = false },
            title = { Text("清空回收站") },
            text = { Text(DialogText.dedupTitleFromBody("清空回收站", "确定清空回收站吗？其中全部条目将被彻底删除，不可恢复。")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmptyTrash = false
                    scope.launch {
                        // 第129批：逐项成功名单（部分失败只清成功项记录并如实提示）
                        val result = withContext(Dispatchers.IO) { VaultManager.emptyTrashOutcome() }
                        // 第480批：成功项登记已由生产入口经组合根回调清理，界面只提示结果
                        trashSeq++
                        scope.launch { snackbarHostState.showSnackbar(result.first.line("回收站")) }
                    }
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmEmptyTrash = false }) { Text("取消") } }
        )
    }

    if (confirmPurgeExpired) {
        val purgeEntries = VaultManager.trashItems().map { node ->
            VaultTrashReminder.Entry(node.id, node.size, node.isDirectory, node.trashedAt)
        }
        val purgeReminder = VaultTrashReminder.summarizeWithSubtrees(purgeEntries, VaultManager.trashSubtreeById(), System.currentTimeMillis())
        AlertDialog(
            onDismissRequest = { confirmPurgeExpired = false },
            title = { Text("一键清空过期条目") },
            text = { Text(VaultTrashReminder.confirmLine(purgeReminder)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmPurgeExpired = false
                    scope.launch {
                        // 第129批：只把成功项的子树进媒体库清理名单，部分失败如实提示（旧口径任一成功即清全部记录并报全成功）
                        val outcome = withContext(Dispatchers.IO) {
                            val topIds = VaultTrashReminder.expiredIds(purgeEntries, System.currentTimeMillis())
                            val okSubs = ArrayList<String>()
                            var purged = 0
                            for (topId in topIds) {
                                val sub = VaultManager.subtreeIds(topId)
                                if (VaultManager.purgeTrashItem(topId)) {
                                    purged++
                                    okSubs.addAll(sub)
                                }
                            }
                            Triple(VaultTrashReminder.purgeOutcome(topIds.size, purged), okSubs.toList(), purged)
                        }
                        // 第480批：成功项登记已由生产入口经组合根回调清理，界面只提示结果
                        trashSeq++
                        scope.launch { snackbarHostState.showSnackbar(outcome.first.line()) }
                    }
                }, enabled = purgeReminder.hasExpired) { Text("一键清空过期", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmPurgeExpired = false }) { Text("取消") } }
        )
    }

    if (showUnlockLog) {
        val logRecords = remember(unlockLogSeq, showUnlockLog, version) { VaultManager.unlockAuditRecords() }
        AlertDialog(
            onDismissRequest = { showUnlockLog = false },
            title = { Text("解锁安全记录（" + logRecords.size + "）") },
            text = {
                Column {
                    Text("仅记录时间与结果，不含暗码信息。最近 50 条。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (logRecords.isNotEmpty()) Row {
                        val hint = UnlockAuditLog.anomalyHint(logRecords)
                        if (hint.isNotEmpty()) Text(hint, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { confirmClearUnlockLog = true }) { Text("清除记录", color = MaterialTheme.colorScheme.error) }
                    }
                    if (logRecords.isEmpty()) Text("暂无解锁记录。") else LazyColumn(modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(420, LocalConfiguration.current.screenHeightDp).dp)) {
                        items(logRecords.reversed(), key = { it.atMs.toString() + ":" + it.result }) { rec ->
                            val timeText = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date(rec.atMs))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Text(UnlockAuditLog.lineOf(rec) + " · " + timeText, style = MaterialTheme.typography.bodySmall, color = if (UnlockAuditLog.isFailure(rec.result)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showUnlockLog = false }) { Text("关闭") } }
        )
    }

    if (showSpaceAnalysis) {
        val report = remember(spaceSeq, showSpaceAnalysis, version) { VaultManager.spaceAnalysis() }
        AlertDialog(
            onDismissRequest = { showSpaceAnalysis = false },
            title = { Text("空间分析") },
            text = {
                Column {
                    if (report == null) {
                        Text("保险箱已锁定，无法查看空间分析。")
                    } else if (VaultSpaceAnalysis.emptySpaceText463(report.fileCount, report.trashFileCount, report.folderCount).isNotEmpty()) {
                        Text(VaultSpaceAnalysis.emptySpaceText463(report.fileCount, report.trashFileCount, report.folderCount))
                        Text(VaultSpaceAnalysis.summaryLine(report), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val totalText549 = formatSize(report.totalBytes)
                        Text(
                            "总占用 " + totalText549 + "（明文）",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.semantics { contentDescription = VaultSpaceAnalysis.overviewContentDescription549(totalText549, report) }
                        )
                        // 第251批：汇总行只报活跃计数，回收站文件数交下方回收站专行单处承载
                        Text(
                            VaultSpaceAnalysis.summaryLineWithoutTrash(report),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("按类型", style = MaterialTheme.typography.titleSmall)
                        for (stat in report.byKind) {
                            val kindBytesText549 = formatSize(stat.bytes)
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).semantics(mergeDescendants = true) { contentDescription = VaultSpaceAnalysis.kindRowContentDescription549(stat, kindBytesText549) }) {
                                Text(
                                    VaultSpaceAnalysis.kindLine(stat),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(kindBytesText549, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth()) {
                            Text("回收站", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Text(
                                report.trashFileCount.toString() + " 个文件 · " + formatSize(report.trashBytes),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (report.largest.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("最大的文件（点击定位）", style = MaterialTheme.typography.titleSmall)
                            LazyColumn(modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(380, LocalConfiguration.current.screenHeightDp).dp)) {
                                items(report.largest, key = { it.id }) { entry ->
                                    val path = VaultManager.path(entry.parentId)
                                    val pathLabel = if (path.isEmpty()) "根目录" else path.joinToString("/") { it.name }
                                    val largestSizeText549 = formatSize(entry.size)
                                    Column(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            currentDirId = entry.parentId
                                            showSpaceAnalysis = false
                                        }.semantics(mergeDescendants = true) { contentDescription = VaultSpaceAnalysis.largestRowContentDescription549(entry.name, largestSizeText549, pathLabel) }.padding(vertical = 6.dp)
                                    ) {
                                        Text(entry.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            largestSizeText549 + " · " + pathLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpaceAnalysis = false }) { Text("关闭") } }
        )
    }
    if (confirmClearUnlockLog) {
        AlertDialog(
            onDismissRequest = { confirmClearUnlockLog = false },
            title = { Text("清除解锁记录") },
            text = { Text("确定清除全部解锁安全记录吗？仅删除时间与结果记录，不影响节流与暗码。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearUnlockLog = false
                    VaultManager.clearUnlockAuditRecords()
                    unlockLogSeq++
                    scope.launch { snackbarHostState.showSnackbar("解锁记录已清除") }
                }) { Text("清除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClearUnlockLog = false }) { Text("取消") } }
        )
    }


    if (showBatchRename) {
        val nodes = selectedNodes
        val ids = nodes.map { it.id }
        val rule = VaultBatchRename.Rule(
            prefix = batchRenamePrefix,
            suffix = batchRenameSuffix,
            find = batchRenameFind,
            replace = batchRenameReplace,
            seqEnabled = batchRenameSeqEnabled,
            seqStart = batchRenameSeqStart.toIntOrNull() ?: 1,
            seqWidth = batchRenameSeqWidth.toIntOrNull() ?: 2
        )
        val preview = remember(ids, rule, version) { VaultManager.batchRenamePreview(ids, rule) }
        AlertDialog(
            onDismissRequest = { showBatchRename = false },
            title = { Text("批量重命名（" + nodes.size + " 项）") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = batchRenamePrefix, onValueChange = { batchRenamePrefix = it }, label = { Text("前缀") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = batchRenameSuffix, onValueChange = { batchRenameSuffix = it }, label = { Text("后缀（扩展名前）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = batchRenameFind, onValueChange = { batchRenameFind = it }, label = { Text("查找") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = batchRenameReplace, onValueChange = { batchRenameReplace = it }, label = { Text("替换为") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = batchRenameSeqEnabled, onCheckedChange = { batchRenameSeqEnabled = it })
                        Text("序号")
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedTextField(value = batchRenameSeqStart, onValueChange = { batchRenameSeqStart = it.filter { ch -> ch.isDigit() }.take(6) }, label = { Text("起始") }, singleLine = true, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedTextField(value = batchRenameSeqWidth, onValueChange = { batchRenameSeqWidth = it.filter { ch -> ch.isDigit() }.take(1) }, label = { Text("位数") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (preview == null) {
                        Text("保险箱已锁定，无法预览。")
                    } else if (preview.items.isEmpty()) {
                        Text("没有可重命名的条目。")
                    } else {
                        Text("预览：将修改 " + preview.changedCount + " 项")
                        if (preview.hasBlock) {
                            Text("存在冲突（红色标出），请调整规则后再执行。", color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        for (entry in preview.items) {
                            val changed = entry.newName != entry.item.oldName
                            val rowColor = if (entry.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                // 第406批：旧名行同走长名保扩展名截断（与本地预览同口径，完整名在列表与索引可查）
                                Text(VaultBatchRename.truncatePreviewName406(entry.item.oldName), color = rowColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    // 第253批：未改行只显不变不再重复新名，已改行与阻塞行口径不变
                                    VaultBatchRename.previewNewLineText(entry.item.oldName, entry.newName, entry.conflict),
                                    color = rowColor,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = preview != null && !preview.hasBlock && preview.changedCount > 0,
                    onClick = {
                        showBatchRename = false
                        scope.launch {
                            val changed = withContext(Dispatchers.IO) { VaultManager.batchRename(ids, rule) }
                            selectionMode = false
                            selectedIds = emptySet()
                            val message = when {
                                changed > 0 -> "已批量重命名 " + changed + " 项"
                                changed == 0 -> "名称未变化，未做修改"
                                else -> "批量重命名失败，已整体回滚"
                            }
                            snackbarHostState.showSnackbar(message)
                        }
                    }
                ) { Text("执行重命名") }
            },
            dismissButton = { TextButton(onClick = { showBatchRename = false }) { Text("取消") } }
        )
    }

    val singleTagNode377 = singleTagEditNodeId?.let { targetId -> children.firstOrNull { it.id == targetId } }
    if (singleTagNode377 != null) {
        var singleTagText377 by remember(singleTagNode377.id) { mutableStateOf(singleTagNode377.tags.joinToString(" ")) }
        var singleNoteText377 by remember(singleTagNode377.id) { mutableStateOf(VaultTags.normalizeNote(singleTagNode377.note)) }
        AlertDialog(
            onDismissRequest = { singleTagEditNodeId = null },
            title = { Text(VaultTagUi377.singleEditTitle377()) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(VaultTagUi377.singleEditName524(singleTagNode377.name), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = VaultTagUi377.singleEditNameContentDescription524(singleTagNode377.name) })
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = singleTagText377, onValueChange = { singleTagText377 = VaultTagUi377.clampTagInput377(it) }, label = { Text("标签（空格/逗号分隔，留空清空）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = singleNoteText377, onValueChange = { singleNoteText377 = it.take(VaultTags.MAX_NOTE_CHARS) }, label = { Text("备注（留空清除，至多200字）") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("标签与备注只保存在保险箱加密索引内，锁定后不可见；搜索可按标签命中。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(enabled = VaultTagUi377.canSaveSingle524(singleTagNode377.tags, VaultTagUi377.replacementTags377(VaultTags.parseInput(singleTagText377)), singleTagNode377.note, VaultTags.normalizeNote(singleNoteText377)), onClick = {
                    val targetId377 = singleTagNode377.id
                    val newTags377 = VaultTagUi377.replacementTags377(VaultTags.parseInput(singleTagText377))
                    val newNote377 = VaultTags.normalizeNote(singleNoteText377)
                    val oldTags377 = VaultTags.normalizeAll(singleTagNode377.tags)
                    val oldNote377 = VaultTags.normalizeNote(singleTagNode377.note)
                    singleTagEditNodeId = null
                    scope.launch {
                        val changed377 = withContext(Dispatchers.IO) {
                            if (newTags377 == oldTags377 && newNote377 == oldNote377) 0 else VaultManager.batchEditTagsAndNote(listOf(targetId377), newTags377.filter { it !in oldTags377 }, oldTags377.filter { it !in newTags377 }, newNote377) }
                        snackbarHostState.showSnackbar(if (changed377 > 0) "已更新标签/备注" else "标签/备注无变化")
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { singleTagEditNodeId = null }) { Text("取消") } }
        )
    }
    if (showBatchTagEdit) {
        val nodes = selectedNodes
        val ids = nodes.map { it.id }
        val commonTags = remember(ids, version) { VaultTags.normalizeAll(nodes.flatMap { it.tags }) }
        AlertDialog(
            onDismissRequest = { showBatchTagEdit = false },
            title = { Text("批量标签/备注（" + nodes.size + " 项）") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (commonTags.isEmpty()) Text("已选条目暂无标签。") else Text("已有标签：" + VaultTags.commonTagsText341(commonTags), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = batchTagAddText, onValueChange = { batchTagAddText = VaultTagUi377.clampTagInput377(it) }, label = { Text("添加标签（空格/逗号分隔）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = batchTagRemoveText, onValueChange = { batchTagRemoveText = VaultTagUi377.clampRemoveInput377(it) }, label = { Text("移除标签（留空不移除）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = batchTagEditNote, onCheckedChange = { batchTagEditNote = it })
                        Text("同时覆盖备注")
                    }
                    OutlinedTextField(value = batchTagNoteText, onValueChange = { batchTagNoteText = it.take(VaultTags.MAX_NOTE_CHARS) }, label = { Text("备注（勾选才生效，留空清除，至多200字）") }, modifier = Modifier.fillMaxWidth(), enabled = batchTagEditNote)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("标签与备注只保存在保险箱加密索引内，锁定后不可见；搜索可按标签命中。当前已有标签为所选条目标签并集（已规范化）。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                val canSaveBatch377 = VaultTagUi377.canSaveBatch377(VaultTags.parseInput(batchTagAddText).size, VaultTags.parseInput(batchTagRemoveText).size, batchTagEditNote)
                TextButton(enabled = canSaveBatch377, onClick = {
                    showBatchTagEdit = false
                    val addTags = VaultTags.parseInput(batchTagAddText)
                    val removeTags = VaultTags.parseInput(batchTagRemoveText)
                    val note = if (batchTagEditNote) batchTagNoteText else null
                    scope.launch {
                        val changed = withContext(Dispatchers.IO) { VaultManager.batchEditTagsAndNote(ids, addTags, removeTags, note) }
                        snackbarHostState.showSnackbar(if (changed > 0) "已更新 " + changed + " 项的标签/备注" else "标签/备注无变化")
                        batchTagAddText = ""
                        batchTagRemoveText = ""
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showBatchTagEdit = false }) { Text("取消") } }
        )
    }

    if (showVaultFavorites) {
        val favs = remember(favSeq, showVaultFavorites) { VaultFavoriteDirectories.load(context) }
        var renameFavId by remember { mutableStateOf<String?>(null) }
        var renameFavText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showVaultFavorites = false },
            title = { Text("常用目录收藏（" + favs.size + "）") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    // 收藏当前目录
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = currentDirId != null, onClick = {
                            val node = VaultManager.findNode(currentDirId ?: "") ?: return@TextButton
                            if (!node.isDirectory) {
                                scope.launch { snackbarHostState.showSnackbar("仅可收藏文件夹") }
                                return@TextButton
                            }
                            val added = VaultFavoriteDirectories.add(context, VaultManager.path(node.id).joinToString("/") { it.name }, node.id)
                            scope.launch { snackbarHostState.showSnackbar(if (added) "已收藏当前目录" else "已在收藏中") }
                            favSeq++
                        }) { Text("收藏当前目录") }
                        Text("（根目录不可收藏）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (favs.isEmpty()) {
                        Text("还没有收藏。在某个文件夹内点「收藏当前目录」后会显示在这里。")
                    } else {
                        favs.forEach { fav ->
                            val node = VaultManager.findNode(fav.id)
                            val exists = node != null && node.isDirectory
                            val validity = FavoriteDirectories.validityOf(exists, true)
                            val label = FavoriteDirectories.displayFor(fav, validity)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                    if (validity == FavoriteDirectories.Validity.MISSING) {
                                        Text("目录已被移动或删除", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                TextButton(enabled = exists, onClick = {
                                    currentDirId = fav.id
                                    showVaultFavorites = false
                                }) { Text("跳转") }
                                TextButton(onClick = {
                                    renameFavId = fav.id
                                    renameFavText = fav.displayName
                                }) { Text("重命名") }
                                TextButton(onClick = {
                                    VaultFavoriteDirectories.remove(context, fav.id)
                                    favSeq++
                                }) { Text("移除") }
                            }
                            if (renameFavId == fav.id) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = renameFavText,
                                        onValueChange = { renameFavText = it },
                                        label = { Text("显示名") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(enabled = FavoriteDirectories.normalizeName(renameFavText).isNotEmpty(), onClick = {
                                        VaultFavoriteDirectories.rename(context, fav.id, renameFavText)
                                        renameFavId = null
                                        favSeq++
                                    }) { Text("保存") }
                                    TextButton(onClick = { renameFavId = null }) { Text("取消") }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showVaultFavorites = false }) { Text("关闭") } }
        )
    }

    if (showBatchDeleteConfirm) {
        val nodes = selectedNodes
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = { Text("批量删除") },
            text = { Text(VaultBatchOps.deleteConfirmText(nodes.size, nodes.count { it.isDirectory })) },
            confirmButton = {
                TextButton(onClick = {
                    showBatchDeleteConfirm = false
                    val ids = nodes.map { it.id }
                    scope.launch {
                        batchBusyText = "正在删除…"; batchBusyDone = 0; batchBusyTotal = ids.size
                        val res = withContext(Dispatchers.IO) {
                            VaultManager.deleteMany(ids) { done, total, name ->
                                scope.launch(Dispatchers.Main) { batchBusyDone = done; batchBusyTotal = total; batchBusyText = LoadFeedback.batchProgressLabel("已删除", done, total, name) }
                            }
                        }
                        batchBusyText = null
                        // 第122批：批量删除部分失败时保留选中态便于重试（已删成功项经 version 变化后由 pruned 自动剪掉，失败项继续选中）；全成功才退出
                        if (res.first.failedCount == 0 && res.first.skippedCount == 0) {
                            selectionMode = false
                            selectedIds = emptySet()
                        }
                        val detailText = res.first.detailDisplayText344()
                        val lines = res.first.headline("删除") + if (detailText.isEmpty()) "" else "\n" + detailText
                        snackbarHostState.showSnackbar(lines)
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showBatchDeleteConfirm = false }) { Text("取消") } }
        )
    }
    // 导出前预检（第 77 批）：在对话框外计算，目标同名/可用空间由 Download 目录元数据给出，不解密、不读文件内容
    val exportExistingNames = remember(version, showBatchExportConfirm) {
        if (showBatchExportConfirm) {
            try {
                val downloads = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                (downloads.list()?.toSet() ?: emptySet())
            } catch (e: Exception) { emptySet() }
        } else emptySet()
    }
    val exportAvailableBytes = remember(version, showBatchExportConfirm) {
        if (showBatchExportConfirm) {
            try {
                val downloads = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                downloads.freeSpace
            } catch (e: Exception) { -1L }
        } else -1L
    }
    val exportSelectedNodes = selectedNodes
    val exportEntries = remember(exportSelectedNodes) {
        // 第130批：目录条目传子树总大小参与空间预检（旧传节点自身 size=0，文件夹恒不判不足）
        exportSelectedNodes.map { VaultExportCheck.Entry(it.id, it.name, if (it.isDirectory) VaultManager.exportSubtreeBytes(it.id) else it.size, it.isDirectory, VaultManager.findNode(it.id) != null) }
    }
    val checkedExportEntries = remember(exportEntries, exportExistingNames, exportStrategy, unlocked) {
        VaultExportCheck.checkAll(exportEntries, exportExistingNames, unlocked, exportAvailableBytes, exportStrategy)
    }

    if (showBatchExportConfirm) {
        val nodes = selectedNodes
        AlertDialog(
            onDismissRequest = { showBatchExportConfirm = false },
            title = { Text("批量导出") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(VaultBatchOps.exportConfirmText(nodes.size, "Download"))
                    if (!unlocked) {
                        Text("保险箱已上锁，暂不可导出。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            for (strat in VaultExportCheck.Strategy.values()) {
                                TextButton(onClick = { exportStrategy = strat }) { Text((if (exportStrategy == strat) "✓ " else "") + strat.label) }
                            }
                        }
                        val summaryLine = VaultExportCheck.summaryLine(checkedExportEntries)
                        if (summaryLine.isNotEmpty()) Text(summaryLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                            for (checked in checkedExportEntries) {
                                Text(VaultExportCheck.lineOf(checked), style = MaterialTheme.typography.bodySmall, color = if (checked.shouldExport) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = unlocked && VaultExportCheck.exportIds(checkedExportEntries).isNotEmpty(),
                    onClick = {
                        val ids = VaultExportCheck.exportIds(checkedExportEntries)
                        showBatchExportConfirm = false
                        scope.launch {
                            batchCancelRequested = false; batchCancelling = false
                            batchBusyText = "正在导出…"; batchBusyDone = 0; batchBusyTotal = ids.size
                            val summary = withContext(Dispatchers.IO) {
                                val downloads = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                                VaultManager.exportMany(ids, downloads, onProgress = { done, total, name ->
                                    scope.launch(Dispatchers.Main) { batchBusyDone = done; batchBusyTotal = total; batchBusyText = LoadFeedback.batchProgressLabel("已导出", done, total, name) }
                                }) { batchCancelRequested }
                            }
                            batchBusyText = null; batchCancelling = false; batchCancelRequested = false
                            // 第122批：批量导出失败>0 时保留选中便于重试（成功项仍在列表，selectedIds 不变）；预检跳过项本就不导出、失败明细由下方 Snackbar 逐项列示
                            if (summary.failedCount == 0) {
                                selectionMode = false
                                selectedIds = emptySet()
                            }
                            val preSummary = VaultExportCheck.summarize(checkedExportEntries, summary.success, summary.failedCount)
                            val detail = summary.detailDisplayText344()
                            snackbarHostState.showSnackbar(preSummary.line() + if (detail.isEmpty()) "" else "\n" + detail)
                        }
                    }
                ) { Text("导出") }
            },
            dismissButton = { TextButton(onClick = { showBatchExportConfirm = false }) { Text("取消") } }
        )
    }

    if (showBackupConfirm) {
        AlertDialog(
            onDismissRequest = { showBackupConfirm = false },
            title = { Text("导出加密备份") },
            text = { Text(VaultBackupRules.exportConfirmBodyText597(VaultManager.stats()?.fileCount ?: 0, VaultManager.stats()?.ciphertextBytes ?: 0L)) },
            confirmButton = {
                TextButton(onClick = { showBackupConfirm = false; startBackupExport() }) { Text("开始导出") }
            },
            dismissButton = { TextButton(onClick = { showBackupConfirm = false }) { Text("取消") } }
        )
    }
    backupBusyText?.let { busy ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("处理中") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(busy, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = VaultBackupRules.backupBusyContentDescription544(busy) })
                    val frac = LoadFeedback.fraction(backupBusyDone, backupBusyTotal)
                    if (frac != null) {
                        LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().semantics { stateDescription = A11yLabels.progressStateLabel(frac, "不确定进度") })
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().semantics { stateDescription = A11yLabels.progressStateLabel(null, "不确定进度") })
                    }
                }
            },
            // B437：处理中对话框只留一处取消钮（原确认槽空加取消槽同钮双显），取消放确认槽承载
            confirmButton = {
                TextButton(enabled = LoadFeedback.cancelEnabled(true, backupCancelling), onClick = { backupCancelRequested = true; backupCancelling = true }) { Text(LoadFeedback.cancelLabel(backupCancelling)) }
            },
            dismissButton = {}
        )
    }
    if (showImportConfirm) {
        val manifest = pendingImportManifest
        val srcName = pendingImportName
        AlertDialog(
            onDismissRequest = { showImportConfirm = false; pendingImportManifest = null; pendingImportFile?.let { f -> runCatching { f.delete() } }; pendingImportFile = null },
            title = { Text("导入加密备份") },
            text = {
                // 第256批：标题已报导入加密备份，正文不再重复校验通过与源名，只留覆盖与回滚说明
                val importBody544 = manifest?.let { VaultBackupRules.importConfirmBodyContentDescription544(if (it.exportedAtMs > 0L) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date(it.exportedAtMs)) else "", it.files.size, it.files) } ?: VaultBackupRules.importConfirmBodyText()
                Text(
                    importBody544,
                    maxLines = 5, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { contentDescription = VaultBackupRules.backupBusyContentDescription544(importBody544) }
                )
            },
            confirmButton = {
                TextButton(enabled = VaultTaskGuard.canStartBackupImport(backupBusyText), onClick = {
                    if (!VaultTaskGuard.canStartBackupImport(backupBusyText)) return@TextButton
                    showImportConfirm = false
                    val src = pendingImportFile ?: return@TextButton
                    backupCancelRequested = false; backupCancelling = false
                    backupBusyDone = 0L; backupBusyTotal = 0L
                    backupBusyText = "正在导入备份…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { VaultManager.applyBackupImport(src) { backupCancelRequested } }
                        backupBusyText = null
                        // 第221批：导入完成（无论成败）删待确认副本，避免密文备份副本在 cache 长留
                        runCatching { src.delete() }
                        pendingImportFile = null
                        pendingImportManifest = null
                        when (result) {
                            is VaultManager.BackupApplyResult.Success -> {
                                snackbarHostState.showSnackbar(VaultBackupRules.importSuccessTipText(result.rollbackDir?.name))
                                onExit()
                            }
                            is VaultManager.BackupApplyResult.Failed -> {
                                // B437：导入取消（apply 已回滚）走取消专用句，与校验/导出取消三任务同口径
                                snackbarHostState.showSnackbar(if (backupCancelRequested && result.rollbackDir == null) VaultBackupRules.backupCancelledText437("import") else VaultBackupRules.displayFailure341(result.message + (result.rollbackDir?.let { "\n回滚副本：${it.name}" } ?: "")))
                                if (result.rollbackDir != null) {
                                    rollbackDirForDelete = result.rollbackDir
                                    showRollbackDeleteConfirm = true
                                }
                            }
                        }
                    }
                }) { Text("确认导入", color = if (VaultBackupRules.isDangerousConfirm508("import")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
            },
            dismissButton = { TextButton(onClick = { showImportConfirm = false; pendingImportManifest = null; pendingImportFile?.let { f -> runCatching { f.delete() } }; pendingImportFile = null }) { Text("取消") } }
        )
    }
    if (showRollbackDeleteConfirm) {
        val dir = rollbackDirForDelete
        AlertDialog(
            onDismissRequest = { showRollbackDeleteConfirm = false; rollbackDirForDelete = null },
            title = { Text("删除回滚副本") },
            text = { Text(VaultBackupRules.rollbackDeleteBodyText597()) },
            confirmButton = {
                TextButton(onClick = {
                    showRollbackDeleteConfirm = false
                    val d = dir
                    rollbackDirForDelete = null
                    if (d != null) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { VaultManager.deleteRollbackCopy(d) }
                            snackbarHostState.showSnackbar(if (ok) "回滚副本已删除" else "删除回滚副本失败")
                        }
                    }
                }) { Text("删除", color = if (VaultBackupRules.isDangerousConfirm437("deleteRollback")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
            },
            dismissButton = { TextButton(onClick = { showRollbackDeleteConfirm = false; rollbackDirForDelete = null }) { Text("取消") } }
        )
    }

    batchBusyText?.let { busy ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("处理中") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(busy, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = VaultBackupRules.backupBusyContentDescription544(busy) })
                    val frac = LoadFeedback.fraction(batchBusyDone.toLong(), batchBusyTotal.toLong())
                    if (frac != null) {
                        LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().semantics { stateDescription = A11yLabels.progressStateLabel(frac, "不确定进度") })
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().semantics { stateDescription = A11yLabels.progressStateLabel(null, "不确定进度") })
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                // 第182批：批量导出对话框提供取消（删除忙碌时不显示，避免误以为可取消删除）。
                val isExportBusy = busy.startsWith("正在导出")
                if (isExportBusy) {
                    TextButton(enabled = LoadFeedback.cancelEnabled(true, batchCancelling), onClick = { batchCancelRequested = true; batchCancelling = true }) { Text(LoadFeedback.cancelLabel(batchCancelling)) }
                }
            }
        )
    }

    val pickerNode = groupPickerNode
    val pickerType = groupPickerType
    if (pickerNode != null && pickerType != null) {
        GroupPickerDialog(
            type = pickerType,
            itemKey = "v:${pickerNode.id}",
            itemTitle = pickerNode.name,
            onDismiss = {
                groupPickerNode = null
                groupPickerType = null
            }
        )
    }

    moveNodes.takeIf { it.isNotEmpty() }?.let { nodes ->
        VaultMoveDialog(
            nodes = nodes,
            onDismiss = { moveNodes = emptyList() },
            onMoved = { message ->
                selectionMode = false
                selectedIds = emptySet()
                moveNodes = emptyList()
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        )
    }
}

/** 在当前索引中按 id 查节点（预览用）。 */
private fun findNode(id: String): VaultNode? = VaultManager.findNode(id)

/** 保险箱节点对应的媒体库分类（小说/漫画/视频/PDF）；非媒体返回 null。 */
private fun vaultNodeMediaType(node: VaultNode): String? {
    if (node.isDirectory) {
        return if (VaultManager.listChildren(node.id).any {
                !it.isDirectory && MangaBooks.isImageName(it.name) && !it.name.startsWith("._")
            }
        ) MediaLibrary.TYPE_MANGA else null
    }
    val name = node.name
    return when {
        MediaScanner.isVideoName(name) -> MediaLibrary.TYPE_VIDEO
        BookLoader.isNovelFile(name) -> MediaLibrary.TYPE_NOVEL
        MangaBooks.isMangaFile(name) -> MediaLibrary.TYPE_MANGA
        MediaFileClassifier.isPdfFile(name) -> MediaLibrary.TYPE_PDF
        else -> null
    }
}

private data class VaultMediaAddSummary(
    val added: Int,
    val alreadyPresent: Int,
    val unsupported: Int
) {
    fun message(): String {
        if (added == 0 && alreadyPresent == 0) {
            return if (unsupported > 0) "所选项目中没有可加入媒体库的小说、漫画、视频或 PDF 文件"
            else "请先选择要加入媒体库的文件"
        }
        val parts = mutableListOf<String>()
        if (added > 0) parts += "已加入 $added 项到保险箱媒体库"
        if (alreadyPresent > 0) parts += "$alreadyPresent 项已存在，未重复添加"
        if (unsupported > 0) parts += "跳过 $unsupported 项非媒体文件"
        return parts.joinToString("；")
    }
}

/** 批量把保险箱内可识别的媒体节点加入保险箱媒体库；重复项由 MediaLibrary 按 key 过滤。 */
private fun addVaultNodesToMediaLibrary(nodes: List<VaultNode>): VaultMediaAddSummary {
    val grouped = LinkedHashMap<String, MutableList<VaultNode>>()
    var unsupported = 0
    for (node in nodes) {
        val type = vaultNodeMediaType(node)
        if (type == null) {
            unsupported++
        } else {
            grouped.getOrPut(type) { mutableListOf() }.add(node)
        }
    }
    var added = 0
    var alreadyPresent = 0
    for ((type, typedNodes) in grouped) {
        val result = MediaLibrary.addToLibrary(
            type,
            typedNodes.map { "v:${it.id}" to it.name }
        )
        added += result.added
        alreadyPresent += result.alreadyPresent
    }
    return VaultMediaAddSummary(added, alreadyPresent, unsupported)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultNodeRow(
    node: VaultNode,
    childCount: Int,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onJoinGroup: (() -> Unit)? = null,
    onHashCheck: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onTagEdit: (() -> Unit)? = null
) {
    var menu by remember { mutableStateOf(false) }
    // 第189批：鼠标悬停给出淡底分辨（选中态仍优先为次级容器色），右键等同长按打开同一菜单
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer
                else if (hovered) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                else Color.Transparent
            )
            .hoverable(hoverSource)
            .pointerInput(onLongClick) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (PointerInputPolicy.secondaryActsAsLongPress(event.buttons.isSecondaryPressed, event.changes.any { it.pressed })) {
                            onLongClick()
                        }
                    }
                }
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (node.isDirectory) Icons.Filled.Folder else fileIcon(node.name),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = if (node.isDirectory) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (node.pinnedAt > 0L) {
            Icon(Icons.Filled.PushPin, contentDescription = "已置顶", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(4.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                // 第513批：主行长名保扩展名截断（与搜索命中行 246 同源），a11y 仍读完整名
                VaultRowInfo.rowDisplayName513(node.name),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { contentDescription = A11yLabels.vaultNodeLabel(node.name, node.isDirectory, node.pinnedAt > 0L) }
            )
            val baseText = remember(node.id, node.isDirectory, childCount, node.size, node.lastModified) {
                VaultRowInfo.baseLine(node.isDirectory, childCount, formatSize(node.size), formatTime(node.lastModified))
            }
            if (VaultRowInfo.hasBaseLine(node.isDirectory, formatSize(node.size), formatTime(node.lastModified))) {
                Text(
                    // 第246批：置顶文字标记与小图钉图标并行（仅图标与文件夹图标同色易混），未置顶逐字不变
                    baseText + VaultRowInfo.pinnedSuffix(node.pinnedAt > 0L),
                    style = MaterialTheme.typography.bodySmall,
                    // 第513批：基础行回次要文色档位（rowLineColorRole513），与主行名称分层不抢眼
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val normalizedTags = remember(node.id, node.tags) { VaultTags.normalizeAll(node.tags) }
            val normalizedNote = remember(node.id, node.note) { VaultTags.normalizeNote(node.note) }
            if (VaultRowInfo.hasSecondaryLine(normalizedTags, normalizedNote)) {
                val secondaryText = VaultRowInfo.secondaryLine425(normalizedTags, normalizedNote)
                val secondaryIsTags = VaultRowInfo.tagsText(normalizedTags).isNotEmpty()
                Text(
                    secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    // 第513批：标签行回主文色强调（不再与置顶图钉同 primary 色混层），备注行回次要文色（rowLineColorRole513）
                    color = if (VaultRowInfo.rowLineColorRole513(secondaryIsTags) == "primary") MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selectionMode) {
            Checkbox(checked = selected, onCheckedChange = null)
        } else {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = A11yLabels.vaultNodeMoreLabel(node.name))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (onJoinGroup != null) {
                        DropdownMenuItem(
                            text = { Text("加入媒体库") },
                            leadingIcon = { Icon(Icons.Filled.LibraryAdd, contentDescription = null) },
                            onClick = {
                                menu = false
                                onJoinGroup()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("导出") },
                        leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                        onClick = { menu = false; onExport() }
                    )
                    DropdownMenuItem(
                        text = { Text("移动到…") },
                        leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                        onClick = { menu = false; onMove() }
                    )
                    if (onTagEdit != null) {
                        DropdownMenuItem(
                            text = { Text("标签/备注") },
                            onClick = { menu = false; onTagEdit() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("重命名") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = { menu = false; onRename() }
                    )
                    if (onHashCheck != null && !node.isDirectory) {
                        DropdownMenuItem(
                            text = { Text("哈希校验") },
                            leadingIcon = { Icon(Icons.Filled.Fingerprint, contentDescription = null) },
                            onClick = { menu = false; onHashCheck() }
                        )
                    }
                    if (onTogglePin != null) {
                        DropdownMenuItem(
                            text = { Text(if (node.pinnedAt > 0L) "取消置顶" else "置顶") },
                            leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                            onClick = { menu = false; onTogglePin() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onDelete() }
                    )
                }
            }
        }
    }
}

// ---------------- 预览 ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreviewScreen(node: VaultNode, onBack: () -> Unit) {
    BackHandler { onBack() }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var text by remember { mutableStateOf<String?>(null) }
    var textTruncated by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val isImage = isImageFile(node.name)
    // 第223批：离开预览或上锁卸载组合时立即回收明文位图并清单状态，不让保险箱明文位图靠 GC 悬留。
    DisposableEffect(node.id) {
        onDispose {
            bitmap?.recycle()
            bitmap = null
            // 第287批：文本明文与位图同口径清理，上锁卸载组合时清单文本状态不靠 GC 悬留
            text = null
            textTruncated = false
        }
    }

    LaunchedEffect(node.id) {
        withContext(Dispatchers.IO) {
            try {
                VaultManager.openReader(node.id)?.use { reader ->
                    if (isImage) {
                        // 先读 bounds 采样再解码，避免超大图片 OOM（压缩数据最多读 64 MiB）
                        val bytes = readTextBytes(reader.inputStream(), IMAGE_PREVIEW_MAX_BYTES)
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                            failed = true
                        } else {
                            val sample = ImageDecodeRules.sampleSize(bounds.outWidth, bounds.outHeight, ImageDecodeRules.MAX_PREVIEW_EDGE_PX)
                            val options = BitmapFactory.Options().apply { inSampleSize = sample }
                            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                            if (decoded == null) {
                                failed = true
                            } else {
                                // 第 150 批：按 EXIF 朝向校正（本地查看器大图视图既有 ORIENTATION_USE_EXIF 口径）；
                                // 读不到朝向或旋转 0 度时原样返回，不落明文文件（仅内存矩阵变换）。
                                val orientation = try {
                                    ExifInterface(ByteArrayInputStream(bytes))
                                        .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                                } catch (e: Exception) {
                                    ExifInterface.ORIENTATION_NORMAL
                                }
                                val (rotation, flipH, flipV) = ImageDecodeRules.exifTransformPlan(orientation)
                                bitmap = if (rotation == 0 && !flipH && !flipV) {
                                    decoded
                                } else {
                                    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                                    if (flipH) matrix.postScale(-1.0f, 1.0f)
                                    if (flipV) matrix.postScale(1.0f, -1.0f)
                                    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                                    if (rotated !== decoded) decoded.recycle()
                                    rotated
                                }
                            }
                        }
                    } else {
                        val limit = TEXT_PREVIEW_MAX_BYTES
                        val bytes = readTextBytes(reader.inputStream(), limit + 1)
                        textTruncated = bytes.size > limit
                        text = decodeText(if (textTruncated) bytes.copyOf(limit) else bytes)
                    }
                } ?: run { failed = true }
            } catch (e: Exception) {
                failed = true
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                // 第247批：预览标题长名手动截断（完整名在正文区仍可读，标题不再单行截尾丢扩展名）
                title = { Text(DialogText.dialogTitleText(node.name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回", modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) })
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            when {
                failed -> Text(LoadFeedback.previewStateLabel(true, isImage), color = MaterialTheme.colorScheme.error)
                isImage && bitmap == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(); Spacer(Modifier.height(12.dp)); Text(LoadFeedback.previewStateLabel(false, true), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                isImage -> Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = VaultPreviewRules.imagePreviewDescription573(node.name),
                    modifier = Modifier.fillMaxSize()
                )
                text == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(); Spacer(Modifier.height(12.dp)); Text(LoadFeedback.previewStateLabel(false, false), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                else -> Column(modifier = Modifier.fillMaxSize()) {
                    if (textTruncated) {
                        Text(
                            "文件较大，仅预览前 2 MB 内容",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    // 第573批：保险箱文本不得长按选文复制到剪贴板（与小说侧恒禁止口径同源），此函数恒 false 守卫容器选择
                    Box(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { if (!VaultPreviewRules.textPreviewSelectable573()) contentDescription = "保险箱文本预览，内容不可复制" }) {
                        Text(
                            text = text!!,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

// ---------------- 小部件与工具 ----------------

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    // 第405批：输入时内联分词错误（后缀位与错误行共用纯逻辑）；重命名未改名与新建空名同此前口径不误报于初始态
    // 保险箱重命名主名为空属新建以外的既有拦截面，此处只把非法与过长即时显形，空名仍由按钮禁用通道表达
    val nameError405 = me.zhanghai.android.files.util.FileNameRules.vaultNameError405(name)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                // 第 159 批：粘贴多行/超长文本时折叠空白并截断，避免脏名直达 VaultManager 后端拦截
                onValueChange = { name = ClipboardPasteRules.toSingleLineName(it) },
                label = { Text("名称") },
                supportingText = {
                    if (nameError405 != null && name.isNotBlank()) {
                        Text(nameError405)
                    }
                },
                isError = nameError405 != null && name.isNotBlank(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank() && nameError405 == null) onConfirm(name) }),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && nameError405 == null,
                onClick = { onConfirm(name) }
            ) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

private const val IMAGE_PREVIEW_MAX_BYTES = 64 * 1024 * 1024
private const val IMAGE_PREVIEW_MAX_DIMEN = 2048
private const val TEXT_PREVIEW_MAX_BYTES = 2 * 1024 * 1024
private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
private val TEXT_EXTS = setOf(
    "txt", "md", "json", "xml", "csv", "log", "ini", "conf", "yml", "yaml", "html", "htm", "srt", "lrc", "ts", "tsx"
)
// 第124批：第二份视频集合删除，统一走 MediaFileClassifier.VIDEO_EXTS（见 OpenRouteGuard.isVideoRouteExtension）

private fun extensionOf(name: String): String =
    name.substringAfterLast('.', "").lowercase(Locale.ROOT)

private fun isImageFile(name: String): Boolean = extensionOf(name) in IMAGE_EXTS
private fun isTextFile(name: String): Boolean = extensionOf(name) in TEXT_EXTS
private fun isVideoFile(name: String): Boolean = OpenRouteGuard.isVideoRouteExtension(extensionOf(name))
private fun isPreviewable(name: String): Boolean = isImageFile(name) || isTextFile(name)

private fun fileIcon(name: String): ImageVector = when (extensionOf(name)) {
    in IMAGE_EXTS -> Icons.Filled.Image
    in TEXT_EXTS -> Icons.Filled.Description
    in MediaFileClassifier.VIDEO_EXTS -> Icons.Filled.Movie
    else -> Icons.Filled.InsertDriveFile
}

private fun formatSize(bytes: Long): String = MediaSize.formatBytes(bytes)

// Batch113: single shared formatter instance instead of allocating SimpleDateFormat per row bind (thread-confined UI formatting)
private val vaultRowTimeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)

// 第197批：未知时间（<=0 或超 9999 年）不显行时间，baseLine 省略该段，避免显示 1970-01-01 误导
private fun formatTime(time: Long): String =
    if (VaultRowInfo.isKnownRowTime(time)) vaultRowTimeFormatter.format(Date(time)) else ""

private fun formatEta(seconds: Long): String {
    if (seconds < 1) return "不到 1 秒"
    if (seconds < 60) return "${seconds} 秒"
    val minutes = seconds / 60
    if (minutes < 60) {
        val s = seconds % 60
        return if (s > 0) "${minutes} 分 ${s} 秒" else "${minutes} 分钟"
    }
    val hours = minutes / 60
    val m = minutes % 60
    return if (m > 0) "${hours} 小时 ${m} 分" else "${hours} 小时"
}

private fun readTextBytes(input: java.io.InputStream, limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (total < limit) {
        val n = input.read(buffer, 0, minOf(buffer.size, limit - total))
        if (n < 0) break
        out.write(buffer, 0, n)
        total += n
    }
    return out.toByteArray()
}

// 第309批：与本地阅读器及文本编辑器同口径，先识别编码（含 BOM 与无 BOM UTF-16）再剥 BOM 解码。
// 旧口径严格 UTF-8 优先会把纯 ASCII 的 UTF-16 文本当 UTF-8 显示为满屏空字符，且 UTF-8 BOM 会留进预览文本。
private fun decodeText(bytes: ByteArray): String {
    val charsetName = TextEncodingRules.detectCharsetName(bytes)
    return TextEncodingRules.decodeBytes(bytes, charsetName)
}

/** 修改暗码对话框：旧/新/确认三输入（密码遮罩），两次新暗码一致才提交；Argon2 在后台线程，处理中防重复点击。 */
@Composable
private fun ChangePasscodeDialog(onDismiss: () -> Unit, onResult: (VaultChangePasscodeResult) -> Unit) {
    val scope = rememberCoroutineScope()
    var oldPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<PasscodeChange.ChangeFormError?>(null) }
    // 第 110 批：三步改密焦点推进（旧 -> 新 -> 确认 -> 提交），焦点请求器在对话框前声明
    val newPassRequester = remember { FocusRequester() }
    val confirmPassRequester = remember { FocusRequester() }
    fun submitChangePasscode() {
        if (busy) return
        val formErr = PasscodeChange.validateInputs(oldPass, newPass, confirmPass)
        if (formErr != null) {
            formError = formErr
            return
        }
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    VaultManager.changePasscode(oldPass, newPass)
                } catch (e: Exception) {
                    VaultChangePasscodeResult.WRITE_FAILED
                }
            }
            busy = false
            onResult(result)
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("修改暗码") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = oldPass, onValueChange = { if (me.zhanghai.android.files.vault.PasscodeInputRules.acceptsChange(oldPass, it)) oldPass = it }, label = { Text("旧暗码") },
                    singleLine = true, enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { newPassRequester.requestFocus() }),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPass, onValueChange = { if (me.zhanghai.android.files.vault.PasscodeInputRules.acceptsChange(newPass, it)) newPass = it }, label = { Text(me.zhanghai.android.files.vault.PasscodeInputRules.newPasscodeLabel("新暗码")) },
                    singleLine = true, enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { confirmPassRequester.requestFocus() }),
                    visualTransformation = PasswordVisualTransformation(),
                    // 第530批：新暗码不足下限时字段下错误色长度行（纯逻辑见 PasscodeChange.newPasscodeTooShortLine530，与创建页268同口径）
                    supportingText = { val l530 = PasscodeChange.newPasscodeTooShortLine530(newPass); if (l530.isNotEmpty()) Text(l530, color = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.fillMaxWidth().focusRequester(newPassRequester)
                )
                OutlinedTextField(
                    value = confirmPass, onValueChange = { if (me.zhanghai.android.files.vault.PasscodeInputRules.acceptsChange(confirmPass, it)) confirmPass = it }, label = { Text("再输入一次新暗码") },
                    singleLine = true, enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitChangePasscode() }),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().focusRequester(confirmPassRequester)
                )
                if (formError != null) {
                    Text(
                        when (formError) {
                            PasscodeChange.ChangeFormError.NEW_TOO_SHORT -> "新暗码至少 6 位"
                            PasscodeChange.ChangeFormError.SAME_AS_OLD -> "新暗码不能与旧暗码相同"
                            PasscodeChange.ChangeFormError.CONFIRM_MISMATCH -> "两次输入的新暗码不一致"
                            else -> "请检查输入"
                        },
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (busy) Text("正在修改暗码，请稍候…", style = MaterialTheme.typography.labelMedium)
            }
        },
        confirmButton = {
            TextButton(
                // 第530批：确认门与 validateInputs 三闸同源（纯逻辑见 PasscodeChange.canSubmitChange530）
                enabled = !busy && PasscodeChange.canSubmitChange530(oldPass, newPass, confirmPass),
                onClick = { submitChangePasscode() },
                // 第530批：禁用原因读屏（与501解锁钮同分工，纯逻辑见 changeButtonStateDescription530）
                modifier = Modifier.semantics { stateDescription = PasscodeChange.changeButtonStateDescription530(oldPass, newPass, confirmPass, busy) }
            ) { Text(if (busy) "修改中…" else "确认修改") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") } }
    )
}

/** 完整性校验对话框：后台线程流式解密校验，显示进度条+当前文件，校验中可取消；完成后展示摘要与可滚动问题列表。 */
@Composable
private fun VaultVerifyDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<VaultVerifyProgress?>(null) }
    var result by remember { mutableStateOf<VaultIntegrity.Result?>(null) }
    var cancelRequested by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                VaultManager.verifyIntegrity(
                    onProgress = { p -> scope.launch(Dispatchers.Main) { progress = p } },
                    isCancelled = { cancelRequested }
                )
            }
            running = false
            result = res
        }
    }
    DisposableEffect(Unit) { onDispose { cancelRequested = true } }
    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = { Text("完整性校验") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (running) {
                    val p = progress
                    Text(if (p == null) "正在开始校验…" else VaultIntegrity.verifyProgressLine463(p), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (p != null && p.totalFiles > 0) {
                        LinearProgressIndicator(progress = { p.checkedFiles.toFloat() / p.totalFiles.toFloat() }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    // 第247批：运行中正文区不再另设同文取消按钮（底部 dismissButton 为唯一取消入口防双显混淆）
                    if (DialogText.shouldShowBodyCancelButton(running)) {
                        TextButton(onClick = { cancelRequested = true }) { Text("取消校验") }
                    }
                } else {
                    when (val res = result) {
                        is VaultIntegrity.Result.Complete -> {
                            if (res.issues.isEmpty()) {
                                Text(VaultIntegrity.completeSummary(res.checkedFiles), style = MaterialTheme.typography.titleSmall)
                            } else {
                                Text("校验完成：已校验 ${res.checkedFiles} 个文件，发现 ${res.issues.size} 个问题", style = MaterialTheme.typography.titleSmall)
                            }
                            if (res.issues.isNotEmpty()) {
                                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                                    // 第290批：问题行展示经 displayIssues 上限截断，摘要计数仍以 issues.size 为准
                                    VaultIntegrity.displayIssues(res.issues).forEach { issue ->
                                        Text(VaultIntegrity.issueLine(issue), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    val truncLine = VaultIntegrity.truncatedIssueLine(res.issues)
                                    if (truncLine.isNotEmpty()) {
                                        Text(truncLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        is VaultIntegrity.Result.Cancelled -> {
                            Text(VaultIntegrity.cancelledSummary463(res.checkedFiles, res.totalFiles, res.issues.size))
                            if (res.issues.isNotEmpty()) {
                                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                                    // 第290批：问题行展示经 displayIssues 上限截断，摘要计数仍以 issues.size 为准
                                    VaultIntegrity.displayIssues(res.issues).forEach { issue ->
                                        Text(VaultIntegrity.issueLine(issue), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    val truncLine = VaultIntegrity.truncatedIssueLine(res.issues)
                                    if (truncLine.isNotEmpty()) {
                                        Text(truncLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        VaultIntegrity.Result.NotUnlocked -> Text("保险箱未解锁或已上锁，校验已安全中止。")
                        null -> Text("正在校验…")
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = !running, onClick = onDismiss) { Text("关闭") } },
        dismissButton = { if (running) TextButton(onClick = { cancelRequested = true }) { Text("取消校验") } }
    )
}

/** 把系统选择器返回的 Uri 拷入应用 cache 供备份校验/导入读取（仅计算副本，导入完成后由调用方删除或随缓存清理）。 */
private fun copyUriToCache(context: Context, uri: android.net.Uri): File? {
    val dir = File(context.cacheDir, "vault_backup_in").apply { mkdirs() }
    val safeName = "backup-${System.nanoTime()}.zip"
    val dest = File(dir, safeName)
    return try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { out -> input.copyTo(out) }
        } ?: return null
        dest
    } catch (e: Exception) {
        runCatching { dest.delete() }
        null
    }
}
