package io.smileinspector.patientviewerservice.mock

import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Replaces
import io.mockk.mockk
import io.smileinspector.patientviewerservice.client.UsersApiClient
import jakarta.inject.Singleton

@Factory
class MockUsersApiClientFactory {

    companion object {
        val mock: UsersApiClient = mockk()
    }

    @Singleton
    @Replaces(UsersApiClient::class)
    fun mockUsersApiClient(): UsersApiClient = mock
}
