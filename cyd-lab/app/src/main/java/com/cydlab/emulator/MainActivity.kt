package com.cydlab.emulator

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Android shell around a public Wokwi CYD project.
 * Compilation and emulation run in Wokwi's browser simulator.
 */
class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var status: TextView
    private var uploadCallback: ValueCallback<Array<Uri>>? = null

    companion object {
        private const val PROJECT_URL = "https://wokwi.com/projects/459314286299953153"
        private const val FILE_CHOOSER_REQUEST = 4102
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(16, 19, 27)
        window.navigationBarColor = Color.rgb(16, 19, 27)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(16, 19, 27))
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(Color.rgb(25, 29, 40))
        }
        val brand = TextView(this).apply {
            text = "CYD LAB"
            textSize = 16f
            setTextColor(Color.rgb(232, 236, 247))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), 0, dp(8), 0)
        }
        toolbar.addView(brand, LinearLayout.LayoutParams(0, dp(44), 1f))
        toolbar.addView(actionButton("BIN") { openFirmwareMenu() })
        toolbar.addView(actionButton("↻") { webView.reload() })
        toolbar.addView(actionButton("?") { showHelp() })
        root.addView(toolbar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(60)))

        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(16, 19, 27))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.mediaPlaybackRequiresUserGesture = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.safeBrowsingEnabled = true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    return when (request.url.scheme?.lowercase()) {
                        "https", "http" -> false
                        else -> {
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW, request.url))
                            } catch (_: Exception) {
                                Toast.makeText(this@MainActivity, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
                            }
                            true
                        }
                    }
                }
                override fun onPageFinished(view: WebView, url: String) {
                    status.text = "WOKWI • CYD • ОНЛАЙН"
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView,
                    filePathCallback: ValueCallback<Array<Uri>>,
                    fileChooserParams: FileChooserParams
                ): Boolean {
                    uploadCallback?.onReceiveValue(null)
                    uploadCallback = filePathCallback
                    return try {
                        val intent = fileChooserParams.createIntent().apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                        }
                        startActivityForResult(intent, FILE_CHOOSER_REQUEST)
                        true
                    } catch (_: Exception) {
                        uploadCallback = null
                        Toast.makeText(this@MainActivity, "Не удалось открыть выбор файла", Toast.LENGTH_LONG).show()
                        false
                    }
                }
                override fun onPermissionRequest(request: PermissionRequest) {
                    // Optional device APIs remain blocked; file selection is handled above.
                    runOnUiThread { request.deny() }
                }
            }
        }

        root.addView(webView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        val footer = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(4))
            setBackgroundColor(Color.rgb(25, 29, 40))
        }
        status = TextView(this).apply {
            text = "ПОДКЛЮЧЕНИЕ К WOKWI…"
            textSize = 11f
            setTextColor(Color.rgb(185, 194, 216))
            letterSpacing = 0.06f
        }
        footer.addView(status)
        root.addView(footer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(30)))

        setContentView(root)
        WebView.setWebContentsDebuggingEnabled(false)
        if (savedInstanceState == null) webView.loadUrl(PROJECT_URL) else webView.restoreState(savedInstanceState)
    }

    private fun actionButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        textSize = 12f
        isAllCaps = false
        setTextColor(Color.rgb(232, 236, 247))
        backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(56, 66, 91))
        setPadding(dp(7), 0, dp(7), 0)
        minWidth = dp(48)
        minimumHeight = dp(42)
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(dp(52), dp(44)).apply { marginStart = dp(5) }
    }

    private fun openFirmwareMenu() {
        webView.requestFocus()
        // F1 opens Wokwi's command palette; choose the firmware-upload command there.
        webView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_F1))
        webView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_F1))
        Toast.makeText(this, "Выбери Upload Firmware and Start Simulation…", Toast.LENGTH_LONG).show()
    }

    private fun showHelp() {
        AlertDialog.Builder(this)
            .setTitle("CYD Lab")
            .setMessage(
                "Код: открой sketch.ino, измени его и нажми кнопку запуска в Wokwi. Компиляция выполняется онлайн.\n\n" +
                    "Прошивка .bin: нажми BIN → Upload Firmware and Start Simulation… → выбери файл. " +
                    "Для ESP32 удобнее объединённый образ с bootloader, partition table и приложением.\n\n" +
                    "Wi‑Fi: Wokwi-GUEST без пароля, канал 6. Выход в интернет идёт через публичный шлюз Wokwi; " +
                    "это не прямой доступ к локальной сети телефона. Не отправляй через него секреты.\n\n" +
                    "Для сохранения собственного проекта может понадобиться аккаунт Wokwi."
            )
            .setPositiveButton("Понятно", null)
            .show()
    }

    @Deprecated("Android WebView file chooser callback")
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

    @Deprecated("Use the system back gesture")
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
