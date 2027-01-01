/*
 * Copyright (c) 2024 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import me.zhanghai.android.files.R

// B421 gutter editor: draws line numbers in the left padding gutter aligned to layout line tops, no overlap with text because gutter width reserves digit count plus padding
class LineNumberScrollingChildEditText : ScrollingChildEditText {
    constructor(context: Context) : super(context)
    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

    private val gutterPaint421 = Paint(Paint.ANTI_ALIAS_FLAG)
    init {
        gutterPaint421.typeface = typeface
        gutterPaint421.textSize = textSize * 0.8125f
        val gutterColor421 = context.getColorCompat421()
        gutterPaint421.color = gutterColor421
        setPadding(computeInitialPaddingLeft421(), paddingTop, paddingRight, paddingBottom)
    }

    private fun Context.getColorCompat421(): Int {
        val typed421 = obtainStyledAttributes(intArrayOf(android.R.attr.textColorSecondary))
        val resolved421 = try {
            typed421.getColor(0, 0xFF000000.toInt())
        } finally {
            typed421.recycle()
        }
        return resolved421
    }

    private fun computeInitialPaddingLeft421(): Int {
        val digits421 = 3
        val digitWidth421 = gutterPaint421.measureText("0")
        val gutterWidth421 = digitWidth421 * digits421 + digitWidth421
        return (paddingLeft + gutterWidth421).toInt()
    }

    fun gutterWidthPx421(): Float {
        val lastNumber421 = (lineCount.coerceAtLeast(1)).toString()
        // B436：预留当前行圆点标记宽度，标记绘制不越界挤压正文
        return gutterPaint421.measureText(lastNumber421) + gutterPaint421.measureText("0") + gutterPaint421.measureText("● ")
    }

    override fun onTextChanged(text: CharSequence?, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        val desired421 = computeDesiredPaddingLeft421()
        if (desired421 != paddingLeft) {
            setPadding(desired421, paddingTop, paddingRight, paddingBottom)
            requestLayout()
        }
    }

    private fun computeDesiredPaddingLeft421(): Int {
        val base421 = resources.getDimensionPixelSize(R.dimen.screen_edge_margin)
        val gutter421 = gutterWidthPx421().toInt()
        return base421 + gutter421
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val layout421 = layout ?: return
        val firstVisible421 = layout421.getLineForVertical(scrollY)
        val lastVisible421 = layout421.getLineForVertical(scrollY + height)
        val start421 = maxOf(0, firstVisible421)
        val end421 = minOf(layout421.lineCount - 1, lastVisible421)
        if (end421 < start421) return
        val right421 = computeDesiredPaddingLeft421().toFloat() - gutterPaint421.measureText("0") * 0.5f
        val ascent421 = gutterPaint421.fontMetrics.ascent
        // B436：当前光标行行号加粗并前置圆点标记，与普通行号三通道分辨（圆点仅绘于视口内时不挤压正文：槽位预留一位数字宽）
        val currentLine436 = layout421.getLineForOffset(selectionStart.coerceIn(0, (text?.length ?: 1) - 1).coerceAtLeast(0))
        val previousStyle436 = gutterPaint421.typeface
        val previousColor436 = gutterPaint421.color
        for (line421 in start421..end421) {
            val baseline421 = layout421.getLineTop(line421).toFloat() - scrollY.toFloat() - ascent421
            val isCurrent436 = line421 == currentLine436
            val label436 = if (isCurrent436) "● " + (line421 + 1) else (line421 + 1).toString()
            if (isCurrent436) {
                gutterPaint421.typeface = android.graphics.Typeface.create(previousStyle436, android.graphics.Typeface.BOLD)
            }
            val numberWidth421 = gutterPaint421.measureText(label436)
            canvas.drawText(label436, right421 - numberWidth421, baseline421, gutterPaint421)
            if (isCurrent436) {
                gutterPaint421.typeface = previousStyle436
            }
        }
        gutterPaint421.typeface = previousStyle436
        gutterPaint421.color = previousColor436
    }
}
