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

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    // from build logic
    alias(libs.plugins.kotlin.serialization)
    id(libs.plugins.build.koin.core.get().pluginId)
    id(libs.plugins.build.common.get().pluginId)
}


kotlin {

    android {
        namespace = "com.homecare.app.feature_scan_domain"
        compileSdk {
            version = release(version = libs.versions.android.compileSdk.get().toInt())
        }
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
    }


    val xcfName = "starter:featureScanFeatureDomainKit"



    iosArm64 {
        binaries.framework {
            baseName = xcfName
        }
    }

    iosSimulatorArm64 {
        binaries.framework {
            baseName = xcfName
        }
    }

    sourceSets {
        commonMain {
            dependencies {
                implementation(libs.kotlin.stdlib)
                api(projects.features.core.domain)
                api(libs.kotlinx.datetime)
                implementation(libs.kotlinx.serialization.json)
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlinx.coroutines.test)
            }
        }

        androidMain {
            dependencies {

            }
        }


        iosMain {
            dependencies {

            }
        }
    }

}

// ---------------------------------------------------------------------------------------------
// Prompts: prompts/prompts.json (repo root) is the single source of truth, shared with the web
// app. This task turns it into a Kotlin map at build time.
// ---------------------------------------------------------------------------------------------
val promptsJson = rootProject.file("prompts/prompts.json")
val generatedPromptsDir = layout.buildDirectory.dir("generated/prompts/commonMain/kotlin")

val generatePrompts by tasks.registering {
    description = "Generates PromptTemplates.kt from prompts/prompts.json"
    inputs.file(promptsJson)
    outputs.dir(generatedPromptsDir)
    doLast {
        val flat = linkedMapOf<String, String>()
        fun walk(prefix: String, value: Any?) {
            if (value is Map<*, *>) {
                value.forEach { (k, v) -> walk(if (prefix.isEmpty()) "$k" else "$prefix.$k", v) }
            } else if (!prefix.startsWith("_")) {
                flat[prefix] = value.toString()
            }
        }
        walk("", groovy.json.JsonSlurper().parse(promptsJson))
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$").replace("\n", "\\n")
        val out = generatedPromptsDir.get()
            .file("com/homecare/app/feature_scan_domain/prompts/PromptTemplates.kt").asFile
        out.parentFile.mkdirs()
        out.writeText(buildString {
            appendLine("// GENERATED from prompts/prompts.json by :features:scan:domain:generatePrompts. Do not edit.")
            appendLine("package com.homecare.app.feature_scan_domain.prompts")
            appendLine()
            appendLine("internal object PromptTemplates {")
            appendLine("    val values: Map<String, String> = mapOf(")
            flat.forEach { (k, v) -> appendLine("        \"${esc(k)}\" to \"${esc(v)}\",") }
            appendLine("    )")
            appendLine("}")
        })
    }
}

kotlin.sourceSets.named("commonMain") {
    kotlin.srcDir(generatePrompts)
}

