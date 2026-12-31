package com.example.checkin

import android.app.Activity
import android.app.AlertDialog
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {
    private var year = 0
    private var month = 0
    private lateinit var cal: CalendarView
    private lateinit var tvMonth: TextView
    private lateinit var tvTotal: TextView
    private lateinit var tvMonthCount: TextView
    private lateinit var swipe: GestureDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        setContentView(R.layout.activity_main)

        cal = findViewById(R.id.calendar)
        tvMonth = findViewById(R.id.tvMonth)
        tvTotal = findViewById(R.id.tvTotal)
        tvMonthCount = findViewById(R.id.tvMonthCount)

        val now = Calendar.getInstance()
        year = now.get(Calendar.YEAR)
        month = now.get(Calendar.MONTH)

        findViewById<ImageButton>(R.id.btnPrev).setOnClickListener { shift(-1) }
        findViewById<ImageButton>(R.id.btnNext).setOnClickListener { shift(1) }
        tvMonth.setOnClickListener { pickMonth() }
        findViewById<ImageButton>(R.id.btnCloud).setOnClickListener {
            startActivity(android.content.Intent(this, SettingsActivity::class.java))
        }

        cal.onTap = { key -> Store.add(key); changed() }
        cal.onLongTap = { key ->
            if (Store.count(key) > 0) {
                Store.clear(key)
                changed()
            }
        }

        // 整个页面左右滑动切换月份
        val dp = resources.displayMetrics.density
        swipe = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (abs(dx) > 80 * dp && abs(dx) > abs(dy) * 1.5f && abs(vx) > 600) {
                    shift(if (dx < 0) 1 else -1)
                    return true
                }
                return false
            }
        })
        refresh()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        swipe.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** d = +1 下个月,-1 上个月;日历带一个小滑动动画 */
    private fun shift(d: Int) {
        val c = Calendar.getInstance()
        c.clear()
        c.set(year, month, 1)
        c.add(Calendar.MONTH, d)
        year = c.get(Calendar.YEAR)
        month = c.get(Calendar.MONTH)
        refresh()
        val dist = 40f * resources.displayMetrics.density
        cal.animate().cancel()
        cal.translationX = d * dist
        cal.alpha = 0f
        cal.animate().translationX(0f).alpha(1f).setDuration(160).start()
    }

    private fun pickMonth() {
        val dp = resources.displayMetrics.density
        val yp = NumberPicker(this).apply {
            minValue = 1970
            maxValue = 2100
            value = year
            wrapSelectorWheel = false
        }
        val mp = NumberPicker(this).apply {
            minValue = 1
            maxValue = 12
            displayedValues = Array(12) { "${it + 1}月" }
            value = month + 1
            wrapSelectorWheel = true
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
            setPadding((16 * dp).toInt(), (8 * dp).toInt(), (16 * dp).toInt(), 0)
            val lp = { LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            addView(yp, lp())
            addView(mp, lp())
        }
        val dlg = AlertDialog.Builder(this)
            .setTitle("选择年月")
            .setView(box)
            .setNegativeButton("取消", null)
            .setPositiveButton("确定") { _, _ ->
                year = yp.value
                month = mp.value - 1
                refresh()
            }
            .create()
        dlg.show()
        dlg.window?.setBackgroundDrawable(GradientDrawable().apply {
            setColor(getColor(R.color.c_surface))
            cornerRadius = 28 * dp
        })
        val primary = getColor(R.color.c_primary)
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(primary)
        dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(primary)
        dlg.findViewById<TextView>(resources.getIdentifier("alertTitle", "id", "android"))
            ?.setTextColor(getColor(R.color.c_text))
    }

    private fun changed() {
        refresh()
        if (Store.autoBackup && WebDav.configured()) {
            WebDav.upload { err ->
                Toast.makeText(
                    this,
                    if (err == null) "已同步WebDav" else "自动备份失败:$err",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun refresh() {
        cal.setMonth(year, month)
        val c = Calendar.getInstance()
        c.clear()
        c.set(year, month, 1)
        tvMonth.text = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(c.time)
        tvTotal.text = Store.total().toString()
        tvMonthCount.text = Store.monthTotal(String.format(Locale.US, "%04d-%02d-", year, month + 1)).toString()
    }
}
