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

import com.homecare.app.feature_scan_presentation.home.MyHomeViewModel
import com.homecare.app.feature_scan_presentation.scan.ScanViewModel
import com.homecare.app.feature_scan_presentation.tasks.TasksViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val featureScanPresentationModule = module {
    viewModelOf(::ScanViewModel)
    viewModelOf(::MyHomeViewModel)
    viewModelOf(::TasksViewModel)
}