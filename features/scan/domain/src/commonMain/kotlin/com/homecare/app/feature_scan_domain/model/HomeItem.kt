package com.homecare.app.feature_scan_domain.model

data class HomeItem(
    val id: String,
    val name: String,
    val brand: String?,
    val model: String?,
    val category: ItemCategory,
    val manufactureYear: Int?,
    val powerInfo: String?,
    val lastCondition: ItemCondition,
) {
    fun ageYears(currentYear: Int): Int? = manufactureYear?.let { (currentYear - it).coerceAtLeast(0) }
}

/** Result of reading an appliance label/nameplate. */
data class LabelReading(
    val name: String,
    val brand: String?,
    val model: String?,
    val category: ItemCategory,
    val manufactureYear: Int?,
    val powerInfo: String?,
)
