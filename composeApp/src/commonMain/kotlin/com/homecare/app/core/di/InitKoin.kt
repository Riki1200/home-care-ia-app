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

package com.homecare.app.core.di

import com.homecare.app.core.datastore.di.dataStoreModule
import com.homecare.app.core.events.di.eventsModule
import com.homecare.app.feature_analytics_data.di.analyticsDataModule
import com.homecare.app.feature_analytics_domain.di.analyticsDomainModule
import com.homecare.app.feature_core_data.di.coreDataModule
import com.homecare.app.feature_core_domain.di.coreDomainModule
import com.homecare.app.feature_core_presentation.di.corePresentationModule
import com.homecare.app.feature_database.di.databaseModule
import com.homecare.app.feature_notifications_core.notificationsCoreModule
import com.homecare.app.feature_notifications_local.notificationsLocalModule
import com.homecare.app.feature_notifications_push.notificationsPushModule
import com.homecare.app.feature_purchases_data.di.purchasesDataModule
import com.homecare.app.feature_purchases_domain.di.purchasesDomainModule
import com.homecare.app.feature_purchases_presentation.di.purchasesPresentationModule
import com.homecare.app.feature_remote_config_data.di.remoteConfigDataModule
import com.homecare.app.feature_remote_config_domain.di.remoteConfigDomainModule
import com.homecare.app.feature_remote_config_domain.RemoteConfigRepository
import com.homecare.app.feature_scan_domain.ai.AiConfig
import com.homecare.app.feature_scan_domain.ai.RemoteAiConfig
import com.homecare.app.feature_scan_data.di.featureScanDataModule
import com.homecare.app.feature_scan_domain.di.featureScanDomainModule
import com.homecare.app.feature_scan_presentation.di.featureScanPresentationModule
import com.homecare.app.utils.di.utilsModule
import com.homecare.app.core.KmpAppInitializer
import com.homecare.app.core.navigation.appNavigationModule
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

private val starterModules = module {
    includes(
        /*Starter Core Modules*/
        coreDataModule,
        coreDomainModule,
        corePresentationModule,
        utilsModule,
        eventsModule,
        dataStoreModule,
        /*Feature: Database*/
        databaseModule,
        /*Feature: Purchases*/
        purchasesDataModule,
        purchasesDomainModule,
        purchasesPresentationModule,
        /*Feature: Analytics*/
        analyticsDomainModule,
        analyticsDataModule,
        /*Feature: Navigation*/
        appNavigationModule,
        /*Feature: RemoteConfig*/
        remoteConfigDataModule,
        remoteConfigDomainModule,
        /*Feature: Notifications*/
        notificationsCoreModule,
        notificationsLocalModule,
        notificationsPushModule,
    )
}

private val kmpAppInitializerModule = module {
    singleOf(::KmpAppInitializer)
}

/** AI switches from Firebase Remote Config (cloud model name, cloud kill switch). */
private val aiConfigModule = module {
    single<AiConfig> {
        val remoteConfig = get<RemoteConfigRepository>()
        RemoteAiConfig { key -> remoteConfig.get(key) }
    }
}

internal fun initKoin(config: KoinAppDeclaration? = null) {
    startKoin {
        config?.invoke(this)
        modules(
            starterModules,
            kmpAppInitializerModule,
            aiConfigModule,
            /* Add Modules Here */
            featureScanDataModule,
            featureScanDomainModule,
            featureScanPresentationModule
        )
    }
}



















