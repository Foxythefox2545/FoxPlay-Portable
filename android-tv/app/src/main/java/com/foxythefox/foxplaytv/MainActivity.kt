package com.foxythefox.foxplaytv

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var overlay: LinearLayout
    private lateinit var statusTitle: TextView
    private lateinit var statusMessage: TextView
    private lateinit var progress: ProgressBar
    private val handler = Handler(Looper.getMainLooper())
    private val foxPlayUrl = "https://foxplay-portable.onrender.com/"
    private var pageCheckGeneration = 0

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(6, 16, 29))
        }

        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(6, 16, 29))
            isFocusable = true
            isFocusableInTouchMode = true
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.setSupportMultipleWindows(false)

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                    android.util.Log.e(
                        "FoxPlayTV",
                        "${message.message()} -- line ${message.lineNumber()} of ${message.sourceId()}"
                    )
                    return true
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val url = request.url
                    return url.scheme != "https" || url.host != "foxplay-portable.onrender.com"
                }

                override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                    pageCheckGeneration++
                    showLoading()
                    super.onPageStarted(view, url, favicon)
                }

                override fun onPageFinished(view: WebView, url: String) {
                    super.onPageFinished(view, url)
                    checkPageReady(pageCheckGeneration, 0)
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError
                ) {
                    super.onReceivedError(view, request, error)
                    if (request.isForMainFrame) {
                        showError(
                            "Couldn't load FoxPlay",
                            "${error.description} (error ${error.errorCode}). Check the TV's internet connection, then retry."
                        )
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView,
                    request: WebResourceRequest,
                    errorResponse: android.webkit.WebResourceResponse
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                        showError(
                            "FoxPlay server error",
                            "The website returned HTTP ${errorResponse.statusCode}. Please retry in a moment."
                        )
                    }
                }
            }
        }

        overlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 36, 48, 36)
            setBackgroundColor(Color.rgb(6, 16, 29))
            isFocusable = true
            isFocusableInTouchMode = true
        }

        progress = ProgressBar(this)
        statusTitle = TextView(this).apply {
            text = "FOXPLAY"
            setTextColor(Color.WHITE)
            textSize = 30f
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 12)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        statusMessage = TextView(this).apply {
            setTextColor(Color.rgb(173, 205, 224))
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        val retry = Button(this).apply {
            text = "RETRY"
            isFocusable = true
            setOnClickListener { loadFoxPlay() }
        }

        overlay.addView(progress)
        overlay.addView(statusTitle)
        overlay.addView(statusMessage)
        overlay.addView(retry)
        root.addView(webView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        root.addView(overlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)
        loadFoxPlay()
    }

    private fun checkPageReady(generation: Int, attempt: Int) {
        if (isFinishing || isDestroyed || generation != pageCheckGeneration) return
        val script = """
            (function() {
              var app = document.getElementById('app');
              if (!app || !app.children.length) return false;
              var style = document.getElementById('foxplay-tv-focus-style');
              if (!style) {
                style = document.createElement('style');
                style.id = 'foxplay-tv-focus-style';
                style.textContent = ':focus{outline:3px solid #25e0f3!important;outline-offset:4px}button,a,input,[role=button],.game,.tab{scroll-margin:24px}';
                document.head.appendChild(style);
              }
              app.querySelectorAll('button,a,input,[role=button],.game,.tab').forEach(function(e) {
                if (!e.hasAttribute('tabindex') && !e.matches('button,a,input')) e.setAttribute('tabindex','0');
              });
              var first = app.querySelector('button,a,input,[tabindex="0"]');
              if (first && !app.contains(document.activeElement)) first.focus();
              return true;
            })()
        """.trimIndent()
        webView.evaluateJavascript(script) { result ->
            if (isFinishing || isDestroyed || generation != pageCheckGeneration) return@evaluateJavascript
            if (result == "true") {
                hideOverlay()
                webView.requestFocus()
            } else if (attempt < 40) {
                handler.postDelayed({ checkPageReady(generation, attempt + 1) }, 500)
            } else {
                showError(
                    "FoxPlay didn't start",
                    "The page loaded, but its interface stayed empty. Reload the website or check the TV's WebView/internet connection."
                )
            }
        }
    }

    private fun showLoading() {
        overlay.visibility = View.VISIBLE
        progress.visibility = View.VISIBLE
        statusTitle.text = "FOXPLAY"
        statusMessage.text = "Connecting to FoxPlay…"
        if (overlay.childCount > 3) overlay.getChildAt(3).visibility = View.GONE
    }

    private fun showError(title: String, message: String) {
        overlay.visibility = View.VISIBLE
        progress.visibility = View.GONE
        statusTitle.text = title
        statusMessage.text = message
        if (overlay.childCount > 3) overlay.getChildAt(3).visibility = View.VISIBLE
        overlay.requestFocus()
    }

    private fun hideOverlay() {
        overlay.visibility = View.GONE
    }

    private fun loadFoxPlay() {
        pageCheckGeneration++
        showLoading()
        webView.stopLoading()
        webView.loadUrl(foxPlayUrl)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::webView.isInitialized && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_BACK -> {
                    if (webView.canGoBack()) webView.goBack() else finish()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    if (overlay.visibility == View.VISIBLE) return super.dispatchKeyEvent(event)
                    webView.requestFocus()
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}
