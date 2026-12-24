package com.danapembangunan.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var webView: WebView? = null
    private var progressBar: ProgressBar? = null
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null

    // GANTI DENGAN URL /exec GOOGLE APPS SCRIPT ANDA
    private val webAppUrl = "https://script.google.com/macros/s/AKfycbz6JJpaazMaPCIh3r05Mr23gt9bbS078e3t2zOaF5b0kpBWdvUgyzi8kxGQV-m_F3m5Eg/exec"

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (fileUploadCallback != null) {
            val results = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            fileUploadCallback?.onReceiveValue(results)
            fileUploadCallback = null
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = FrameLayout(this)
        rootLayout.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        rootLayout.setBackgroundColor(Color.WHITE)

        val wv = WebView(this)
        wv.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        webView = wv

        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        val pbParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            8
        )
        pbParams.gravity = Gravity.TOP
        pb.layoutParams = pbParams
        pb.max = 100
        pb.visibility = View.VISIBLE
        progressBar = pb

        rootLayout.addView(wv)
        rootLayout.addView(pb)
        setContentView(rootLayout)

        val webSettings: WebSettings = wv.settings
        webSettings.javaScriptEnabled = true
        webSettings.domStorageEnabled = true
        webSettings.databaseEnabled = true
        webSettings.allowFileAccess = true
        webSettings.allowContentAccess = true
        webSettings.useWideViewPort = true
        webSettings.loadWithOverviewMode = true
        webSettings.builtInZoomControls = true
        webSettings.displayZoomControls = false
        webSettings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

        // Hubungkan tombol Cetak PDF di Index.html dengan Android PrintManager (Multi-Halaman)
        wv.addJavascriptInterface(WebAppInterface(this, wv), "AndroidPrint")

                wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("whatsapp://") ||
                    url.startsWith("https://api.whatsapp.com") ||
                    url.startsWith("https://wa.me") ||
                    url.startsWith("tel:") ||
                    url.startsWith("mailto:")
                ) {
                    return try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        true
                    } catch (e: Exception) {
                        Toast.makeText(this@MainActivity, "Aplikasi tidak ditemukan", Toast.LENGTH_SHORT).show()
                        true
                    }
                }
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

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                pb.progress = newProgress
                pb.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback

                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                return try {
                    fileChooserLauncher.launch(intent)
                    true
                } catch (e: Exception) {
                    fileUploadCallback = null
                    false
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (wv.canGoBack()) {
                    wv.goBack()
                } else {
                    showExitConfirmationDialog()
                }
            }
        })

        wv.loadUrl(webAppUrl)
    }

    private fun showExitConfirmationDialog() {
        val titleView = TextView(this)
        titleView.text = "Keluar Aplikasi"
        titleView.textSize = 20f
        titleView.setTypeface(null, Typeface.BOLD)
        titleView.setTextColor(Color.WHITE)
        titleView.setBackgroundColor(Color.parseColor("#064E3B"))
        titleView.setPadding(48, 36, 48, 36)

        val dialog = AlertDialog.Builder(this)
            .setCustomTitle(titleView)
            .setMessage("Apakah Anda yakin ingin keluar dari aplikasi Data Penarikan Dana Sodaqoh Warga?")
            .setPositiveButton("YA, KELUAR") { _, _ ->
                finishAffinity()
            }
            .setNegativeButton("BATAL") { d, _ ->
                d.dismiss()
            }
            .create()

        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawableResource(android.R.color.white)

            val messageView = dialog.findViewById<TextView>(android.R.id.message)
            if (messageView != null) {
                messageView.setTextColor(Color.parseColor("#0F172A"))
                messageView.textSize = 16f
                messageView.setPadding(48, 40, 48, 28)
            }

            val positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            if (positiveBtn != null) {
                positiveBtn.setBackgroundColor(Color.parseColor("#DC2626"))
                positiveBtn.setTextColor(Color.WHITE)
                positiveBtn.setTypeface(null, Typeface.BOLD)
                positiveBtn.textSize = 14f
                positiveBtn.setPadding(44, 24, 44, 24)
                positiveBtn.isAllCaps = false
            }

            val negativeBtn = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
            if (negativeBtn != null) {
                negativeBtn.setBackgroundColor(Color.parseColor("#065F46"))
                negativeBtn.setTextColor(Color.WHITE)
                negativeBtn.setTypeface(null, Typeface.BOLD)
                negativeBtn.textSize = 14f
                negativeBtn.setPadding(44, 24, 44, 24)
                negativeBtn.isAllCaps = false

                val params = negativeBtn.layoutParams as? ViewGroup.MarginLayoutParams
                if (params != null) {
                    params.setMargins(0, 0, 28, 0)
                    negativeBtn.layoutParams = params
                }
            }
        }

        dialog.show()
    }

    class WebAppInterface(private val context: Context, private val webView: WebView) {
        @JavascriptInterface
        fun printPage() {
            webView.post {
                try {
                    val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                    val jobName = "Laporan_Buku_Besar_Nurul_Huda"
                    val printAdapter = webView.createPrintDocumentAdapter(jobName)

                    val printAttributes = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()

                    printManager.print(jobName, printAdapter, printAttributes)
                } catch (e: Exception) {
                    Toast.makeText(context, "Gagal mencetak: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
