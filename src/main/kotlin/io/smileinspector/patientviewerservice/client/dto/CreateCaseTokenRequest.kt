package io.smileinspector.patientviewerservice.client.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable

@Serdeable
@Introspected
data class CreateCaseTokenRequest(
    val filePaths: List<String>?,
    val revisionUid: String? = null,
    val revisionName: String? = null,
    val region: String? = null,
)
