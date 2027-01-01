package com.powerpos.mobile.ui.components

import android.graphics.Color
import android.os.Build
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.powerpos.mobile.data.ShopLogo
import com.powerpos.mobile.domain.PreSaleBill
import com.powerpos.mobile.domain.PreSaleBillHtml

/**
 * Displays the same self-contained HTML5 pre-sale bill used for printing.
 * JavaScript, storage and network loading stay disabled; the logo, if any, and
 * the optional self-order QR are embedded in the document itself.
 */
@Suppress("DEPRECATION")
@Composable
fun PreSaleBillPreview(
    bill: PreSaleBill,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val logoUri = remember(context, bill.shop.imagePath) {
        ShopLogo.dataUri(context, bill.shop.imagePath)
    }
    val html = remember(bill, logoUri) {
        PreSaleBillHtml.document(bill, logoUri)
    }
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            WebView(viewContext).apply {
                setBackgroundColor(Color.WHITE)
                isFocusable = false
                isFocusableInTouchMode = false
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
