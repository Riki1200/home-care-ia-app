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

package com.homecare.app

import androidx.compose.ui.window.ComposeUIViewController
import com.homecare.app.ai.IosAiBridge
import com.homecare.app.ai.IosAiEngine
import com.homecare.app.core.initKmpApp
import com.homecare.app.feature_scan_domain.ai.AiEngine
import org.koin.dsl.module

/**
 * iOS entry point. [aiBridge] is the Swift `SwiftAiEngine` (Firebase AI Logic + Apple Vision),
 * injected into shared code because Kotlin/Native can't call Swift-only APIs directly.
 */
fun mainViewController(aiBridge: IosAiBridge) = ComposeUIViewController(
    configure = {
        initKmpApp(
            koinConfig = {
                modules(module { single<AiEngine> { IosAiEngine(aiBridge) } })
            },
        )
    }
) {
    App()
}
