package com.homecare.app.feature_scan_domain.di

import com.homecare.app.feature_scan_domain.debug.AiDebugLog
import com.homecare.app.feature_scan_domain.logics.DiagnoseLogic
import com.homecare.app.feature_scan_domain.logics.GeneratePlanLogic
import com.homecare.app.feature_scan_domain.logics.HomeLogics
import com.homecare.app.feature_scan_domain.logics.ReadLabelLogic
import com.homecare.app.feature_scan_domain.logics.RepairOrReplaceLogic
import com.homecare.app.feature_scan_domain.logics.SeasonChecklistLogic
import com.homecare.app.feature_scan_domain.logics.StructuredAi
import com.homecare.app.feature_scan_domain.privacy.CloudGate
import com.homecare.app.feature_scan_domain.privacy.PrivacyRouter
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/**
 * [com.homecare.app.feature_scan_domain.ai.AiEngine] is provided by the platform host app;
 * [com.homecare.app.feature_scan_domain.repository.HomeRepository] by the data module.
 */
val featureScanDomainModule = module {
    singleOf(::AiDebugLog)
    singleOf(::SettingsStore)
    factoryOf(::CloudGate)
    factoryOf(::StructuredAi)
    factoryOf(::DiagnoseLogic)
    factoryOf(::ReadLabelLogic)
    factoryOf(::GeneratePlanLogic)
    factoryOf(::RepairOrReplaceLogic)
    factoryOf(::SeasonChecklistLogic)
    factoryOf(::PrivacyRouter)
    factoryOf(::HomeLogics)
}
