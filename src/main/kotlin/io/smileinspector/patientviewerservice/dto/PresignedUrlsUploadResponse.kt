package io.smileinspector.patientviewerservice.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable

@Serdeable
@Introspected
data class PresignedUrlsUploadResponse(
    val tokenId: String,
    val caseFileUrls: List<CaseFileUrl>,
)