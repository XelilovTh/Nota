package com.xelilovth.nota

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xelilovth.nota.domain.model.ThemeMode
import com.xelilovth.nota.domain.repository.UsageRepository
import com.xelilovth.nota.presentation.NotaApp
import com.xelilovth.nota.presentation.settings.SettingsViewModel
import com.xelilovth.nota.ui.theme.NotaTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var usageRepository: UsageRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.xelilovth.nota.data.media.PlaybackPlayerHolder.session(applicationContext)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            NotaTheme(darkTheme = darkTheme) {
                NotaApp()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppVisibility.isAppVisible = true
        usageRepository.onAppOpened()
    }

    override fun onStop() {
        AppVisibility.isAppVisible = false
        super.onStop()
    }
}
