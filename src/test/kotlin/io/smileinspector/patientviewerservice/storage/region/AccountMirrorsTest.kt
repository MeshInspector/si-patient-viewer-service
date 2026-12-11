package io.smileinspector.patientviewerservice.storage.region

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.micronaut.http.HttpResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.smileinspector.patientviewerservice.client.AccountRegionsApiClient
import io.smileinspector.patientviewerservice.client.dto.AccountRegionsResponse
import io.smileinspector.patientviewerservice.service.UserSecurityContext
import java.net.URI
import java.util.UUID

class AccountMirrorsTest : StringSpec({

    val presigned = URI(
        "https://example-patient-viewer-files.s3.amazonaws.com/1234/GR1/a%20b.otps?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Signature=abc%2Fdef"
    ).toURL()
    val mirrored =
        "https://example-patient-viewer-files-s3.mirror.example/1234/GR1/a%20b.otps?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Signature=abc%2Fdef"

    fun securityContext(accountUid: UUID?) = mockk<UserSecurityContext> { every { findAccountUid() } returns accountUid }

    fun client(mirroredRegions: Map<String, String>) = mockk<AccountRegionsApiClient> {
        coEvery { getCurrentAccountRegions() } returns
            HttpResponse.ok(AccountRegionsResponse(defaultRegion = "us-east-1", mirroredRegions = mirroredRegions))
    }

    "routes a link of a mirrored region through the bucket's mirror host and asks AMS once per account" {
        val client = client(mapOf("us-east-1" to "mirror.example"))
        val mirrors = AccountMirrors(client, securityContext(UUID.randomUUID()))

        mirrors.mirroredUrl(presigned, "example-patient-viewer-files", "us-east-1") shouldBe mirrored
        mirrors.mirroredUrl(presigned, "example-patient-viewer-files", "us-east-1") shouldBe mirrored
        coVerify(exactly = 1) { client.getCurrentAccountRegions() }
    }

    "leaves a link unchanged for a region without a mirror, without an account and when AMS fails" {
        val failing = mockk<AccountRegionsApiClient> { coEvery { getCurrentAccountRegions() } throws RuntimeException("ams is unavailable") }

        AccountMirrors(client(mapOf("us-east-1" to "mirror.example")), securityContext(UUID.randomUUID()))
            .mirroredUrl(presigned, "example-patient-viewer-files", "selectel") shouldBe presigned.toExternalForm()
        AccountMirrors(mockk(), securityContext(null))
            .mirroredUrl(presigned, "example-patient-viewer-files", "us-east-1") shouldBe presigned.toExternalForm()
        AccountMirrors(failing, securityContext(UUID.randomUUID()))
            .mirroredUrl(presigned, "example-patient-viewer-files", "us-east-1") shouldBe presigned.toExternalForm()
    }
})
