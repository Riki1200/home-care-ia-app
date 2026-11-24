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

package com.homecare.app.utils.di

import com.homecare.app.utils.datastore.AppDataStore
import com.homecare.app.utils.files.KmpFileManager
import com.homecare.app.utils.files.StarterFileManager
import com.homecare.app.utils.intents.IntentUtils
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

actual val platformUtilsModule = module {
    singleOf(::AppDataStore)
    singleOf(::IntentUtils)
    single {
        StarterFileManager(
            context = get(),
            activity = null,
        )
    }
    singleOf(::KmpFileManager)
}