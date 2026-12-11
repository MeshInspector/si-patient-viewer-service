package io.smileinspector.patientviewerservice.controller

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.core.test.TestCase
import io.kotest.matchers.shouldBe
import io.micronaut.context.env.Environment
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.test.extensions.kotest5.annotation.MicronautTest
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.smileinspector.patientviewerservice.client.dto.AccountRegionResponse
import io.smileinspector.patientviewerservice.client.dto.AccountRegionsResponse
import io.smileinspector.patientviewerservice.client.dto.CaseResponse
import io.smileinspector.patientviewerservice.client.dto.MoveCaseTokensToRegionRequest
import io.smileinspector.patientviewerservice.client.dto.TokenGrantedDataResponse
import io.smileinspector.patientviewerservice.dto.DeleteRelocatedCaseFilesRequest
import io.smileinspector.patientviewerservice.dto.DeleteRelocatedCaseFilesResponse
import io.smileinspector.patientviewerservice.dto.RelocateCaseFilesRequest
import io.smileinspector.patientviewerservice.dto.RelocateCaseFilesResponse
import io.smileinspector.patientviewerservice.mock.MockAccountRegionsApiClientFactory
import io.smileinspector.patientviewerservice.mock.MockCasesApiClientFactory
import io.smileinspector.patientviewerservice.mock.MockTokenApiClientFactory
import io.smileinspector.patientviewerservice.mock.MockViewerFilesStorageFactory
import java.util.UUID

