package io.smileinspector.patientviewerservice.client

import io.micronaut.http.HttpHeaders
import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.Header
import io.micronaut.http.client.annotation.Client
import io.micronaut.retry.annotation.Retryable
import io.smileinspector.patientviewerservice.client.dto.PermissionsResponse
import io.smileinspector.patientviewerservice.client.dto.RegionRestrictedAccountsResponse

@Client(id = "users-api")
@Retryable(attempts = "3", delay = "100ms")
interface UsersApiClient {
    @Get(value = "/v1/users/current/permissions")
    suspend fun getUserInfo(
        @Header(HttpHeaders.AUTHORIZATION) bearer: String
    ): HttpResponse<PermissionsResponse>

    @Get(value = "/v1/accounts/region-restricted")
    suspend fun getRegionRestrictedAccounts(): RegionRestrictedAccountsResponse
}
