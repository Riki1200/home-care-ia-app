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

package com.homecare.app.feature_scan_domain.di

import com.homecare.app.feature_scan_domain.debug.AiDebugLog
import com.homecare.app.feature_scan_domain.logics.DiagnoseLogic
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/** [com.homecare.app.feature_scan_domain.ai.AiEngine] is provided by the platform host app. */
val featureScanDomainModule = module {
    singleOf(::AiDebugLog)
    factoryOf(::DiagnoseLogic)
}