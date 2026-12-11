package io.smileinspector.patientviewerservice.mock

import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Replaces
import io.mockk.mockk
import io.smileinspector.patientviewerservice.client.AccountRegionsApiClient
import jakarta.inject.Singleton

@Factory
class MockAccountRegionsApiClientFactory {

    companion object {
        val mock: AccountRegionsApiClient = mockk()
    }

    @Singleton
    @Replaces(AccountRegionsApiClient::class)
    fun mockAccountRegionsApiClient(): AccountRegionsApiClient = mock
}
