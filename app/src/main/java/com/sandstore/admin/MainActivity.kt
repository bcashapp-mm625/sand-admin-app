package com.sandstore.admin

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private lateinit var printHolder: FrameLayout
    private lateinit var assetLoader: WebViewAssetLoader
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var dlReceiver: BroadcastReceiver? = null

    private val startUrl = "https://appassets.androidplatform.net/assets/index.html"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        SandApp.createChannels(this)

        val root = FrameLayout(this)
        printHolder = FrameLayout(this)
        printHolder.visibility = View.INVISIBLE
        root.addView(printHolder, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        web = WebView(this)
        web.setBackgroundColor(Color.parseColor("#F4ECE0"))
        root.addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        window.statusBarColor = Color.parseColor("#2B1A08")

        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            loadsImagesAutomatically = true
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = userAgentString + " SandAdminApp/" + BuildConfig.VERSION_NAME
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
        }
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)

        web.addJavascriptInterface(Bridge(), "SandAdminNative")

        web.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.host == "appassets.androidplatform.net") return false
                openOutside(u.toString())
                return true
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                params: FileChooserParams?
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback
                return try {
                    val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    startActivityForResult(Intent.createChooser(intent, "اختر ملف"), REQ_FILE)
                    true
                } catch (e: Exception) {
                    filePathCallback = null
                    false
                }
            }

            override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                request?.deny()
            }
        }

        web.loadUrl(startUrl)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else finish()
            }
        })

        registerDownloadReceiver()
        askNotifications(false)
        fetchFcmToken()
        Api.pingInstall()
        Updater.check(this)
    }

    override fun onResume() {
        super.onResume()
        Prefs.init(this)
        if (Prefs.adminToken.isNotEmpty() && Prefs.fcmToken.isNotEmpty()) Api.registerDevice(this)
    }

    private fun fetchFcmToken() {
        try {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (task.isSuccessful && !task.result.isNullOrEmpty()) {
                    Prefs.fcmToken = task.result
                    Api.registerDevice(this, force = true)
                }
            }
        } catch (e: Exception) {
            // no Play services: push stays off, the panel itself still works
        }
    }

    private fun askNotifications(force: Boolean) {
        if (Build.VERSION.SDK_INT < 33) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        if (!force && Prefs.notifAsked) return
        Prefs.notifAsked = true
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
    }

    private fun registerDownloadReceiver() {
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
                    val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                    Updater.onDownloadComplete(this@MainActivity, id)
                }
            }
        }
        dlReceiver = r
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(r, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(r, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        }
    }

    override fun onDestroy() {
        dlReceiver?.let { try { unregisterReceiver(it) } catch (e: Exception) {} }
        dlReceiver = null
        super.onDestroy()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_FILE) {
            val cb = filePathCallback
            filePathCallback = null
            cb?.onReceiveValue(
                if (resultCode == Activity.RESULT_OK && data != null)
                    WebChromeClient.FileChooserParams.parseResult(resultCode, data)
                else null
            )
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    private fun openOutside(url: String) {
        val u = url.trim()
        if (u.isEmpty()) return
        val lower = u.lowercase()
        if (!(lower.startsWith("http") || lower.startsWith("tel:") || lower.startsWith("mailto:") ||
                    lower.startsWith("sms:") || lower.startsWith("whatsapp:") || lower.startsWith("intent:") ||
                    lower.startsWith("geo:"))) {
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
        } catch (e: Exception) {
            Toast.makeText(this, "مفيش تطبيق يفتح الرابط ده", Toast.LENGTH_SHORT).show()
        }
    }

    private fun printCurrentPage() {
        try {
            val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
            val job = "SAND-" + System.currentTimeMillis()
            pm.print(job, web.createPrintDocumentAdapter(job), PrintAttributes.Builder().build())
        } catch (e: Exception) {
            Toast.makeText(this, "الطباعة غير متاحة على الجهاز ده", Toast.LENGTH_SHORT).show()
        }
    }

    private fun printHtml(html: String) {
        try {
            val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
            val job = "SAND-" + System.currentTimeMillis()
            val w = WebView(this)
            w.settings.javaScriptEnabled = true
            printHolder.removeAllViews()
            printHolder.addView(w, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            w.webViewClient = object : WebViewClientCompat() {
                override fun onPageFinished(view: WebView, url: String?) {
                    view.postDelayed({
                        try {
                            pm.print(job, view.createPrintDocumentAdapter(job), PrintAttributes.Builder().build())
                        } catch (e: Exception) {
                        }
                    }, 700)
                }
            }
            w.loadDataWithBaseURL("https://appassets.androidplatform.net/assets/", html, "text/html", "utf-8", null)
        } catch (e: Exception) {
            Toast.makeText(this, "الطباعة غير متاحة على الجهاز ده", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveFile(name: String, mime: String, b64: String): Boolean {
        return try {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val safeName = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifEmpty { "sand-file" }
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, if (mime.isEmpty()) "application/octet-stream" else mime)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return false
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
                toastOnUi("اتحفظ في التنزيلات: " + safeName)
            } else {
                val dir = File(getExternalFilesDir(null), "Downloads")
                if (!dir.exists()) dir.mkdirs()
                val f = File(dir, safeName)
                FileOutputStream(f).use { it.write(bytes) }
                toastOnUi("اتحفظ: " + f.absolutePath)
            }
            true
        } catch (e: Exception) {
            toastOnUi("تعذّر حفظ الملف")
            false
        }
    }

    private fun toastOnUi(msg: String) {
        runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
    }

    inner class Bridge {
        @JavascriptInterface
        fun onToken(token: String) {
            runOnUiThread {
                Prefs.adminToken = token
                if (token.isEmpty()) {
                    Prefs.registeredFor = ""
                } else {
                    Api.registerDevice(this@MainActivity)
                }
            }
        }

        @JavascriptInterface
        fun saveFile(name: String, mime: String, b64: String): Boolean = this@MainActivity.saveFile(name, mime, b64)

        @JavascriptInterface
        fun printPage() {
            runOnUiThread { printCurrentPage() }
        }

        @JavascriptInterface
        fun printHtml(html: String) {
            runOnUiThread { this@MainActivity.printHtml(html) }
        }

        @JavascriptInterface
        fun openExternal(url: String) {
            runOnUiThread { openOutside(url) }
        }

        @JavascriptInterface
        fun requestNotifications() {
            runOnUiThread { askNotifications(true) }
        }

        @JavascriptInterface
        fun appVersion(): String = BuildConfig.VERSION_NAME
    }

    companion object {
        private const val REQ_FILE = 41
        private const val REQ_NOTIF = 42
    }
}
