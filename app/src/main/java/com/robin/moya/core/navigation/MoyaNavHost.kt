package com.robin.moya.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.robin.moya.features.home.HomeScreen
import com.robin.moya.features.settings.SettingsScreen
import com.robin.moya.features.voice.VoiceViewModel
import com.robin.moya.data.preferences.SharedPrefsSettings
import com.robin.moya.domain.usecases.MoyaBrain
import com.robin.moya.services.ai.GeminiProvider
import com.robin.moya.services.phone.AndroidPhoneActions
import com.robin.moya.services.speech.AndroidSpeechToText
import com.robin.moya.services.speech.AndroidTextToSpeech

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
}

@Composable
fun MoyaNavHost() {
    val appContext = LocalContext.current.applicationContext

    // One VoiceViewModel for the whole activity, shared by Home and Settings.
    val voiceViewModel: VoiceViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val settings = SharedPrefsSettings(appContext)
                VoiceViewModel(
                    stt = AndroidSpeechToText(appContext),
                    tts = AndroidTextToSpeech(appContext),
                    brain = MoyaBrain(GeminiProvider(settings)),
                    settings = settings,
                    phone = AndroidPhoneActions(appContext),
                )
            }
        },
    )

    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = voiceViewModel,
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                viewModel = voiceViewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
