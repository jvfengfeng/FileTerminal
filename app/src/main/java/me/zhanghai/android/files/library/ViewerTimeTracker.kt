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
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            started = when (event) {
                Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_STOP -> false
                else -> started
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var pendingMs by remember(key) { mutableStateOf(0L) }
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
