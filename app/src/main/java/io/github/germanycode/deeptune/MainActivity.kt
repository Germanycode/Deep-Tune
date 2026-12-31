package io.github.germanycode.deeptune

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.DocumentsContract
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.webkit.WebViewAssetLoader

// The screen: one page that shows what the Engine is doing and sends it commands. While songs from
// a folder play it has no part in the sound and sleeps as soon as it is not visible. The built-in
// music is composed inside the page, so for that it stays awake in the background.
class MainActivity : Activity(), Engine.Listener {

    private lateinit var web: WebView
    private lateinit var engine: Engine
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#06080f")
        window.navigationBarColor = Color.parseColor("#06080f")
        engine = Engine.get(this)
        engine.pageOpened()

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web = WebView(this)
        web.setBackgroundColor(Color.parseColor("#06080f"))
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.settings.allowFileAccess = false
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)
        }
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html")

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    // state(), library() and levels() are answered straight away on the page's own thread.
    inner class Bridge {
        @JavascriptInterface fun state(): String = engine.stateJson
        @JavascriptInterface fun library(): String = engine.libraryJson

        @JavascriptInterface
        fun levels(count: Int): String = buildString {
            for (v in engine.dsp.levels.window(count.coerceIn(1, 512), SystemClock.elapsedRealtime(), 700)) {
                if (v < 10) append('0')
                append(v)
            }
        }

        @JavascriptInterface
        fun cmd(name: String, arg: String) {
            runOnUiThread { if (name == "pick") pickFolder() else engine.command(name, arg) }
        }
    }

    private fun js(code: String) { if (visible || !asleep) web.evaluateJavascript(code, null) }
    private var asleep = false

    override fun onState() {
        // Settling here also covers a folder that disappears while the app is in the background.
        settle()
        js("window.__dtState&&__dtState()")
    }
    override fun onLibrary() = js("window.__dtLibrary&&__dtLibrary()")
    override fun onTick() = js("window.__dtTick&&__dtTick(${engine.tick()})")

    private fun pickFolder() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        if (Build.VERSION.SDK_INT >= 26) i.putExtra(
            DocumentsContract.EXTRA_INITIAL_URI,
            DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Music")
        )
        try {
            startActivityForResult(i, PICK)
        } catch (_: Exception) {
            Toast.makeText(this, "Máy này không mở được bảng chọn thư mục", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode != PICK || resultCode != RESULT_OK || uri == null) return
        val old = contentResolver.persistedUriPermissions.map { it.uri }.filter { it != uri }
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
            Toast.makeText(this, "Android không cho đọc thư mục này, hãy chọn thư mục khác", Toast.LENGTH_LONG).show()
            return
        }
        for (u in old) try { contentResolver.releasePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        engine.setFolder(uri, folderName(uri))
    }

    private fun folderName(uri: Uri): String {
        val id = DocumentsContract.getTreeDocumentId(uri)
        return id.substringAfterLast(':').trimEnd('/').substringAfterLast('/').ifEmpty { "Thư mục nhạc" }
    }

    override fun onStart() {
        super.onStart()
        visible = true
        settle()
        js("window.__dtShown&&__dtShown(true)")
        engine.add(this)
        engine.rescanIfStale()
        js("window.__dtLibrary&&__dtLibrary();window.__dtState&&__dtState()")
    }

    override fun onStop() {
        super.onStop()
        visible = false
        web.evaluateJavascript("window.__dtShown&&__dtShown(false)", null)
        settle()
    }

    // Sleep, or keep composing in the background: the page is then told it is still visible, so
    // its timers keep running.
    private fun settle() {
        val sleep = !visible && engine.source != "gen"
        if (sleep != asleep) { asleep = sleep; if (sleep) web.onPause() else web.onResume() }
        if (!visible && !sleep) web.dispatchWindowVisibilityChanged(View.VISIBLE)
    }

    override fun onPause() {
        super.onPause()
        if (engine.source == "gen") web.dispatchWindowVisibilityChanged(View.VISIBLE)
    }

    // Back closes an open sheet first, and otherwise keeps the music playing in the background.
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        web.evaluateJavascript("!!(window.__dtBack&&__dtBack())") { if (it != "true") moveTaskToBack(true) }
    }

    override fun onDestroy() {
        engine.remove(this)
        engine.pageGone()
        web.destroy()
        super.onDestroy()
    }

    private companion object { const val PICK = 7 }
}
