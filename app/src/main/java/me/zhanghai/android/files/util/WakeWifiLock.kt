/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.util

import android.net.wifi.WifiManager
import android.os.PowerManager
import me.zhanghai.android.files.app.powerManager
import me.zhanghai.android.files.app.wifiManager

class WakeWifiLock(tag: String) {
    private val wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, tag)
        .apply { setReferenceCounted(false) }
    private val wifiLock =
        wifiManager.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, tag)
            .apply { setReferenceCounted(false) }

    // 第185批：获取带安全超时（十分钟）防异常未释放持续耗电；释放前查 isHeld 防重复释放抛异常；任务计数归零才释放的收敛口径在服务层把关。
    var isAcquired: Boolean = false
        get() = wakeLock.isHeld
        set(value) {
            if (value) {
                if (!wakeLock.isHeld) {
                    wakeLock.acquire(me.zhanghai.android.files.filejob.BackgroundPowerRules.wakeLockTimeoutMs(0L))
                }
                if (!wifiLock.isHeld) {
                    wifiLock.acquire()
                }
            } else {
                if (wifiLock.isHeld) {
                    wifiLock.release()
                }
                if (wakeLock.isHeld) {
                    wakeLock.release()
                }
            }
        }
}
