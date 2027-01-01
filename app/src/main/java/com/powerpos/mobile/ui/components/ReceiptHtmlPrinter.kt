package com.powerpos.mobile.ui.components

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.powerpos.mobile.domain.ReceiptHtml
import com.powerpos.mobile.domain.ReceiptPaper
import com.powerpos.mobile.domain.SaleRecord
import com.powerpos.mobile.data.ShopLogo

/**
 * Renders the HTML5 receipt in an off-screen WebView and hands it to Android's
 * print framework. The framework still produces the PDF consumed by print
 * services such as RawBT.
 */
class ReceiptHtmlPrinter(
    private val context: Context,
    private val onError: (String) -> Unit = {},
) {
    private var pendingWebView: WebView? = null

    @Suppress("DEPRECATION")
    fun print(record: SaleRecord, paper: ReceiptPaper) {
        val logo = ShopLogo.dataUri(context, record.shop?.imagePath)
        val html = ReceiptHtml.document(record, paper, logo)
        var created: WebView? = null
        try {
            val webView = WebView(context)
            created = webView
            webView.setBackgroundColor(Color.WHITE)
            webView.settings.apply {
                javaScriptEnabled = false
                domStorageEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                blockNetworkLoads = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    forceDark = WebSettings.FORCE_DARK_OFF
                }
            }
            webView.webViewClient = object : WebViewClient() {
                private var printStarted = false

                override fun onPageFinished(view: WebView, url: String?) {
                    if (printStarted) return
                    printStarted = true
                    startPrint(view, record)
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (printStarted || !request.isForMainFrame) return
                    printStarted = true
                    if (pendingWebView === view) pendingWebView = null
                    view.destroy()
                    onError(error.description?.toString() ?: "The HTML receipt could not be loaded.")
                }
            }
            pendingWebView = webView
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        } catch (exception: Exception) {
            if (pendingWebView === created) pendingWebView = null
            created?.destroy()
            onError(exception.message ?: "Printing is not available.")
        }
    }

    private fun startPrint(view: WebView, record: SaleRecord) {
        try {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val delegate = view.createPrintDocumentAdapter("PowerPOS-${record.receiptNo}")
            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?,
                ) {
                    delegate.onLayout(oldAttributes, newAttributes, cancellationSignal, callback, extras)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback,
                ) {
                    delegate.onWrite(pages, destination, cancellationSignal, callback)
                }

                override fun onFinish() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        delegate.onFinish()
                    }
                    if (pendingWebView === view) pendingWebView = null
                    view.destroy()
                }
            }
            printManager.print(
                "PowerPOS receipt ${record.receiptNo}",
                adapter,
                PrintAttributes.Builder()
                    .setMinMargins(PrintAttributes.Margins(0, 0, 0, 0))
                    .build(),
            )
        } catch (exception: Exception) {
            if (pendingWebView === view) pendingWebView = null
            view.destroy()
            onError(exception.message ?: "Printing is not available.")
        }
    }
}
