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
    // CI #312 修复：自定义取值与赋值属性无后备字段，不可带初始值（编译器报错），故声明不带初始值，初值由取值器按锁实际持有态返回。
    var isAcquired: Boolean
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
