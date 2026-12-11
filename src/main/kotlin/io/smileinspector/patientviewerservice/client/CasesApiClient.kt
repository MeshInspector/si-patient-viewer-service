package io.smileinspector.patientviewerservice.client

import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.client.annotation.Client
import io.smileinspector.patientviewerservice.client.dto.CaseApplicationLinksResponse
import io.smileinspector.patientviewerservice.client.dto.CaseResponse

@Client(id = "cases-api")
interface CasesApiClient {
    @Get("/v1/cases/{code}")
    suspend fun getCase(@PathVariable code: String): HttpResponse<CaseResponse>

    @Get("/v1/cases/{code}/application-links")
    suspend fun getApplicationLinks(@PathVariable code: String): HttpResponse<CaseApplicationLinksResponse>
}
