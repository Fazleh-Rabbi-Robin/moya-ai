package com.robin.moya.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.robin.moya.features.home.HomeScreen
import com.robin.moya.features.settings.SettingsScreen
import com.robin.moya.core.MoyaRuntime

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
}

@Composable
fun MoyaNavHost() {
    val appContext = LocalContext.current.applicationContext

    // One shared Moya brain, also used by the floating bubble.
    val voiceViewModel = remember { MoyaRuntime.voice(appContext) }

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
