package com.powerpos.mobile.ui.components

import android.graphics.Color
import android.os.Build
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.powerpos.mobile.domain.ReportHtml
import com.powerpos.mobile.domain.Shop
import com.powerpos.mobile.domain.ShopReport

/**
 * Displays a self-contained HTML report. The document has no scripts or
 * external resources; JavaScript, storage and network loading stay disabled.
 */
@Suppress("DEPRECATION")
@Composable
fun ReportHtmlPreview(
    report: ShopReport,
    shop: Shop?,
    modifier: Modifier = Modifier,
) {
    val html = remember(report, shop) { ReportHtml.document(report, shop) }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.rgb(245, 243, 238))
                settings.apply {
                    javaScriptEnabled = false
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    blockNetworkLoads = true
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        forceDark = WebSettings.FORCE_DARK_OFF
                    }
                }
                webViewClient = WebViewClient()
                tag = html
                loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        update = { view ->
            if (view.tag != html) {
                view.tag = html
                view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        onRelease = { view ->
            view.stopLoading()
            view.destroy()
        },
    )
}
