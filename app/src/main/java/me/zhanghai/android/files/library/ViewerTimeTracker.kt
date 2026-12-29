package me.zhanghai.android.files.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
// lifecycle 2.7.0 中 LocalLifecycleOwner 仍在 ui.platform 包（2.8 才迁到 lifecycle.compose），与项目锁定的 2.7.0 对齐
import androidx.compose.ui.platform.LocalLifecycleOwner
import kotlinx.coroutines.delay

/**
 * 查看器前台时长累计：仅在 STARTED 时每 10 秒写入一次增量到 MediaLibrary，
 * onDispose（离开页面）补记不足 10 秒的尾差。视频查看器应改用播放状态计时，不用本组件。
 */
@Composable
fun ViewerForegroundTime(key: String) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var started by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    // 第216批：前台秒数先记入 pending，息屏或切后台时立即补记尾差，不等整10秒批或页面关闭才落账（进程被杀时尾差不丢）
    var pendingMs by remember(key) { mutableStateOf(0L) }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> started = true
                Lifecycle.Event.ON_STOP -> {
                    // 第216批：进后台前先补记未满10秒的尾差，息屏/切后台时长不计入（只补记已在前台累积的 pending）
                    val tail = MediaLibraryQuery.clampSpentDelta(pendingMs)
                    if (tail > 0) { MediaLibrary.addSpentMs(key, tail); pendingMs = 0L }
                    started = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(key, started) {
        if (!started) return@LaunchedEffect
        while (true) {
            delay(10_000L)
            pendingMs += 10_000L
            val delta = MediaLibraryQuery.clampSpentDelta(pendingMs)
            if (delta > 0) { MediaLibrary.addSpentMs(key, delta); pendingMs = 0L }
        }
    }
    DisposableEffect(key) {
        onDispose {
            val delta = MediaLibraryQuery.clampSpentDelta(pendingMs)
            if (delta > 0) MediaLibrary.addSpentMs(key, delta)
        }
    }
}
