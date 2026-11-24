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

package com.homecare.app.androidapp

import android.app.Application
import com.homecare.app.androidapp.ai.AndroidAiEngine
import com.homecare.app.core.initKmpApp
import com.homecare.app.feature_scan_domain.ai.AiEngine
import org.koin.dsl.module
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger

class MyApplication : Application() {

    companion object {
        private const val TAG = "MyApplication"
    }

    override fun onCreate() {
        super.onCreate()
        // Must run before any Firebase AI Logic call.
        AppCheckInstaller.install(this)
        initKmpApp(
            koinConfig = {
                androidLogger()
                androidContext(this@MyApplication)
                // Platform AI engine (Firebase AI Logic hybrid: Gemini Nano + Gemini cloud).
                modules(module {
                    single<AiEngine> { AndroidAiEngine(cloudModelName = { AndroidAiEngine.DEFAULT_CLOUD_MODEL }) }
                })
            }
        )
    }
}

