package io.smileinspector.patientviewerservice.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable

@Serdeable
@Introspected
data class PresignedUrlsDownloadResponse(
    val caseFileUrls: List<CaseFileUrl>
)
