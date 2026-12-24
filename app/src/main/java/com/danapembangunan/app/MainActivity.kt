package com.danapembangunan.app

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    // GANTI dengan URL /exec Google Apps Script terbaru Anda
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
        settings.setSupportMultipleWindows(false)
        settings.javaScriptCanOpenWindowsAutomatically = true

        // Bridge untuk Cetak PDF & Simpan PDF
        webView.addJavascriptInterface(WebAppInterface(this), "AndroidPrint")

        // Menangani download file (PDF / Blob / Base64)
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            if (url.startsWith("blob:")) {
                val js = """
                    fetch('$url').then(r => r.blob()).then(b => {
                        var reader = new FileReader();
                        reader.readAsDataURL(b);
                        reader.onloadend = function() {
                            window.AndroidPrint.saveBase64Pdf(reader.result, 'Laporan_Dana_Sodaqoh.pdf');
                        }
                    });
                """.trimIndent()
                webView.evaluateJavascript(js, null)
            } else if (url.startsWith("data:")) {
                WebAppInterface(this).saveBase64Pdf(url, "Laporan_Dana_Sodaqoh.pdf")
            } else {
                try {
                    val request = DownloadManager.Request(Uri.parse(url))
                    request.setMimeType(mimeType)
                    val cookies = CookieManager.getInstance().getCookie(url)
                    request.addRequestHeader("cookie", cookies)
                    request.addRequestHeader("User-Agent", userAgent)
                    request.setDescription("Mengunduh file...")
                    val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                    request.setTitle(fileName)
                    request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    dm.enqueue(request)
                    Toast.makeText(this, "Mengunduh $fileName...", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Gagal mengunduh: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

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
                val injectJs = """
                    (function() {
                        window.print = function() {
                            if (window.AndroidPrint) {
                                window.AndroidPrint.printPage();
                            }
                        };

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
                view?.evaluateJavascript(injectJs, null)
            }
        }

        webView.loadUrl(APP_URL)

        // Konfirmasi otomatis saat tombol Kembali (Back) di HP ditekan
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Keluar Aplikasi")
                        .setMessage("Yakin ingin keluar dari aplikasi Data Penarikan Dana Sodaqoh Warga?")
                        .setPositiveButton("Ya, Keluar") { _, _ ->
                            finishAffinity()
                        }
                        .setNegativeButton("Batal", null)
                        .show()
                }
            }
        })
    }

    inner class WebAppInterface(private val context: Context) {
        @JavascriptInterface
        fun printPage() {
            runOnUiThread {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val jobName = "Laporan_Dana_Sodaqoh_Nurul_Huda"
                val printAdapter = webView.createPrintDocumentAdapter(jobName)
                printManager.print(
                    jobName,
                    printAdapter,
                    PrintAttributes.Builder().build()
                )
            }
        }

        @JavascriptInterface
        fun saveBase64Pdf(base64Data: String, fileName: String) {
            runOnUiThread {
                try {
                    val cleanBase64 = base64Data.substringAfter(",")
                    val pdfBytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                    val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    if (!downloadsDir.exists()) downloadsDir.mkdirs()
                    val file = File(downloadsDir, fileName)
                    FileOutputStream(file).use { it.write(pdfBytes) }
                    Toast.makeText(context, "PDF tersimpan di folder Download: $fileName", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Gagal menyimpan PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
