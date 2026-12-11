package io.smileinspector.patientviewerservice.client.dto

import io.micronaut.core.annotation.Introspected
import io.micronaut.serde.annotation.Serdeable

@Serdeable
@Introspected
data class TokenGrantedDataResponse(
    val accountUid: String,
    val permissions: List<String>,
    val caseCode: String?,
    val userUid: String?,
    val filePaths: List<String>?,
    val tokenId: String,
    val token: String,
    val region: String? = null,
)
