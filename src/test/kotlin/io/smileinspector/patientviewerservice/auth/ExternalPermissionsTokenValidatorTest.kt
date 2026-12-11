package io.smileinspector.patientviewerservice.auth

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.micronaut.http.HttpRequest
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.smileinspector.patientviewerservice.service.UsersService
import io.smileinspector.patientviewerservice.controller.internal.HEALTH_CHECK_PATH
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.reactive.asFlow

class ExternalPermissionsTokenValidatorTest : StringSpec({

    val usersService = mockk<UsersService>()
    val validator = ExternalPermissionsTokenValidator(usersService)

    beforeTest {
        coEvery { usersService.getUserInfo(any()) } throws RuntimeException("users-api is down")
    }

    "does not resolve permissions for the health check" {
        val authentications = validator.validateToken("pt-probe", HttpRequest.GET<Any>(HEALTH_CHECK_PATH)).asFlow().toList()

        authentications.shouldBeEmpty()
        coVerify(exactly = 0) { usersService.getUserInfo(any()) }
    }

    "resolves permissions for any other path" {
        validator.validateToken("pt-probe", HttpRequest.GET<Any>("$HEALTH_CHECK_PATH/other")).asFlow().toList()

        coVerify(exactly = 1) { usersService.getUserInfo("Bearer pt-probe") }
    }
})
