package com.example.checkin

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import java.util.Calendar
import java.util.Locale

/** 自绘月历:周日为一周起点,显示上/下月补位日期。 */
class CalendarView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) :
    View(ctx, attrs) {

    var onTap: ((String) -> Unit)? = null
    var onLongTap: ((String) -> Unit)? = null

    private val keys = arrayOfNulls<String>(42)
    private val days = IntArray(42)
    private val inMonth = BooleanArray(42)
    private var rows = 5

    private val pad = 28f * resources.displayMetrics.density
    private val cPrimary = ctx.getColor(R.color.c_primary)
    private val cOnPrimary = ctx.getColor(R.color.c_on_primary)
    private val cText = ctx.getColor(R.color.c_text)
    private val cDim = ctx.getColor(R.color.c_dim)
    private val cOutside = ctx.getColor(R.color.c_outside)

    private val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cPrimary }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = cPrimary
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val weekNames = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    private val detector = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            hit(e.x, e.y)?.let { onTap?.invoke(it) }
            return true
        }
        override fun onLongPress(e: MotionEvent) {
            hit(e.x, e.y)?.let {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onLongTap?.invoke(it)
            }
        }
    })

    fun setMonth(year: Int, month: Int) {
        val c = Calendar.getInstance()
        c.clear()
        c.set(year, month, 1)
        val first = c.get(Calendar.DAY_OF_WEEK) - 1
        val dim = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        rows = (first + dim + 6) / 7
        c.add(Calendar.DAY_OF_MONTH, -first)
        for (i in 0 until 42) {
            keys[i] = String.format(
                Locale.US, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
            )
            days[i] = c.get(Calendar.DAY_OF_MONTH)
            inMonth[i] = c.get(Calendar.MONTH) == month && c.get(Calendar.YEAR) == year
            c.add(Calendar.DAY_OF_MONTH, 1)
        }
        invalidate()
    }

    private fun cell() = (width - 2 * pad) / 7f
    private fun headerH() = cell() * 0.7f
    private fun rowH() = cell() * 1.2f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val cell = (w - 2 * pad) / 7f
        setMeasuredDimension(w, (cell * 0.7f + cell * 1.2f * 6).toInt())
    }

    private fun baseline(cy: Float, p: Paint): Float {
        val fm = p.fontMetrics
        return cy - (fm.ascent + fm.descent) / 2f
    }

    override fun onDraw(canvas: Canvas) {
        val cell = cell()
        val hh = headerH()
        val rh = rowH()

        // 星期标题
        txt.typeface = Typeface.DEFAULT_BOLD
        txt.textSize = cell * 0.3f
        for (col in 0 until 7) {
            txt.color = if (col == 0 || col == 6) cDim else cText
            canvas.drawText(weekNames[col], pad + cell * (col + 0.5f), baseline(hh / 2f, txt), txt)
        }

        // 日期
        val r = cell * 0.46f
        val now = Calendar.getInstance()
        val todayKey = String.format(
            Locale.US, "%04d-%02d-%02d",
            now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)
        )
        ring.strokeWidth = cell * 0.045f
        for (i in 0 until rows * 7) {
            val col = i % 7
            val row = i / 7
            val cx = pad + cell * (col + 0.5f)
            val cy = hh + rh * (row + 0.5f)
            val n = Store.count(keys[i]!!)
            val num = days[i].toString()
            if (n > 0) {
                canvas.drawCircle(cx, cy, r, circle)
                txt.color = cOnPrimary
                txt.typeface = Typeface.DEFAULT_BOLD
                txt.textSize = cell * 0.36f
                if (n >= 2) {
                    canvas.drawText(num, cx, baseline(cy - cell * 0.09f, txt), txt)
                    txt.textSize = cell * 0.2f
                    canvas.drawText("x$n", cx, baseline(cy + cell * 0.24f, txt), txt)
                } else {
                    canvas.drawText(num, cx, baseline(cy, txt), txt)
                }
            } else {
                if (keys[i] == todayKey) {
                    // 今天:空心圆环提示
                    canvas.drawCircle(cx, cy, r - ring.strokeWidth / 2f, ring)
                }
                txt.color = if (inMonth[i]) cText else cOutside
                txt.typeface = Typeface.DEFAULT
                txt.textSize = cell * 0.34f
                canvas.drawText(num, cx, baseline(cy, txt), txt)
            }
        }
    }

    private fun hit(x: Float, y: Float): String? {
        val cell = cell()
        val hh = headerH()
        val rh = rowH()
        if (x < pad || x > width - pad || y < hh) return null
        val col = ((x - pad) / cell).toInt().coerceIn(0, 6)
        val row = ((y - hh) / rh).toInt()
        if (row >= rows) return null
        return keys[row * 7 + col]
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = detector.onTouchEvent(event)
}
