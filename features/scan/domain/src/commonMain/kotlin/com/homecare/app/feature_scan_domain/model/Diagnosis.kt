package com.homecare.app.feature_scan_domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Diagnosis(
    val item: String,
    val category: ItemCategory,
    val condition: ItemCondition,
    val severity: Severity,
    val action: CareAction,
    val urgencyDays: Int,
    val diy: Boolean,
    val steps: List<String>,
    val safetyNote: String,
    val summary: String,
)
