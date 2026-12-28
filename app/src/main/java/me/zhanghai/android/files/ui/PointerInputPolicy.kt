package me.zhanghai.android.files.ui

// 第189批：鼠标与触控板纯判定（右键菜单、捏合缩放、悬停态），与 Compose 接线同口径可单测。
object PointerInputPolicy {

    // 次键（右键或触控板副按钮）按下即等同长按菜单；主次两键均由点击链触发时按各自语义处理。
    fun secondaryActsAsLongPress(isSecondaryButton: Boolean, isPressed: Boolean): Boolean =
        isSecondaryButton && isPressed

    // 捏合缩放：以手势起始倍率为基乘本次缩放因子再钳制；起始倍率非有限数回退 1.0。
    fun pinchScale(startScale: Float, zoomChange: Float): Float {
        val base = if (startScale.isFinite()) startScale else 1.0f
        val next = base * zoomChange
        return if (!next.isFinite()) 1.0f else next.coerceIn(1.0f, 4.0f)
    }

    // 悬停背景：多选选中态优先，悬停次之，未选未悬停透明；三态互不混淆。
    fun hoverBackgroundAlpha(selected: Boolean, hovered: Boolean): Float =
        when {
            selected -> 1.0f
            hovered -> 0.08f
            else -> 0.0f
        }
}
