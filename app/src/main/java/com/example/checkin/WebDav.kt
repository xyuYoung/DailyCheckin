package com.example.checkin

import android.os.Handler
import android.os.Looper
import android.util.Base64
import java.net.HttpURLConnection
import java.net.ProtocolException
import java.net.URL
import java.util.concurrent.Executors

/** 极简 WebDAV:云端只保存一个文件 checkin_backup.json,每次备份直接覆盖。 */
object WebDav {
    private const val FILE = "checkin_backup.json"
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun configured(): Boolean = Store.url.isNotBlank()

    private fun base(): String {
        val u = Store.url.trim()
        return if (u.endsWith("/")) u else "$u/"
    }

    private fun open(url: String, method: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
        } catch (e: ProtocolException) {
            // MKCOL 等扩展方法:通过反射设置
            val f = HttpURLConnection::class.java.getDeclaredField("method")
            f.isAccessible = true
            f.set(c, method)
        }
        c.connectTimeout = 15000
        c.readTimeout = 20000
        if (Store.user.isNotEmpty()) {
            val token = Base64.encodeToString("${Store.user}:${Store.pass}".toByteArray(), Base64.NO_WRAP)
            c.setRequestProperty("Authorization", "Basic $token")
        }
        return c
    }

    private fun errOf(code: Int): String = when (code) {
        401, 403 -> "账号或密码错误($code)"
        404 -> "云端暂无备份或路径不存在(404)"
        else -> "HTTP $code"
    }

    private fun putSync(json: String): String? {
        return try {
            // 尝试创建目录(已存在时服务器会返回 405,忽略)
            try {
                val m = open(base(), "MKCOL")
                m.responseCode
                m.disconnect()
            } catch (_: Exception) {
            }
            val bytes = json.toByteArray(Charsets.UTF_8)
            val c = open(base() + FILE, "PUT")
            c.doOutput = true
            c.setFixedLengthStreamingMode(bytes.size)
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.outputStream.use { it.write(bytes) }
            val code = c.responseCode
            c.disconnect()
            if (code in 200..299) null else errOf(code)
        } catch (e: Exception) {
            e.message ?: e.javaClass.simpleName
        }
    }

    private fun getSync(): Pair<String?, String?> {
        return try {
            val c = open(base() + FILE, "GET")
            val code = c.responseCode
            if (code in 200..299) {
                val t = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                c.disconnect()
                Pair(t, null)
            } else {
                c.disconnect()
                Pair(null, errOf(code))
            }
        } catch (e: Exception) {
            Pair(null, e.message ?: e.javaClass.simpleName)
        }
    }

    /** 上传(覆盖)备份。cb 在主线程回调,null 表示成功。 */
    fun upload(cb: (String?) -> Unit) {
        val json = Store.exportJson()   // 在调用线程取快照,单线程队列保证先后顺序
        executor.execute {
            val err = putSync(json)
            main.post { cb(err) }
        }
    }

    /** 下载备份。cb 在主线程回调 (内容, 错误)。 */
    fun download(cb: (String?, String?) -> Unit) {
        executor.execute {
            val r = getSync()
            main.post { cb(r.first, r.second) }
        }
    }
}
