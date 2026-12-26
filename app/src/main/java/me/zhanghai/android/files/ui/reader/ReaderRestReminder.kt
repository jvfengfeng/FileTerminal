package me.zhanghai.android.files.ui.reader

import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import kotlinx.coroutines.delay

/** 阅读休息提醒的纯逻辑：档位为关闭 / 30 / 60 分钟（阈值毫秒），非法存量回退默认 30 分钟。
 *  小说 / 漫画 / PDF 共用同一档位设置（独立 prefs 文件 reader_rest_prefs，键 rest_reminder_minutes）
 *  与同一计时组件 ReadingRestGuard。 */
object ReaderRestReminder {
    const val PREF_FILE = "reader_rest_prefs"
    const val PREF_KEY = "rest_reminder_minutes"
    const val DEFAULT_MINUTES = 30
    const val OFF_MINUTES = 0
    val OPTIONS_MINUTES = listOf(0, 30, 60)

    fun restoreMinutes(raw: Int): Int = if (raw in OPTIONS_MINUTES) raw else DEFAULT_MINUTES

    /** 提醒阈值（毫秒）；档位关闭时返回 0。非法档位先经 restoreMinutes 钳制。 */
    fun thresholdMs(limitMinutes: Int): Long = restoreMinutes(limitMinutes) * 60_000L

    /** 累计阅读时长达到阈值且未关闭时应提示。elapsedMs 为本次会话累计的前台阅读时长。 */
    fun shouldPrompt(elapsedMs: Long, limitMinutes: Int): Boolean {
        val threshold = thresholdMs(limitMinutes)
        return threshold > 0L && elapsedMs >= threshold
    }

    fun limitLabel(limitMinutes: Int): String = when (val m = restoreMinutes(limitMinutes)) {
        OFF_MINUTES -> "关闭"
        else -> "$m 分钟"
    }
}

/** 连续阅读休息提醒：仅在界面 STARTED（前台）期间累计时长，退后台暂停累计；
 *  满设定分钟时温和弹窗——「继续阅读」重新计时，「休息一下」退出阅读器。同一会话每满一个周期提示一次。 */
@Composable
fun ReadingRestGuard(sessionKey: String, limitMinutes: Int, onRest: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var started by remember(sessionKey) { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    var accumulatedMs by remember(sessionKey) { mutableStateOf(0L) }
    var segmentStartMs by remember(sessionKey) { mutableStateOf(System.currentTimeMillis()) }
    var showPrompt by remember(sessionKey) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, sessionKey) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    started = true
                    segmentStartMs = System.currentTimeMillis()
                }
                Lifecycle.Event.ON_STOP -> {
                    if (segmentStartMs > 0L) {
                        accumulatedMs += (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
                        segmentStartMs = 0L
                    }
                    started = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (segmentStartMs > 0L) {
                accumulatedMs += (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
                segmentStartMs = 0L
            }
        }
    }

    LaunchedEffect(sessionKey, limitMinutes, started, showPrompt) {
        if (!started || showPrompt || ReaderRestReminder.thresholdMs(limitMinutes) <= 0L) return@LaunchedEffect
        while (true) {
            delay(1_000L)
            val elapsed = accumulatedMs + if (segmentStartMs > 0L) (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L) else 0L
            if (ReaderRestReminder.shouldPrompt(elapsed, limitMinutes)) {
                showPrompt = true
                break
            }
        }
    }

    if (showPrompt) {
        val minutes = ReaderRestReminder.restoreMinutes(limitMinutes)
        AlertDialog(
            onDismissRequest = {
                // 点外部关闭等同「继续阅读」：重新计时，不打断阅读
                accumulatedMs = 0L
                segmentStartMs = System.currentTimeMillis()
                showPrompt = false
            },
            title = { Text("休息一下") },
            text = { Text("已经连续阅读约 $minutes 分钟啦，起来活动活动、眺望远处，眼睛也需要休息一下哦。") },
            confirmButton = {
                TextButton(onClick = { onRest() }) { Text("休息一下") }
            },
            dismissButton = {
                TextButton(onClick = {
                    accumulatedMs = 0L
                    segmentStartMs = System.currentTimeMillis()
                    showPrompt = false
                }) { Text("继续阅读") }
            }
        )
    }
}
