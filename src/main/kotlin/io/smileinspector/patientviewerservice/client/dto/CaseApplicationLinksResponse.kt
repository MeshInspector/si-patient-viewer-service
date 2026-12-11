package io.smileinspector.patientviewerservice.client.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable

@Serdeable
@Introspected
data class CaseApplicationLinksResponse(val patientViewerDomain: String)
