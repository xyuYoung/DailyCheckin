package com.example.checkin

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import java.net.HttpURLConnection
import java.net.ProtocolException
import java.net.URL
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 极简 WebDAV。每次备份上传一个完整的新文件:前缀_yyyy_MM_dd_HHmmss.json,
 * 旧备份不会被自动删除。
 */
object WebDav {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val nameRegex = Regex("^.+_(\\d{4})_(\\d{2})_(\\d{2})_(\\d{4}|\\d{6})\\.json$")

    fun configured(): Boolean = Store.url.isNotBlank()

    private fun base(): String {
        val u = Store.url.trim()
        return if (u.endsWith("/")) u else "$u/"
    }

    private fun fileName(): String {
        val p = Store.prefix.replace(Regex("[\\\\/:*?\"<>|\\s]"), "").ifEmpty { "Backup" }
        val t = SimpleDateFormat("yyyy_MM_dd_HHmmss", Locale.US).format(Date())
        return "${p}_$t.json"
    }

    private fun open(url: String, method: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
        } catch (e: ProtocolException) {
            // MKCOL / PROPFIND 等扩展方法:通过反射设置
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
        404 -> "路径或文件不存在(404)"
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
            val c = open(base() + Uri.encode(fileName()), "PUT")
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

    private fun listSync(): Pair<List<String>?, String?> {
        return try {
            val c = open(base(), "PROPFIND")
            c.setRequestProperty("Depth", "1")
            val code = c.responseCode
            if (code !in 200..299) {
                c.disconnect()
                return Pair(null, errOf(code))
            }
            val xml = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            c.disconnect()
            val names = Regex("<(?:\\w+:)?href>([^<]*)</(?:\\w+:)?href>", RegexOption.IGNORE_CASE)
                .findAll(xml)
                .map { it.groupValues[1].trim().trimEnd('/') }
                .map { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8").substringAfterLast('/') }
                .filter { nameRegex.matches(it) }
                .distinct()
                .sortedByDescending { n ->   // 时间新的在前(兼容旧的 HHmm 文件名)
                    val g = nameRegex.find(n)!!.groupValues
                    g[1] + g[2] + g[3] + g[4].padEnd(6, '0')
                }
                .toList()
            Pair(names, null)
        } catch (e: Exception) {
            Pair(null, e.message ?: e.javaClass.simpleName)
        }
    }

    private fun getSync(name: String): Pair<String?, String?> {
        return try {
            val c = open(base() + Uri.encode(name), "GET")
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

    /** 上传一份完整的新备份。cb 在主线程回调,null 表示成功。 */
    fun upload(cb: (String?) -> Unit) {
        val json = Store.exportJson()   // 在调用线程取快照,单线程队列保证先后顺序
        executor.execute {
            val err = putSync(json)
            main.post { cb(err) }
        }
    }

    /** 列出云端备份文件(新的在前)。 */
    fun list(cb: (List<String>?, String?) -> Unit) {
        executor.execute {
            val r = listSync()
            main.post { cb(r.first, r.second) }
        }
    }

    /** 下载指定备份。cb 在主线程回调 (内容, 错误)。 */
    fun download(name: String, cb: (String?, String?) -> Unit) {
        executor.execute {
            val r = getSync(name)
            main.post { cb(r.first, r.second) }
        }
    }
}
