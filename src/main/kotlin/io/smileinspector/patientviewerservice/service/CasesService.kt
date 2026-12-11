package io.smileinspector.patientviewerservice.service

import io.micronaut.retry.annotation.Retryable
import io.smileinspector.patientviewerservice.client.CasesApiClient
import io.smileinspector.patientviewerservice.client.dto.Case
import io.smileinspector.patientviewerservice.client.dto.CaseApplicationLinksResponse
import io.smileinspector.patientviewerservice.exceptions.RetryableExternalServiceException
import jakarta.inject.Singleton

@Singleton
@Retryable(
    attempts = "3",
    delay = "100ms",
    includes = [RetryableExternalServiceException::class]
)
class CasesService(val casesApiClient: CasesApiClient) {

    suspend fun getCase(caseCode: String): Case? {
        return casesApiClient.getCase(caseCode).getBodyOrThrow()
    }

    suspend fun getApplicationLinks(caseCode: String): CaseApplicationLinksResponse? {
        return casesApiClient.getApplicationLinks(caseCode).getBodyOrThrow()
    }
}
