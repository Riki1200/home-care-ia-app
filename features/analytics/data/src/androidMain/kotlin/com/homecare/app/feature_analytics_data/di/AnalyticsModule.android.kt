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

package com.homecare.app.feature_analytics_data.di

import com.homecare.app.feature_analytics_data.MixPanelAnalyticsScope
import com.homecare.app.feature_analytics_data.get
import org.koin.dsl.module


actual val platformAnalyticsModule = module {
    single {
        MixPanelAnalyticsScope.get()
    }
}