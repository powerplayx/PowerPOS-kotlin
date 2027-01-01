package com.powerpos.mobile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.powerpos.mobile.ui.AppRoot
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.i18n.AppStrings
import com.powerpos.mobile.ui.i18n.LocalAppStrings
import com.powerpos.mobile.ui.theme.PowerPosTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PosViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 7101)
        }
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val strings = remember(state.language) { AppStrings(state.language) }
            CompositionLocalProvider(LocalAppStrings provides strings) {
                PowerPosTheme(state.darkTheme) {
                    SideEffect {
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        controller.isAppearanceLightStatusBars = !state.darkTheme
                        controller.isAppearanceLightNavigationBars = !state.darkTheme
                    }
                    AppRoot(viewModel, state)
                }
            }
        }
    }
}
