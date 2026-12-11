package io.smileinspector.patientviewerservice.service

import io.micronaut.retry.annotation.Retryable
import io.smileinspector.patientviewerservice.client.UsersApiClient
import io.smileinspector.patientviewerservice.client.dto.PermissionsResponse
import io.smileinspector.patientviewerservice.exceptions.RetryableExternalServiceException
import jakarta.inject.Singleton

@Singleton
@Retryable(
    attempts = "3",
    delay = "100ms",
    includes = [RetryableExternalServiceException::class]
)
class UsersService(val usersApiClient: UsersApiClient) {

    suspend fun getUserInfo(bearerToken: String): PermissionsResponse {
        return usersApiClient.getUserInfo(bearerToken).getBodyOrThrow() ?: throw IllegalAccessException("Failed to fetch user info")
    }
}