package io.smileinspector.patientviewerservice.controller

import io.kotest.core.spec.style.StringSpec
import io.kotest.core.test.TestCase
import io.kotest.core.test.TestResult
import io.kotest.matchers.shouldBe
import io.micronaut.context.env.Environment
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.security.authentication.Authentication
import io.micronaut.security.utils.SecurityService
import io.micronaut.test.extensions.kotest5.annotation.MicronautTest
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.smileinspector.patientviewerservice.auth.Permission
import io.smileinspector.patientviewerservice.client.dto.CaseResponse
import io.smileinspector.patientviewerservice.client.dto.CaseTokenResponse
import io.smileinspector.patientviewerservice.client.dto.RegionRestrictedAccountsResponse
import io.smileinspector.patientviewerservice.client.dto.TokenGrantedDataResponse
import io.smileinspector.patientviewerservice.dto.CaseFileUrl
import io.smileinspector.patientviewerservice.dto.RelocateCaseFilesRequest
import io.smileinspector.patientviewerservice.mock.MockCasesApiClientFactory
import io.smileinspector.patientviewerservice.mock.MockTokenApiClientFactory
import io.smileinspector.patientviewerservice.mock.MockUsersApiClientFactory
import io.smileinspector.patientviewerservice.mock.MockViewerFilesStorageFactory
import io.smileinspector.patientviewerservice.region.RegionRestrictedAccountsProvider
import java.util.Optional
import java.util.UUID

