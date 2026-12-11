package io.smileinspector.patientviewerservice.mock

import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Replaces
import io.mockk.mockk
import io.smileinspector.patientviewerservice.client.TokenApiClient
import jakarta.inject.Singleton

@Factory
class MockTokenApiClientFactory {

    companion object {
        val mock: TokenApiClient = mockk()
    }

    @Singleton
    @Replaces(TokenApiClient::class)
    fun mockTokenApiClient(): TokenApiClient = mock
}