package io.smileinspector.patientviewerservice.client.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable

@Serdeable
@Introspected
data class CaseTagResponse(
    val name: String,
    val value: String?,
) {
    companion object {
        const val REGION = "region"
    }
}
