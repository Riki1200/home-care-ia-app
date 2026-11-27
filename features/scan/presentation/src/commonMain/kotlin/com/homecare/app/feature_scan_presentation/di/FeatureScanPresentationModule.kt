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

package com.homecare.app.feature_scan_presentation.di

import com.homecare.app.feature_scan_presentation.home.HomeSession
import com.homecare.app.feature_scan_presentation.home.MyHomeViewModel
import com.homecare.app.feature_scan_presentation.scan.ScanSession
import com.homecare.app.feature_scan_presentation.scan.ScanViewModel
import com.homecare.app.feature_scan_presentation.session.TabMemory
import com.homecare.app.feature_scan_presentation.repair.RepairSession
import com.homecare.app.feature_scan_presentation.seasons.SeasonSession
import com.homecare.app.feature_scan_presentation.tasks.TasksViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val featureScanPresentationModule = module {
    // App-scoped: work in progress outlives the screens and is persisted.
    singleOf(::ScanSession)
    singleOf(::HomeSession)
    singleOf(::TabMemory)
    singleOf(::RepairSession)
    singleOf(::SeasonSession)
    viewModelOf(::ScanViewModel)
    viewModelOf(::MyHomeViewModel)
    viewModelOf(::TasksViewModel)
}