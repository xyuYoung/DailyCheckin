package com.example.checkin

import android.app.Activity
import android.os.Bundle
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {
    private var year = 0
    private var month = 0
    private lateinit var cal: CalendarView
    private lateinit var tvMonth: TextView
    private lateinit var tvTotal: TextView
    private lateinit var tvMonthCount: TextView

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
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun shift(d: Int) {
        val c = Calendar.getInstance()
        c.clear()
        c.set(year, month, 1)
        c.add(Calendar.MONTH, d)
        year = c.get(Calendar.YEAR)
        month = c.get(Calendar.MONTH)
        refresh()
    }

    private fun changed() {
        refresh()
        if (Store.autoBackup && WebDav.configured()) {
            WebDav.upload { err ->
                if (err != null) Toast.makeText(this, "自动备份失败:$err", Toast.LENGTH_SHORT).show()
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
