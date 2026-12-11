package io.smileinspector.patientviewerservice.client

import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.Post
import io.micronaut.http.annotation.Put
import io.micronaut.http.client.annotation.Client
import io.micronaut.retry.annotation.Retryable
import io.smileinspector.patientviewerservice.client.dto.CaseTokenResponse
import io.smileinspector.patientviewerservice.client.dto.CreateCaseTokenRequest
import io.smileinspector.patientviewerservice.client.dto.MoveCaseTokensToRegionRequest
import io.smileinspector.patientviewerservice.client.dto.TokenGrantedDataResponse

@Client(id = "tokens-api")
@Retryable(attempts = "3", delay = "100ms")
interface TokenApiClient {
    @Get(value = "/v1/tokens/cases/{code}")
    suspend fun fetchCaseTokenClaims(
        @PathVariable code: String,
    ): HttpResponse<TokenGrantedDataResponse>

    @Post(value = "/v1/tokens/cases/{code}")
    suspend fun createCaseToken(
        @PathVariable code: String,
        @Body request: CreateCaseTokenRequest?,
    ): HttpResponse<CaseTokenResponse>

    @Get(value = "/v1/tokens/{tokenId}")
    suspend fun findByTokenId(
        @PathVariable tokenId: String,
    ): HttpResponse<TokenGrantedDataResponse>

    @Put(value = "/v1/tokens/cases/{code}/region")
    suspend fun moveCaseTokensToRegion(
        @PathVariable code: String,
        @Body request: MoveCaseTokensToRegionRequest,
    ): HttpResponse<Unit>
}
