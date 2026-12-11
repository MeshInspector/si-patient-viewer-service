package io.smileinspector.patientviewerservice.dto

import io.micronaut.serde.annotation.Serdeable

@Serdeable
data class CaseFileUrl(val filePath: String, val url: String, val expiresIn: Int)
