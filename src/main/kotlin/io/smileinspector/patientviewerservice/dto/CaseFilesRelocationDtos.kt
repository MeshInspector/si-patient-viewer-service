package io.smileinspector.patientviewerservice.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable

@Serdeable
@Introspected
data class RelocateCaseFilesRequest(
    val sourceRegion: String?,
    val targetRegion: String,
)

@Serdeable
@Introspected
data class RelocateCaseFilesResponse(
    val tokenIds: List<String>,
    val fileCount: Int,
)

@Serdeable
@Introspected
data class DeleteRelocatedCaseFilesRequest(
    val region: String?,
    val tokenIds: List<String>,
)

@Serdeable
@Introspected
data class DeleteRelocatedCaseFilesResponse(
    val tokenIds: List<String>,
    val fileCount: Int,
)
