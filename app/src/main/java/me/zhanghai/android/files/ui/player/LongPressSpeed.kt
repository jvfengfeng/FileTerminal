package me.zhanghai.android.files.ui.player

/** 长按画面临时加速的状态逻辑（纯逻辑，无 Android 依赖）：
 *  按住时有效倍速为 max(原倍速, 2.0)，松开恢复原倍速；原倍速很高时不降速。
 *  临时倍速不写入倍速记忆（player_progress），与倍速菜单记忆互不冲突。 */
object LongPressSpeed {
    const val BOOST_SPEED = 2.0f

    /** 按下中的有效倍速。 */
    fun speedWhilePressed(baseSpeed: Float): Float {
        val base = if (baseSpeed.isFinite()) baseSpeed else PlaybackSpeed.DEFAULT_SPEED
        return maxOf(base, BOOST_SPEED)
    }

    /** 松开后的恢复倍速（即按住前由倍速菜单确定的原倍速）。 */
    fun speedAfterRelease(baseSpeed: Float): Float =
        if (baseSpeed.isFinite()) baseSpeed else PlaybackSpeed.DEFAULT_SPEED

    /** 是否处于加速中（原倍速已 >= 2.0 时按下不算提速，按下/松开均不改变倍速）。 */
    fun isBoosting(baseSpeed: Float): Boolean =
        speedWhilePressed(baseSpeed) > speedAfterRelease(baseSpeed)

    /** 长按加速控制器：保存按下前的原倍速，松开/取消时恢复；期间倍速菜单改档则以新档为原倍速。 */
    class Controller(initialBaseSpeed: Float) {
        var baseSpeed: Float = speedAfterRelease(initialBaseSpeed)
            private set
        var pressed: Boolean = false
            private set

        /** 当前应应用到播放器的倍速。 */
        val effectiveSpeed: Float
            get() = if (pressed) speedWhilePressed(baseSpeed) else baseSpeed

        fun onPress(): Float {
            pressed = true
            return effectiveSpeed
        }

        fun onRelease(): Float {
            pressed = false
            return effectiveSpeed
        }

        // 第224批：菜单改档须同步控制器原速并由调用方立即按 effectiveSpeed 套用（长按中不降回 1.0）；
        // 未按住时 effectiveSpeed 即新原速，行为不变。调用方单写套用点，见 PlayerActivity。
        fun onBaseSpeedChanged(newBaseSpeed: Float): Float {
            baseSpeed = speedAfterRelease(newBaseSpeed)
            return effectiveSpeed
        }
    }
}
