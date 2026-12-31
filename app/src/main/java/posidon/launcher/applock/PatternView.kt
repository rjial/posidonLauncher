package posidon.launcher.applock

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import posidon.android.conveniencelib.dp
import posidon.launcher.Global
import posidon.launcher.tools.vibrate
import kotlin.math.hypot
import kotlin.math.min

/**
 * 3 by 3 grid of dots. The pattern is reported as the indices of the connected dots
 */
@SuppressLint("ViewConstructor")
class PatternView(context: Context, private val onEntered: (String) -> Unit) : View(context) {

    private val selected = ArrayList<Int>()
    private var pointerX = 0f
    private var pointerY = 0f
    private var isDrawing = false

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Global.accentColor
        style = Paint.Style.STROKE
        strokeWidth = dp(6)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun dotX(i: Int) = width * (i % 3 * 2 + 1) / 6f
    private fun dotY(i: Int) = height * (i / 3 * 2 + 1) / 6f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = min(dp(300).toInt(), MeasureSpec.getSize(widthMeasureSpec))
        setMeasuredDimension(size, size)
    }

    fun clear() {
        selected.clear()
        isDrawing = false
        invalidate()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else 0.4f
    }

    private fun select(i: Int) {
        if (i in selected) return
        // Dots that get passed over are also included, like in the system's pattern lock
        selected.lastOrNull()?.let { last ->
            val columns = last % 3 + i % 3
            val rows = last / 3 + i / 3
            if (columns % 2 == 0 && rows % 2 == 0) {
                val middle = rows / 2 * 3 + columns / 2
                if (middle !in selected) selected.add(middle)
            }
        }
        selected.add(i)
        context.vibrate()
    }

    private fun selectAt(x: Float, y: Float) {
        for (i in 0 until 9)
            if (hypot(x - dotX(i), y - dotY(i)) < width / 9f) select(i)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                clear()
                isDrawing = true
                selectAt(event.x, event.y)
            }
            MotionEvent.ACTION_MOVE -> if (isDrawing) {
                for (h in 0 until event.historySize)
                    selectAt(event.getHistoricalX(h), event.getHistoricalY(h))
                selectAt(event.x, event.y)
            }
            MotionEvent.ACTION_UP -> if (isDrawing) {
                isDrawing = false
                if (selected.isNotEmpty()) onEntered(selected.joinToString(""))
            }
            MotionEvent.ACTION_CANCEL -> clear()
        }
        pointerX = event.x
        pointerY = event.y
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        for (i in 1 until selected.size)
            canvas.drawLine(dotX(selected[i - 1]), dotY(selected[i - 1]), dotX(selected[i]), dotY(selected[i]), linePaint)
        if (isDrawing && selected.isNotEmpty())
            canvas.drawLine(dotX(selected.last()), dotY(selected.last()), pointerX, pointerY, linePaint)
        for (i in 0 until 9) {
            val isSelected = i in selected
            dotPaint.color = if (isSelected) Global.accentColor else 0xffffffff.toInt()
            canvas.drawCircle(dotX(i), dotY(i), dp(if (isSelected) 12 else 8), dotPaint)
        }
    }
}
