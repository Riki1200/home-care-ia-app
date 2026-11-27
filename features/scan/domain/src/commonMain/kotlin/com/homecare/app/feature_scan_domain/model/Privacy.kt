package com.homecare.app.feature_scan_domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class SensitiveReason(override val wire: String) : WireEnum {
    ADDRESS("address"), PERSON("person"), ID_NUMBER("id_number"), VALUABLES("valuables"),
    SECURITY("security"), HEALTH("health"), OTHER("other"),
}

/** Outcome of the on-device Privacy Router for a text that might go to the cloud. */
@Serializable
sealed interface PrivacyVerdict {
    val text: String

    /** No sensitive content: OK to send (after consent). */
    @Serializable
    data class Safe(override val text: String) : PrivacyVerdict

    /** Sensitive: stays on device unless the user consents to send [sanitizedText]. */
    @Serializable
    data class Sensitive(
        override val text: String,
        val reasons: List<SensitiveReason>,
        val sanitizedText: String,
    ) : PrivacyVerdict

    /** The on-device classifier was unavailable: treated as sensitive unless the user overrides. */
    @Serializable
    data class Unverified(override val text: String) : PrivacyVerdict
}
