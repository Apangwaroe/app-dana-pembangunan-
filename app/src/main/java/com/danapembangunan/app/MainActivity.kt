package com.danapembangunan.app

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    // GANTI dengan URL GitHub Pages atau link /exec Google Apps Script Anda
    private val APP_URL = "https://script.google.com/macros/s/AKfycbz6JJpaazMaPCIh3r05Mr23gt9bbS078e3t2zOaF5b0kpBWdvUgyzi8kxGQV-m_F3m5Eg/exec"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportZoom(false)
        settings.allowFileAccess = true
        settings.allowContentAccess = true

        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val hideBannerJs = """
                    (function() {
                        function hideWarning() {
                            var selectors = [
                                '#warning-bar',
                                '.warning-bar',
                                '.script-application-auth-banner',
                                'div[role="alert"]',
                                '#sandboxFrame + div'
                            ];
                            selectors.forEach(function(sel) {
                                var el = document.querySelector(sel);
                                if (el) el.style.display = 'none';
                            });
                            var allDivs = document.querySelectorAll('div, table');
                            for (var i = 0; i < allDivs.length; i++) {
                                var txt = allDivs[i].innerText || '';
                                if (txt.includes('This application was created by a Google Apps Script user') ||
                                    txt.includes('Aplikasi ini dibuat oleh pengguna Google Apps Script')) {
                                    allDivs[i].style.display = 'none';
                                    allDivs[i].style.height = '0px';
                                }
                            }
                            document.body.style.marginTop = '0px';
                            document.body.style.paddingTop = '0px';
                        }
                        hideWarning();
                        setInterval(hideWarning, 500);
                    })();
                """.trimIndent()
                view?.evaluateJavascript(hideBannerJs, null)
            }
        }

        webView.loadUrl(APP_URL)

        // Tombol Back HP kembali ke halaman web sebelumnya
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    finish()
                }
            }
        })
    }
}
