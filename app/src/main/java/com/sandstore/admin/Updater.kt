package com.sandstore.admin

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File

/** In-app updates: reads the latest release of the app repo and installs it from inside the app. */
object Updater {

    fun check(activity: Activity, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - Prefs.lastUpdateCheck < 60 * 60 * 1000L) return
        Prefs.lastUpdateCheck = now
        Thread {
            try {
                val txt = Api.fetchText("https://api.github.com/repos/" + BuildConfig.UPDATE_REPO + "/releases/latest")
                val json = JSONObject(txt)
                val tag = json.optString("tag_name", "").trim().removePrefix("v").removePrefix("V")
                var url = ""
                var name = ""
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val n = a.optString("name", "")
                        if (n.endsWith(".apk", true)) {
                            url = a.optString("browser_download_url", "")
                            name = n
                        }
                    }
                }
                if (tag.isEmpty() || url.isEmpty()) return@Thread
                if (!isNewer(tag, BuildConfig.VERSION_NAME)) return@Thread
                activity.runOnUiThread { prompt(activity, tag, url, name) }
            } catch (e: Exception) {
                // offline or GitHub unreachable: stay quiet, try next launch
            }
        }.start()
    }

    private fun isNewer(a: String, b: String): Boolean {
        val x = a.split(".").map { it.toIntOrNull() ?: 0 }
        val y = b.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val p = if (i < x.size) x[i] else 0
            val q = if (i < y.size) y[i] else 0
            if (p > q) return true
            if (p < q) return false
        }
        return false
    }

    private fun prompt(activity: Activity, version: String, url: String, fileName: String) {
        if (activity.isFinishing) return
        val dlg = AlertDialog.Builder(activity)
            .setTitle("تحديث جديد متاح")
            .setMessage("فيه نسخة أحدث من تطبيق الإدارة (" + version + ").\nتحب تنزّلها وتثبتها دلوقتي؟")
            .setPositiveButton("تحديث") { _, _ -> download(activity, url, fileName) }
            .setNegativeButton("بعدين", null)
            .create()
        dlg.show()
    }

    private fun download(activity: Activity, url: String, fileName: String) {
        try {
            val dm = activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(fileName)
                .setDescription("تحديث تطبيق سند للإدارة")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS, fileName)
            val id = dm.enqueue(req)
            Prefs.pendingDownloadId = id
            Prefs.pendingDownloadName = fileName
            Toast.makeText(activity, "بيتنزّل… هنثبّته أول ما يخلص", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(activity, "تعذّر التنزيل: " + (e.message ?: ""), Toast.LENGTH_LONG).show()
        }
    }

    fun onDownloadComplete(activity: Activity, id: Long) {
        if (id != Prefs.pendingDownloadId || Prefs.pendingDownloadName.isEmpty()) return
        val name = Prefs.pendingDownloadName
        val file = File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), name)
        if (!file.exists() || file.length() < 1000) {
            Toast.makeText(activity, "التنزيل فشل، جرّب تاني", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", file)
            val i = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            activity.startActivity(i)
            Prefs.pendingDownloadId = -1
        } catch (e: Exception) {
            Toast.makeText(activity, "افتح الملف من مدير الملفات لتثبيت التحديث", Toast.LENGTH_LONG).show()
        }
    }
}
