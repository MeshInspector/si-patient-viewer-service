package io.smileinspector.patientviewerservice.client

import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.client.annotation.Client
import io.smileinspector.patientviewerservice.client.dto.AccountRegionsResponse
import java.util.UUID

@Client(id = "accounts-api")
interface AccountRegionsApiClient {
    @Get("/v1/account-regions/{accountUid}")
    suspend fun getAccountRegions(@PathVariable accountUid: UUID): HttpResponse<AccountRegionsResponse>

    @Get("/v1/account-regions/current")
    suspend fun getCurrentAccountRegions(): HttpResponse<AccountRegionsResponse>
}
