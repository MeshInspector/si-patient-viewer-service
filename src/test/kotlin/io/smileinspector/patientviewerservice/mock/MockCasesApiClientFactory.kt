package io.smileinspector.patientviewerservice.mock

import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Replaces
import io.mockk.mockk
import io.smileinspector.patientviewerservice.client.CasesApiClient
import jakarta.inject.Singleton

@Factory
class MockCasesApiClientFactory {

    companion object {
        val mock: CasesApiClient = mockk()
    }

    @Singleton
    @Replaces(CasesApiClient::class)
    fun mockCasesApiClient(): CasesApiClient = mock
}