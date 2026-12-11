package io.smileinspector.patientviewerservice.client.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

@Serdeable
@Introspected
data class FilePathsRequest(
    @field:NotEmpty
    val filePaths: List<String>,
    // revisionUid is generated on clients (SI) so it can be a random string, not a UUID
    val revisionUid: String? = null,
    val revisionName: String? = null,
)