@MicronautTest(transactional = false, environments = [Environment.TEST])
class CaseFilesRelocationControllerTest(
    @param:Client("/") val client: HttpClient,
) : StringSpec() {

    private val casesApiClient = MockCasesApiClientFactory.mock
    private val tokenApiClient = MockTokenApiClientFactory.mock
    private val accountRegionsApiClient = MockAccountRegionsApiClientFactory.mock
    private val storage = MockViewerFilesStorageFactory.mock

    companion object {
        val ACCOUNT_UID: UUID = UUID.fromString("00000000-0000-0000-0000-000000000002")
        const val CASE_CODE = "CASE-REL-1"
        const val SOURCE = "us-east-1"
        const val TARGET = "selectel"
        val GR1_KEYS = listOf("$CASE_CODE/GR1/case_si_${CASE_CODE}_preview_r1.otps")
        val GR2_KEYS = listOf("$CASE_CODE/GR2/case_si_${CASE_CODE}_preview_r2.otps", "$CASE_CODE/GR2/extra.otps")
    }

    override suspend fun beforeTest(testCase: TestCase) {
        clearMocks(casesApiClient, tokenApiClient, accountRegionsApiClient, storage)
        stubCase(ACCOUNT_UID)
        coEvery { accountRegionsApiClient.getAccountRegions(ACCOUNT_UID) } returns HttpResponse.ok(
            AccountRegionsResponse(
                defaultRegion = SOURCE,
                regions = listOf(
                    AccountRegionResponse(SOURCE, isDefault = true, isEnabled = true),
                    AccountRegionResponse(TARGET, isEnabled = true),
                    AccountRegionResponse("not-enabled", isEnabled = false),
                ),
            )
        )
        coEvery { storage.listKeys("$CASE_CODE/", SOURCE) } returns GR1_KEYS + GR2_KEYS + "$CASE_CODE/stray.otps"
        coEvery { storage.isSameStore(any(), any()) } answers { firstArg<String?>() == secondArg<String?>() }
        coEvery { storage.copyFile(any(), any(), any()) } returns Unit
        coEvery { storage.deleteFiles(any(), any()) } returns Unit
        coEvery { tokenApiClient.moveCaseTokensToRegion(any(), any()) } returns HttpResponse.noContent()
    }

    init {
        "POST relocate copies the files of every share and points their tokens at the target region" {
            val response = relocate(RelocateCaseFilesRequest(SOURCE, TARGET))

            response.tokenIds.toSet() shouldBe setOf("GR1", "GR2")
            response.fileCount shouldBe 3
            (GR1_KEYS + GR2_KEYS).forEach { coVerify(exactly = 1) { storage.copyFile(it, SOURCE, TARGET) } }
            coVerify(exactly = 0) { storage.copyFile("$CASE_CODE/stray.otps", any(), any()) }
            coVerify(exactly = 1) {
                tokenApiClient.moveCaseTokensToRegion(
                    CASE_CODE,
                    match<MoveCaseTokensToRegionRequest> { it.region == TARGET && it.tokenIds.toSet() == setOf("GR1", "GR2") },
                )
            }
            coVerify(exactly = 0) { storage.deleteFiles(any(), any()) }
        }

        "POST relocate only switches the tokens when both regions share the same storage" {
            coEvery { storage.isSameStore(SOURCE, TARGET) } returns true

            relocate(RelocateCaseFilesRequest(SOURCE, TARGET))

            coVerify(exactly = 0) { storage.copyFile(any(), any(), any()) }
            coVerify(exactly = 1) { tokenApiClient.moveCaseTokensToRegion(CASE_CODE, any()) }
        }

        "POST relocate does nothing for a case without shares" {
            coEvery { storage.listKeys("$CASE_CODE/", SOURCE) } returns emptyList()

            relocate(RelocateCaseFilesRequest(SOURCE, TARGET)) shouldBe RelocateCaseFilesResponse(emptyList(), 0)

            coVerify(exactly = 0) { tokenApiClient.moveCaseTokensToRegion(any(), any()) }
        }

        "POST relocate leaves the tokens and the source files alone when a copy fails" {
            coEvery { storage.copyFile(GR2_KEYS[0], SOURCE, TARGET) } throws RuntimeException("boom")

            statusOf { relocate(RelocateCaseFilesRequest(SOURCE, TARGET)) } shouldBe HttpStatus.INTERNAL_SERVER_ERROR

            coVerify(exactly = 0) { tokenApiClient.moveCaseTokensToRegion(any(), any()) }
            coVerify(exactly = 0) { storage.deleteFiles(any(), any()) }
        }

        "POST relocate rejects a region that is not enabled for the account" {
            statusOf { relocate(RelocateCaseFilesRequest(SOURCE, "not-enabled")) } shouldBe HttpStatus.BAD_REQUEST
            statusOf { relocate(RelocateCaseFilesRequest(SOURCE, "someone-elses-minio")) } shouldBe HttpStatus.BAD_REQUEST

            coVerify(exactly = 0) { storage.copyFile(any(), any(), any()) }
        }

        "POST relocate rejects the current region" {
            statusOf { relocate(RelocateCaseFilesRequest(SOURCE, SOURCE)) } shouldBe HttpStatus.BAD_REQUEST
        }

        "POST relocate rejects a case of another account" {
            stubCase(UUID.randomUUID())

            statusOf { relocate(RelocateCaseFilesRequest(SOURCE, TARGET)) } shouldBe HttpStatus.FORBIDDEN

            coVerify(exactly = 0) { storage.copyFile(any(), any(), any()) }
        }

        "POST relocated/delete removes only the shares whose token already points at another storage" {
            stubToken("GR1", TARGET)
            stubToken("GR2", SOURCE)

            val response = deleteRelocated(DeleteRelocatedCaseFilesRequest(SOURCE, listOf("GR1", "GR2", "GR-GONE")))

            response shouldBe DeleteRelocatedCaseFilesResponse(listOf("GR1"), 1)
            coVerify(exactly = 1) { storage.deleteFiles(GR1_KEYS, SOURCE) }
        }

        "POST relocated/delete keeps the files when the token points at a region sharing the same storage" {
            stubToken("GR1", "alias-of-source")
            coEvery { storage.isSameStore("alias-of-source", SOURCE) } returns true

            deleteRelocated(DeleteRelocatedCaseFilesRequest(SOURCE, listOf("GR1"))) shouldBe
                DeleteRelocatedCaseFilesResponse(emptyList(), 0)

            coVerify(exactly = 1) { storage.deleteFiles(emptyList(), SOURCE) }
        }
    }

    private fun stubCase(accountUid: UUID) {
        coEvery { casesApiClient.getCase(any()) } answers {
            HttpResponse.ok(
                CaseResponse(
                    code = firstArg(),
                    doctorFirstName = null, doctorLastName = null,
                    patientFirstName = null, patientLastName = null,
                    externalId = null, description = null, caseName = null,
                    status = null, approvalStatus = null, caseType = null,
                    isLocked = null, lockedByUid = null, lockedAt = null,
                    isSyncing = true, syncStartedByUid = null, syncStartedAt = null,
                    accountUid = accountUid,
                    accountName = "Test Account",
                    createdAt = null, updatedAt = null,
                )
            )
        }
    }

    private fun stubToken(tokenId: String, region: String?) {
        coEvery { tokenApiClient.findByTokenId(tokenId) } returns HttpResponse.ok(
            TokenGrantedDataResponse(
                accountUid = ACCOUNT_UID.toString(),
                permissions = listOf("patient_case_read"),
                caseCode = CASE_CODE,
                userUid = null,
                filePaths = emptyList(),
                tokenId = tokenId,
                token = "pt-$tokenId",
                region = region,
            )
        )
    }

    private fun relocate(request: RelocateCaseFilesRequest): RelocateCaseFilesResponse =
        client.toBlocking().retrieve(
            HttpRequest.POST("/v1/viewer/cases/$CASE_CODE/files/relocate", request),
            RelocateCaseFilesResponse::class.java,
        )

    private fun deleteRelocated(request: DeleteRelocatedCaseFilesRequest): DeleteRelocatedCaseFilesResponse =
        client.toBlocking().retrieve(
            HttpRequest.POST("/v1/viewer/cases/$CASE_CODE/files/relocated/delete", request),
            DeleteRelocatedCaseFilesResponse::class.java,
        )

    private fun statusOf(call: () -> Unit): HttpStatus =
        shouldThrow<HttpClientResponseException> { call() }.status
}
