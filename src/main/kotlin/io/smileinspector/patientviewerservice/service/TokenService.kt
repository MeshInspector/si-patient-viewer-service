package io.smileinspector.patientviewerservice.service

import io.micronaut.retry.annotation.Retryable
import io.smileinspector.patientviewerservice.client.TokenApiClient
import io.smileinspector.patientviewerservice.client.dto.CaseTokenResponse
import io.smileinspector.patientviewerservice.client.dto.CreateCaseTokenRequest
import io.smileinspector.patientviewerservice.client.dto.MoveCaseTokensToRegionRequest
import io.smileinspector.patientviewerservice.client.dto.TokenGrantedDataResponse
import io.smileinspector.patientviewerservice.exceptions.RetryableExternalServiceException
import jakarta.inject.Singleton

@Singleton
@Retryable(
    attempts = "3",
    delay = "100ms",
    includes = [RetryableExternalServiceException::class]
)
class TokenService(
    val tokenApiClient: TokenApiClient
) {

    suspend fun fetchCaseTokenClaims(code: String): TokenGrantedDataResponse? {
        return tokenApiClient.fetchCaseTokenClaims(code).getBodyOrThrow()
    }

    suspend fun createCaseToken(code: String, request: CreateCaseTokenRequest): CaseTokenResponse {
        return tokenApiClient.createCaseToken(code, request).getBodyOrThrow() ?:  throw RuntimeException("Failed to create case token: empty response body")
    }

    suspend fun findByTokenId(tokenId: String): TokenGrantedDataResponse? {
        return tokenApiClient.findByTokenId(tokenId).getBodyOrThrow()
    }

    suspend fun moveCaseTokensToRegion(code: String, request: MoveCaseTokensToRegionRequest) {
        val status = tokenApiClient.moveCaseTokensToRegion(code, request).status
        if (status.code >= 500) throw RetryableExternalServiceException("Tokens API retryable failure: $status")
        if (status.code !in 200..299) throw RuntimeException("Tokens API refused to move tokens of case $code: $status")
    }
}
