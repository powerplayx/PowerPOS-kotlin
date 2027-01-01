package com.powerpos.mobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import com.powerpos.mobile.ui.i18n.AppLanguage
import com.powerpos.mobile.ui.i18n.AppStrings
import com.powerpos.mobile.ui.i18n.LocalAppStrings
import com.powerpos.mobile.ui.screens.BarcodeScannerScreen
import com.powerpos.mobile.ui.theme.PowerPosTheme

/**
 * Full-window camera scanner. Using its own activity rather than a dialog gives
 * the preview and controls a proper system-inset viewport on every device.
 */
class BarcodeScannerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("powerpos", MODE_PRIVATE)
        val language = AppLanguage.fromKey(prefs.getString("language", "en"))
        val darkTheme = prefs.getBoolean("dark_theme", false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            val strings = remember(language) { AppStrings(language) }
            CompositionLocalProvider(LocalAppStrings provides strings) {
                PowerPosTheme(darkTheme = darkTheme) {
                    BarcodeScannerScreen(
                        onCodeScanned = { code ->
                            setResult(RESULT_OK, Intent().putExtra(EXTRA_CODE, code))
                            finish()
                        },
                        onEnterManually = {
                            setResult(RESULT_MANUAL)
                            finish()
                        },
                        onDismiss = {
                            setResult(RESULT_CANCELED)
                            finish()
                        },
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_CODE = "com.powerpos.mobile.extra.SCANNED_CODE"
        const val RESULT_MANUAL = 2
    }
}