@MicronautTest(transactional = false, environments = [Environment.TEST])
class RegionRestrictedAccessTest(
    @param:Client("/") val client: HttpClient,
    private val securityService: SecurityService,
    private val regionRestrictedAccountsProvider: RegionRestrictedAccountsProvider,
) : StringSpec() {

    private val casesApiClient = MockCasesApiClientFactory.mock
    private val tokenApiClient = MockTokenApiClientFactory.mock
    private val usersApiClient = MockUsersApiClientFactory.mock
    private val viewerFilesStorage = MockViewerFilesStorageFactory.mock

    private val ownAccountUid = UUID.randomUUID()
    private val usAccountUid = UUID.randomUUID()
    private val otherAccountUid = UUID.randomUUID()
    private val filePaths = listOf("file1.stl")
    private val caseAccounts = mutableMapOf<String, UUID>()

    private val defaultAuthentication: Optional<Authentication> = securityService.authentication

    private fun authenticateAsRoot(regionRestricted: Boolean) {
        val auth = mockk<Authentication> {
            every { name } returns "root"
            every { attributes } returns mapOf(
                "userUid" to UUID.randomUUID(),
                "accountUid" to ownAccountUid,
                "accountName" to "Staff",
                "regionRestrictedAccess" to regionRestricted,
            )
            every { roles } returns setOf(Permission.ROOT_ADMIN, Permission.CASES_READ)
        }
        every { securityService.authentication } returns Optional.of(auth)
    }

    private fun case(code: String, accountUid: UUID) = CaseResponse(
        code = code,
        doctorFirstName = null, doctorLastName = null,
        patientFirstName = null, patientLastName = null,
        externalId = null, description = null, caseName = null,
        status = null, approvalStatus = null, caseType = null,
        isLocked = null, lockedByUid = null, lockedAt = null,
        isSyncing = null, syncStartedByUid = null, syncStartedAt = null,
        accountUid = accountUid,
        accountName = "Account",
        createdAt = null, updatedAt = null,
    )

    private fun token(code: String, accountUid: UUID) = TokenGrantedDataResponse(
        accountUid = accountUid.toString(),
        permissions = listOf("cms_cases_read", "patient_case_read"),
        caseCode = code,
        userUid = UUID.randomUUID().toString(),
        filePaths = filePaths,
        tokenId = "GR-1",
        token = "pt-1",
    )

    private fun statusOf(request: HttpRequest<*>): HttpStatus =
        try {
            client.toBlocking().exchange(request, String::class.java).status
        } catch (e: HttpClientResponseException) {
            e.status
        }

    private fun uploadUrls(code: String) =
        statusOf(HttpRequest.POST("/v1/viewer/cases/$code/files/upload-urls", mapOf("filePaths" to filePaths)))

    override suspend fun beforeTest(testCase: TestCase) {
        clearMocks(casesApiClient, tokenApiClient, usersApiClient, viewerFilesStorage)
        regionRestrictedAccountsProvider.invalidateAll()
        authenticateAsRoot(regionRestricted = true)
        caseAccounts.clear()
        caseAccounts["US-1"] = usAccountUid
        caseAccounts["OTHER-1"] = otherAccountUid
        caseAccounts["OWN-1"] = ownAccountUid
        coEvery { usersApiClient.getRegionRestrictedAccounts() } returns
            RegionRestrictedAccountsResponse(listOf(usAccountUid, ownAccountUid))
        coEvery { casesApiClient.getCase(any()) } answers {
            val code = firstArg<String>()
            HttpResponse.ok(case(code, caseAccounts.getValue(code)))
        }
        coEvery { tokenApiClient.createCaseToken(any(), any()) } returns HttpResponse.ok(CaseTokenResponse("pt-1", "GR-1"))
        coEvery { tokenApiClient.findByTokenId(any()) } answers { HttpResponse.ok(token("US-1", usAccountUid)) }
        coEvery { tokenApiClient.fetchCaseTokenClaims(any()) } answers {
            val code = firstArg<String>()
            HttpResponse.ok(token(code, caseAccounts.getValue(code)))
        }
        coEvery { viewerFilesStorage.makeUploadUrl(any(), any()) } answers {
            CaseFileUrl(firstArg(), "https://s3.example.com/upload", 900)
        }
        coEvery { viewerFilesStorage.makeDownloadUrl(any(), any()) } answers {
            CaseFileUrl(firstArg(), "https://s3.example.com/download", 900)
        }
    }

    override suspend fun afterTest(testCase: TestCase, result: TestResult) {
        every { securityService.authentication } returns defaultAuthentication
    }

    init {
        "restricted root cannot share a case of a US account" {
            uploadUrls("US-1") shouldBe HttpStatus.FORBIDDEN
            coVerify(exactly = 0) { tokenApiClient.createCaseToken(any(), any()) }
        }

        "restricted root shares a case of a non-US account" {
            uploadUrls("OTHER-1") shouldBe HttpStatus.CREATED
        }

        "restricted root shares a case of its own US account" {
            uploadUrls("OWN-1") shouldBe HttpStatus.CREATED
        }

        "restricted root cannot complete an upload of a US case" {
            statusOf(
                HttpRequest.POST(
                    "/v1/viewer/cases/US-1/files/upload-complete",
                    mapOf("tokenId" to "GR-1", "filePaths" to filePaths),
                )
            ) shouldBe HttpStatus.FORBIDDEN
        }

        "restricted root cannot get download urls of a US case" {
            statusOf(HttpRequest.GET<Any>("/v1/viewer/cases/US-1/files/download-url")) shouldBe HttpStatus.FORBIDDEN
            coVerify(exactly = 0) { viewerFilesStorage.makeDownloadUrl(any(), any()) }
        }

        "restricted root gets download urls of a non-US case" {
            statusOf(HttpRequest.GET<Any>("/v1/viewer/cases/OTHER-1/files/download-url")) shouldBe HttpStatus.OK
        }

        "restricted root cannot relocate the files of a US case" {
            statusOf(
                HttpRequest.POST("/v1/viewer/cases/US-1/files/relocate", RelocateCaseFilesRequest("us-east-1", "selectel"))
            ) shouldBe HttpStatus.FORBIDDEN
        }

        "restricted root is denied when UMS cannot list restricted accounts" {
            coEvery { usersApiClient.getRegionRestrictedAccounts() } throws RuntimeException("UMS down")
            uploadUrls("OTHER-1") shouldBe HttpStatus.FORBIDDEN
        }

        "restricted root is denied when UMS returns no account list" {
            coEvery { usersApiClient.getRegionRestrictedAccounts() } returns RegionRestrictedAccountsResponse(null)
            uploadUrls("OTHER-1") shouldBe HttpStatus.FORBIDDEN
        }

        "unrestricted root shares a case of a US account" {
            authenticateAsRoot(regionRestricted = false)
            uploadUrls("US-1") shouldBe HttpStatus.CREATED
        }
    }
}
