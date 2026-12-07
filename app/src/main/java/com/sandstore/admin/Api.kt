package com.sandstore.admin

import android.content.Context
import android.os.Build
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/** Talks to the SAND API (same server the admin panel used). */
object Api {
    val BASE: String = BuildConfig.API_BASE_URL

    fun request(path: String, method: String, body: JSONObject?, bearer: String?, timeoutMs: Int): Pair<Int, String> {
        val conn = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("accept", "application/json")
            if (bearer != null && bearer.isNotEmpty()) conn.setRequestProperty("authorization", "Bearer $bearer")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("content-type", "application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { r -> r.readText() }
            } ?: ""
            return code to text
        } finally {
            conn.disconnect()
        }
    }

    fun fetchText(url: String, timeoutMs: Int = 15000): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("accept", "application/json")
            conn.setRequestProperty("user-agent", "SAND-Admin-App/" + BuildConfig.VERSION_NAME)
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            conn.disconnect()
        }
    }

    /** Register this device for push. Needs both the admin session and the FCM token. */
    fun registerDevice(ctx: Context, force: Boolean = false) {
        val admin = Prefs.adminToken
        val fcm = Prefs.fcmToken
        if (admin.isEmpty() || fcm.isEmpty()) return
        val stamp = admin.takeLast(12) + "|" + fcm.takeLast(12)
        if (!force && Prefs.registeredFor == stamp) return
        Thread {
            try {
                val body = JSONObject()
                    .put("token", fcm)
                    .put("version", BuildConfig.VERSION_NAME)
                    .put("model", Build.MODEL)
                val (code, _) = request("/api/app/token", "POST", body, admin, 15000)
                if (code in 200..299) Prefs.registeredFor = stamp
            } catch (e: Exception) {
                // stays unregistered; next launch retries
            }
        }.start()
    }

    fun pingInstall() {
        Thread {
            try {
                val body = JSONObject()
                    .put("version", BuildConfig.VERSION_NAME)
                    .put("model", Build.MODEL)
                    .put("sdk", Build.VERSION.SDK_INT)
                request("/api/app/install", "POST", body, null, 12000)
            } catch (e: Exception) {
            }
        }.start()
    }
}
