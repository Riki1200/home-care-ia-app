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

package com.homecare.app.feature_analytics_domain

import com.homecare.app.feature_analytics_domain.referrer.InstallReferrerTracker
import com.homecare.app.utils.StarterAndroidProvider
import com.homecare.app.utils.requireApplication
import com.homecare.app.utils.starter.AndroidOnlyStarterApi

@AndroidOnlyStarterApi
actual suspend fun EventsTracker.trackInstallAttribution() {
    val application = StarterAndroidProvider.requireApplication()
    val referrer = InstallReferrerTracker.create()
    referrer.capture(application)
}



















