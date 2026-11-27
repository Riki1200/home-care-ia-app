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

package com.homecare.app.feature_scan_data.di

import com.homecare.app.feature_scan_data.repository.RoomHomeRepository
import com.homecare.app.feature_scan_data.session.DataStoreSessionBackend
import com.homecare.app.feature_scan_data.settings.DataStoreSettingsBackend
import com.homecare.app.feature_scan_domain.session.SessionBackend
import com.homecare.app.feature_scan_domain.session.SessionStore
import com.homecare.app.feature_scan_domain.settings.SettingsBackend
import com.homecare.app.feature_scan_domain.repository.HomeRepository
import org.koin.dsl.module

val featureScanDataModule = module {
    single<HomeRepository> { RoomHomeRepository(get()) }
    single<SettingsBackend> { DataStoreSettingsBackend(get()) }
    single<SessionBackend> { DataStoreSessionBackend(get()) }
    single { SessionStore(get()) }
}
