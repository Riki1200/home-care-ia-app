package com.homecare.app.feature_scan_domain.model

import kotlinx.serialization.Serializable

/** Wire values are the lowercase JSON values used in prompts/schemas. */
interface WireEnum {
    val wire: String
}

inline fun <reified T> wireOf(value: String?, default: T): T where T : Enum<T>, T : WireEnum =
    enumValues<T>().firstOrNull { it.wire.equals(value?.trim(), ignoreCase = true) } ?: default

@Serializable
enum class ItemCategory(override val wire: String) : WireEnum {
    APPLIANCE("appliance"), PLUMBING("plumbing"), ELECTRICAL("electrical"), HVAC("hvac"),
    STRUCTURE("structure"), ROOF("roof"), FURNITURE("furniture"), VEHICLE("vehicle"),
    GARDEN("garden"), OTHER("other"),
}

@Serializable
enum class ItemCondition(override val wire: String) : WireEnum {
    GOOD("good"), WORN("worn"), DIRTY("dirty"), DAMAGED("damaged"), FAILING("failing"), UNKNOWN("unknown"),
}

@Serializable
enum class Severity(override val wire: String) : WireEnum {
    LOW("low"), MEDIUM("medium"), HIGH("high"), URGENT("urgent"),
}

@Serializable
enum class CareAction(override val wire: String) : WireEnum {
    MONITOR("monitor"), CLEAN("clean"), REPAIR("repair"), REPLACE("replace"), CALL_PRO("call_pro"),
}
