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
import com.homecare.app.core.initKmpApp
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
            }
        )
    }
}

