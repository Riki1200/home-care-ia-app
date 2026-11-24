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

import com.homecare.app.utils.logging.Log

actual suspend fun EventsTracker.trackInstallAttribution() {
    Log.i("StarterEventsTracker", "No Referrer API Available on iOS use AppStoreConnect")
}