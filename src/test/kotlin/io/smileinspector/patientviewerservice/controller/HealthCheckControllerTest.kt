package io.smileinspector.patientviewerservice.controller

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.micronaut.context.env.Environment
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.test.annotation.MockBean
import io.micronaut.test.extensions.kotest5.annotation.MicronautTest
import io.mockk.coEvery
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.smileinspector.patientviewerservice.dto.HealthCheckResponse
import io.smileinspector.patientviewerservice.mock.MockViewerFilesStorageFactory
import io.smileinspector.patientviewerservice.storage.region.RegionSettingsRepository

@MicronautTest(transactional = false, environments = [Environment.TEST])
class HealthCheckControllerTest(
    @param:Client("/") val client: HttpClient,
    private val regionSettingsRepository: RegionSettingsRepository,
) : StringSpec() {

    @MockBean(RegionSettingsRepository::class)
    fun regionSettingsRepository(): RegionSettingsRepository = mockk()

    init {
        "returns OK to /status" {
            val response = client.toBlocking().exchange("/status", HealthCheckResponse::class.java)
            val body = response.body()

            response.status() shouldBe HttpStatus.OK
            body.status shouldBe "UP"
            body.message shouldBe "OK"
            body.application shouldBe "patient-viewer-service"
        }

        "returns UP to /v1/viewer/health when the database and S3 answer" {
            coEvery { regionSettingsRepository.ping() } just runs
            coEvery { MockViewerFilesStorageFactory.mock.ping() } just runs

            val response = client.toBlocking().exchange("/v1/viewer/health", HealthCheckResponse::class.java)

            response.status() shouldBe HttpStatus.OK
            response.body().status shouldBe "UP"
        }

        "returns 503 to /v1/viewer/health when the database fails" {
            coEvery { regionSettingsRepository.ping() } throws RuntimeException("DynamoDB is down")

            val exception = shouldThrow<HttpClientResponseException> {
                client.toBlocking().exchange("/v1/viewer/health", HealthCheckResponse::class.java)
            }

            exception.status shouldBe HttpStatus.SERVICE_UNAVAILABLE
        }
    }
}
