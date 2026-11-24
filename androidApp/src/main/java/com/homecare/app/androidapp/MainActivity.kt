/*
 *
 *  *
 *  *  * Copyright (c) 2026
 *  *  *
 *  *  * Author: Athar Gul
 *  *  * GitHub: https://github.com/DevAtrii/Kmp-Starter-Template
 *  *  * YouTube: https://www.youtube.com/@devatrii/videos
 *  *  *
 *  *  * All rights reserved.
 *  *
 *  *
 *
 */

@file:Suppress("DEPRECATION")

package com.homecare.app.androidapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.google.accompanist.systemuicontroller.SystemUiController
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import com.homecare.app.core.datastore.theme.ThemeDataStore
import com.homecare.app.core.events.enums.ThemeMode
import com.homecare.app.ui_utils.providers.ProvideActivityScope
import com.homecare.app.ui_utils.side_effects.ObserveAsEvents
import com.homecare.app.App
import org.koin.compose.koinInject

class MainActivity : ComponentActivity() {

    private val activity = this

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            ProvideActivityScope(activity = activity) {
                AndroidSideEffects()
                App()
            }
        }
    }


    @Composable
    private fun AndroidSideEffects(
        themeDataStore: ThemeDataStore = koinInject(),
        systemUiController: SystemUiController = rememberSystemUiController(),
    ) {
        val isSystemInDarkTheme = isSystemInDarkTheme()
        ObserveAsEvents(
            flow = themeDataStore.themeMode
        ) { themeMode ->
            val darkIcons = when (themeMode) {
                ThemeMode.LIGHT -> true
                ThemeMode.DARK -> false
                ThemeMode.SYSTEM -> !isSystemInDarkTheme
            }
            systemUiController.setStatusBarColor(
                color = Color.Transparent,
                darkIcons = darkIcons
            )
        }
    }


}


















