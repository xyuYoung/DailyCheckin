package com.example.checkin

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/** 本地数据:日期(yyyy-MM-dd) -> 当天打卡次数 */
object Store {
    private lateinit var sp: SharedPreferences
    private val records = HashMap<String, Int>()

    fun init(ctx: Context) {
        if (::sp.isInitialized) return
        sp = ctx.applicationContext.getSharedPreferences("checkin", Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        records.clear()
        try {
            val o = JSONObject(sp.getString("records", "{}") ?: "{}")
            for (k in o.keys()) {
                val v = o.optInt(k, 0)
                if (v > 0) records[k] = v
            }
        } catch (_: Exception) {
        }
    }

    private fun save() {
        val o = JSONObject()
        for ((k, v) in records) o.put(k, v)
        sp.edit().putString("records", o.toString()).apply()
    }

    fun count(key: String): Int = records[key] ?: 0
    fun add(key: String) { records[key] = count(key) + 1; save() }
    fun clear(key: String) { records.remove(key); save() }
    fun total(): Int = records.values.sum()
    fun monthTotal(prefix: String): Int =
        records.filter { it.key.startsWith(prefix) }.values.sum()

    fun exportJson(): String {
        val r = JSONObject()   // org.json 保持插入顺序,这里按日期降序(新的在前)写入
        for ((k, v) in records.toSortedMap(reverseOrder())) r.put(k, v)
        return JSONObject().put("app", "RecordYou").put("version", 1).put("records", r).toString(2)
    }

    fun importJson(s: String): Boolean {
        return try {
            val r = JSONObject(s).getJSONObject("records")
            val m = HashMap<String, Int>()
            for (k in r.keys()) {
                val v = r.optInt(k, 0)
                if (v > 0) m[k] = v
            }
            records.clear()
            records.putAll(m)
            save()
            true
        } catch (_: Exception) {
            false
        }
    }

    // ---- WebDAV 设置 ----
    var url: String
        get() = sp.getString("url", "") ?: ""
        set(v) = sp.edit().putString("url", v).apply()
    var user: String
        get() = sp.getString("user", "") ?: ""
        set(v) = sp.edit().putString("user", v).apply()
    var pass: String
        get() = sp.getString("pass", "") ?: ""
        set(v) = sp.edit().putString("pass", v).apply()
    var prefix: String
        get() = sp.getString("prefix", "") ?: ""
        set(v) = sp.edit().putString("prefix", v).apply()
    var autoBackup: Boolean
        get() = sp.getBoolean("auto", false)
        set(v) = sp.edit().putBoolean("auto", v).apply()
}
