package io.smileinspector.patientviewerservice.client.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable

@Serdeable
@Introspected
data class AccountRegionsResponse(
    val defaultRegion: String,
    val regions: List<AccountRegionResponse> = emptyList(),
    val mirroredRegions: Map<String, String> = emptyMap(),
)

@Serdeable
@Introspected
data class AccountRegionResponse(
    val region: String,
    val isDefault: Boolean = false,
    val isEnabled: Boolean = false,
)
