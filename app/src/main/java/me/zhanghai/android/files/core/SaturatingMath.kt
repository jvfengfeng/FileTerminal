package me.zhanghai.android.files.core

/** 第141批：字节累加饱和口径（三层共用，置于 core 避免 vault→library 反向依赖）。
 *  两数均非负时结果钳到 Long.MAX_VALUE，绝不回绕为负数；负数入参按 0。 */
object SaturatingMath {
    fun add(a: Long, b: Long): Long {
        val x = a.coerceAtLeast(0L); val y = b.coerceAtLeast(0L)
        return if (x > Long.MAX_VALUE - y) Long.MAX_VALUE else x + y
    }
}
