package com.cydlab.emulator

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.webkit.WebViewAssetLoader

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var status: TextView
    private lateinit var assetLoader: WebViewAssetLoader
    private var uploadCallback: ValueCallback<Array<Uri>>? = null
    private var offlineMode = true

    companion object {
        private const val OFFLINE_URL = "https://appassets.androidplatform.net/assets/espemu/www/index.html"
        private const val ONLINE_URL = "https://wokwi.com/projects/459314286299953153"
        private const val FILE_CHOOSER_REQUEST = 4102
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 15, 31)
        window.navigationBarColor = Color.rgb(8, 15, 31)
        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(8, 15, 31))
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setBackgroundColor(Color.rgb(17, 28, 51))
        }
        val brand = TextView(this).apply {
            text = "CYD LAB"
            textSize = 16f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(5), 0, dp(5), 0)
        }
        toolbar.addView(brand, LinearLayout.LayoutParams(0, dp(44), 1f))
        toolbar.addView(actionButton("OFFLINE") { showOffline() })
        toolbar.addView(actionButton("CYD ONLINE") { showOnline() })
        toolbar.addView(actionButton("?") { showHelp() })
        root.addView(toolbar, LinearLayout.LayoutParams(-1, dp(58)))

        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(8, 15, 31))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.safeBrowsingEnabled = true
            CookieManager.getInstance().setAcceptCookie(true)
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val response = assetLoader.shouldInterceptRequest(request.url) ?: return null
                    if (request.url.path?.endsWith(".wasm") == true) {
                        return WebResourceResponse("application/wasm", null, response.data)
                    }
                    return response
                }
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val host = request.url.host ?: return true
                    return !(host == "appassets.androidplatform.net" || host == "wokwi.com" || host.endsWith(".wokwi.com"))
                }
                override fun onPageFinished(view: WebView, url: String) {
                    status.text = if (offlineMode) "ESP-EMU • ЛОКАЛЬНО • БЕЗ СЕТИ" else "WOKWI • CYD • ОНЛАЙН"
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(webView: WebView, filePathCallback: ValueCallback<Array<Uri>>, fileChooserParams: FileChooserParams): Boolean {
                    uploadCallback?.onReceiveValue(null)
                    uploadCallback = filePathCallback
                    return try {
                        startActivityForResult(fileChooserParams.createIntent(), FILE_CHOOSER_REQUEST)
                        true
                    } catch (_: Exception) {
                        uploadCallback = null
                        false
                    }
                }
            }
        }
        root.addView(webView, LinearLayout.LayoutParams(-1, 0, 1f))
        status = TextView(this).apply {
            text = "ЗАПУСК ЛОКАЛЬНОГО ЭМУЛЯТОРА…"
            textSize = 10f
            setTextColor(Color.rgb(150, 190, 230))
            setPadding(dp(14), dp(7), dp(14), dp(7))
        }
        root.addView(status, LinearLayout.LayoutParams(-1, dp(30)))
        setContentView(root)
        WebView.setWebContentsDebuggingEnabled(false)
        if (savedInstanceState == null) showOffline() else webView.restoreState(savedInstanceState)
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 10f
        isAllCaps = false
        setTextColor(Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(35, 62, 103))
        setPadding(dp(3), 0, dp(3), 0)
        minWidth = dp(42)
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42)).apply { marginStart = dp(4) }
    }

    private fun showOffline() {
        offlineMode = true
        status.text = "ЗАПУСК ESP-EMU…"
        webView.loadUrl(OFFLINE_URL)
    }

    private fun showOnline() {
        offlineMode = false
        status.text = "ПОДКЛЮЧЕНИЕ К WOKWI…"
        webView.loadUrl(ONLINE_URL)
    }

    private fun showHelp() {
        android.app.AlertDialog.Builder(this).setTitle("CYD Lab 2.0")
            .setMessage("OFFLINE: встроенный ESP-EMU запускает готовые прошивки .bin прямо на телефоне. После установки APK интернет для эмуляции не нужен. Выбери ESP32 и загрузи объединённый flash .bin. Исходники Arduino здесь автоматически не компилируются.\n\nCYD ONLINE: прежний симулятор Wokwi с редактором кода и моделью платы; для него нужен интернет.\n\nВажно: офлайн-режим эмулирует сам чип ESP32 и поддерживаемые периферийные устройства, но пока не является полной копией CYD с TFT ILI9341 и сенсорным контроллером. Wi-Fi в браузерной сборке работает внутри виртуальной сети; прямой выход в интернет требует отдельного relay.")
            .setPositiveButton("ОК", null).show()
    }

    @Deprecated("Android file chooser callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == FILE_CHOOSER_REQUEST) {
            val result = if (resultCode == RESULT_OK) WebChromeClient.FileChooserParams.parseResult(resultCode, data) else null
            uploadCallback?.onReceiveValue(result)
            uploadCallback = null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Use system back")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
