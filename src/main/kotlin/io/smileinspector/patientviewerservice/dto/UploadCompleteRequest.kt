package io.smileinspector.patientviewerservice.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable
import jakarta.validation.constraints.NotEmpty

@Serdeable
@Introspected
data class UploadCompleteRequest(
    @field:NotEmpty
    val tokenId: String,

    @field:NotEmpty
    val filePaths: List<String>,
)
