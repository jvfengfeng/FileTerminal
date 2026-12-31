package me.zhanghai.android.files.ui.media

import android.app.Dialog
import android.content.Context
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.core.ui.AppTheme
import me.zhanghai.android.files.library.FileHash
import me.zhanghai.android.files.vault.VaultManager
import java.io.File
import java.io.FileInputStream
import me.zhanghai.android.files.util.copyText
import me.zhanghai.android.files.app.clipboardManager

/**
 * SHA-256 校验弹窗（第 56 批）：本地文件行菜单与保险箱文件菜单共用同一界面。
 * - 本地：File(absPath) 流式读；保险箱：VaultManager.openReader 的解密流（中途上锁安全中止），不落明文。
 * - 后台（IO 线程）分块计算，大文件显示进度百分比，可取消；失败（文件被删/读错）明确报错不崩。
 * - 结果显示完整十六进制串 + 文件大小，提供「复制」按钮；粘贴期望值实时比对（忽略大小写与空白）。
 */
object FileHashDialog {

    fun createDialog(context: Context, fileName: String, absPath: String): Dialog =
        build(context, HashSource.Local(fileName, absPath))

    fun createVaultDialog(context: Context, fileName: String, nodeId: String, sizeBytes: Long): Dialog =
        build(context, HashSource.Vault(fileName, nodeId, sizeBytes))

    private sealed class HashSource {
        abstract val fileName: String
        abstract val totalBytes: Long
        data class Local(override val fileName: String, val absPath: String) : HashSource() {
            override val totalBytes: Long get() = runCatching { File(absPath).length() }.getOrDefault(-1L)
        }
        data class Vault(override val fileName: String, val nodeId: String, override val totalBytes: Long) : HashSource()
    }

    private fun build(context: Context, source: HashSource): Dialog {
        val scope = CoroutineScope(Dispatchers.Main)
        var job: Job? = null
        // 用可组合函数承载界面状态；通过回调把计算任务的启停交给上层持有，避免弹窗被回收后仍在跑。
        val content: @Composable () -> Unit = { HashCheckContent(source, onJob = { job = it }, getJob = { job }) }
        val composeView = androidx.compose.ui.platform.ComposeView(context)
        // 让 ComposeView 认得宿主 Activity 的生命周期与保存状态注册表（弹窗窗口本身没有这些所有者）。
        var ownerCtx: Context? = context
        while (ownerCtx is android.content.ContextWrapper && ownerCtx !is androidx.activity.ComponentActivity) {
            ownerCtx = (ownerCtx as android.content.ContextWrapper).baseContext
        }
        if (ownerCtx is androidx.activity.ComponentActivity) {
            composeView.setViewTreeLifecycleOwner(ownerCtx)
            composeView.setViewTreeSavedStateRegistryOwner(ownerCtx)
        }
        composeView.setContent { AppTheme { content() } }
        val dialog = AlertDialog.Builder(context)
            .setTitle("哈希校验")
            .setView(composeView)
            .setNegativeButton(android.R.string.cancel) { _, _ -> job?.cancel() }
            .create()
        // 第175批：保险箱来源时本弹窗是独立 Dialog 窗口，宿主 Activity 的 FLAG_SECURE 不覆盖它；
        // 给窗口补 FLAG_SECURE 防截屏与最近任务缩略图泄漏文件名与哈希结果（本地来源不加）。
        if (source is HashSource.Vault) {
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        dialog.setOnDismissListener { job?.cancel() }
        return dialog
    }

    @Composable
    private fun HashCheckContent(source: HashSource, onJob: (Job?) -> Unit, getJob: () -> Job?) {
        var progressText by remember { mutableStateOf<String?>(null) }
        var resultHex by remember { mutableStateOf<String?>(null) }
        var resultSize by remember { mutableStateOf(-1L) }
        var errorText by remember { mutableStateOf<String?>(null) }
        var expected by remember { mutableStateOf("") }
        var computing by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val clipboard = LocalClipboardManager.current
        // 第194批：系统剪贴板复制所需 Context（Compose 剪贴板不支持敏感标记，改走系统 ClipboardManager 时用）
        val clipboardContext = androidx.compose.ui.platform.LocalContext.current

        fun startCompute() {
            if (computing) return
            computing = true
            errorText = null
            resultHex = null
            progressText = "正在计算…"
            val newJob = scope.launch {
                try {
                    val (hex, size) = withContext(Dispatchers.IO) {
                        compute(source) { done ->
                            progressText = FileHash.progressText(done, source.totalBytes)
                        }
                    }
                    resultHex = hex
                    resultSize = size
                    progressText = null
                } catch (e: FileHash.LockedException) {
                    errorText = "保险箱已上锁，哈希计算已中止"
                    progressText = null
                } catch (e: FileHash.CancelledException) {
                    errorText = "已取消计算"
                    progressText = null
                } catch (e: kotlinx.coroutines.CancellationException) {
                    errorText = "已取消计算"
                    progressText = null
                } catch (e: Exception) {
                    errorText = "计算失败：" + FileHash.errorText338(e.message ?: "文件被删或读取出错")
                    progressText = null
                } finally {
                    computing = false
                    onJob(null)
                }
            }
            onJob(newJob)
        }

        fun cancelCompute() {
            getJob()?.cancel()
            computing = false
            progressText = null
            errorText = "已取消计算"
        }

        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(source.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            if (computing) {
                CircularProgressIndicator()
                Spacer(Modifier.height(4.dp))
                Text(progressText ?: "正在计算…", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { cancelCompute() }) { Text("取消计算") }
            } else if (resultHex != null) {
                Text(FileHash.resultText(source.fileName, FileHash.displayHex(resultHex!!), resultSize), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                // 第194批：哈希结果经系统剪贴板复制（Compose ClipboardManager 不能写敏感标记）；保险箱来源标敏感，本地来源普通
                Button(onClick = { clipboardManager.copyText(FileHash.copyHex(resultHex!!), clipboardContext, sensitive = me.zhanghai.android.files.util.ClipboardPasteRules.shouldMarkHashSensitive(source is HashSource.Vault)) }) { Text("复制") }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = expected,
                    onValueChange = { expected = it },
                    label = { Text("粘贴期望的 SHA-256 进行比对") },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
                if (expected.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    val cmp = FileHash.compare(resultHex!!, expected)
                    Text(
                        FileHash.compareText(cmp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (cmp == FileHash.Compare.MATCH) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.error
                    )
                }
            } else {
                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                }
                Button(onClick = { startCompute() }) { Text("开始计算") }
            }
        }
    }

    private fun compute(source: HashSource, onProgress: (Long) -> Unit): Pair<String, Long> =
        when (source) {
            is HashSource.Local -> {
                val f = File(source.absPath)
                if (!f.exists()) throw java.io.FileNotFoundException("文件不存在：${source.absPath}")
                FileInputStream(f).use { input ->
                    FileHash.computeSha256(input, isCancelled = { Thread.currentThread().isInterrupted }, stillValid = { true }, onProgress = onProgress)
                }
            }
            is HashSource.Vault -> {
                val reader = VaultManager.openReader(source.nodeId)
                    ?: throw FileHash.LockedException()
                reader.use { r ->
                    FileHash.computeSha256(r.inputStream(), isCancelled = { Thread.currentThread().isInterrupted }, stillValid = { VaultManager.unlocked.value }, onProgress = onProgress)
                }
            }
        }
}
