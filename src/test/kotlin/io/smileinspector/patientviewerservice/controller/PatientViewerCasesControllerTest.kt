package io.smileinspector.patientviewerservice.controller

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.core.test.TestCase
import io.kotest.core.test.TestResult
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldHaveSize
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
import io.mockk.slot
import io.smileinspector.patientviewerservice.client.dto.CaseApplicationLinksResponse
import io.smileinspector.patientviewerservice.client.dto.CaseResponse
import io.smileinspector.patientviewerservice.client.dto.CaseTagResponse
import io.smileinspector.patientviewerservice.client.dto.CaseTokenResponse
import io.smileinspector.patientviewerservice.client.dto.CreateCaseTokenRequest
import io.smileinspector.patientviewerservice.client.dto.TokenGrantedDataResponse
import io.smileinspector.patientviewerservice.client.dto.UploadCompleteResponse
import io.smileinspector.patientviewerservice.dto.CaseFileUrl
import io.smileinspector.patientviewerservice.dto.PresignedUrlsDownloadResponse
import io.smileinspector.patientviewerservice.dto.PresignedUrlsUploadResponse
import io.smileinspector.patientviewerservice.mock.MockCasesApiClientFactory
import io.smileinspector.patientviewerservice.mock.MockTokenApiClientFactory
import io.smileinspector.patientviewerservice.auth.Permission
import io.smileinspector.patientviewerservice.mock.MockViewerFilesStorageFactory
import io.smileinspector.patientviewerservice.service.RESTRICTED_CASE_CODE_ATTR
import io.smileinspector.patientviewerservice.service.RESTRICTED_FILE_PATHS_ATTR
import java.util.Optional
import java.util.UUID

@MicronautTest(transactional = false, environments = [Environment.TEST])
class PatientViewerCasesControllerTest(
    @param:Client("/") val client: HttpClient,
    private val securityService: SecurityService,
) : StringSpec() {

    private val casesApiClient = MockCasesApiClientFactory.mock
    private val tokenApiClient = MockTokenApiClientFactory.mock
    private val viewerFilesStorage = MockViewerFilesStorageFactory.mock

    companion object {
        const val ACCOUNT_UID = "00000000-0000-0000-0000-000000000002"
        const val USER_UID = "00000000-0000-0000-0000-000000000001"
        const val CASE_CODE = "CASE-001"
        const val TOKEN_ID = "GR-TEST-001"
        const val TOKEN = "pt-TESTTOKEN"
        val FILE_PATHS = listOf("file1.stl", "file2.stl")
    }

    private val defaultAuthentication: Optional<Authentication> = securityService.authentication

    private fun authenticateWithRestrictions(restrictions: Map<String, Any>) {
        val auth = mockk<Authentication> {
            every { name } returns "restricted-token"
            every { attributes } returns mapOf(
                "userUid" to UUID.fromString(USER_UID),
                "accountUid" to UUID.fromString(ACCOUNT_UID),
                "accountName" to "Test Account",
            ) + restrictions
            every { roles } returns setOf(Permission.CASES_WRITE, Permission.CASES_READ, Permission.PATIENT_CASE_READ)
        }
        every { securityService.authentication } returns Optional.of(auth)
    }

    private fun statusOf(request: HttpRequest<*>): HttpStatus =
        try {
            client.toBlocking().exchange(request, String::class.java).status
        } catch (e: HttpClientResponseException) {
            e.status
        }

    override suspend fun afterTest(testCase: TestCase, result: TestResult) {
        every { securityService.authentication } returns defaultAuthentication
    }

    override suspend fun beforeTest(testCase: TestCase) {
        clearMocks(casesApiClient, tokenApiClient, viewerFilesStorage)

        coEvery { casesApiClient.getCase(any()) } answers {
            val code = firstArg<String>()
            HttpResponse.ok(
                CaseResponse(
                    code = code,
                    doctorFirstName = null, doctorLastName = null,
                    patientFirstName = null, patientLastName = null,
                    externalId = null, description = null, caseName = null,
                    status = null, approvalStatus = null, caseType = null,
                    isLocked = null, lockedByUid = null, lockedAt = null,
                    isSyncing = null, syncStartedByUid = null, syncStartedAt = null,
                    accountUid = UUID.fromString(ACCOUNT_UID),
                    accountName = "Test Account",
                    createdAt = null, updatedAt = null,
                )
            )
        }

        coEvery { casesApiClient.getApplicationLinks(any()) } returns
            HttpResponse.ok(CaseApplicationLinksResponse("patient.clinic.example.com"))

        coEvery { tokenApiClient.createCaseToken(any(), any()) } returns
            HttpResponse.ok(CaseTokenResponse(TOKEN, TOKEN_ID))

        coEvery { tokenApiClient.findByTokenId(any()) } answers {
            val id = firstArg<String>()
            HttpResponse.ok(
                TokenGrantedDataResponse(
                    accountUid = ACCOUNT_UID,
                    permissions = listOf("cms_cases_write"),
                    caseCode = CASE_CODE,
                    userUid = USER_UID,
                    filePaths = FILE_PATHS,
                    tokenId = id,
                    token = TOKEN,
                )
            )
        }

        coEvery { tokenApiClient.fetchCaseTokenClaims(any()) } answers {
            val code = firstArg<String>()
            HttpResponse.ok(
                TokenGrantedDataResponse(
                    accountUid = ACCOUNT_UID,
                    permissions = listOf("cms_cases_read", "patient_case_read"),
                    caseCode = code,
                    userUid = USER_UID,
                    filePaths = FILE_PATHS,
                    tokenId = TOKEN_ID,
                    token = TOKEN,
                )
            )
        }

        coEvery { viewerFilesStorage.makeUploadUrl(any(), any()) } answers {
            val key = firstArg<String>()
            CaseFileUrl(key, "https://s3.example.com/upload/$key", 900)
        }

        coEvery { viewerFilesStorage.makeDownloadUrl(any(), any()) } answers {
            val key = firstArg<String>()
            CaseFileUrl(key, "https://s3.example.com/download/$key", 900)
        }
    }

    init {
        "POST upload-urls returns 201 with tokenId and presigned upload URLs" {
            val response = client.toBlocking().exchange(
                HttpRequest.POST(
                    "/v1/viewer/cases/$CASE_CODE/files/upload-urls",
                    mapOf("filePaths" to FILE_PATHS)
                ),
                PresignedUrlsUploadResponse::class.java
            )

            response.status() shouldBe HttpStatus.CREATED
            response.body()!!.tokenId shouldBe TOKEN_ID
            response.body()!!.caseFileUrls shouldHaveSize 2
            response.body()!!.caseFileUrls.map { it.filePath } shouldContainAll FILE_PATHS
        }

        "POST upload-urls forwards revision data to the token service" {
            val tokenRequest = slot<CreateCaseTokenRequest>()

            client.toBlocking().exchange(
                HttpRequest.POST(
                    "/v1/viewer/cases/$CASE_CODE/files/upload-urls",
                    mapOf("filePaths" to FILE_PATHS, "revisionUid" to "REV-1", "revisionName" to "Revision 1")
                ),
                PresignedUrlsUploadResponse::class.java
            )

            coVerify { tokenApiClient.createCaseToken(CASE_CODE, capture(tokenRequest)) }
            tokenRequest.captured.filePaths shouldBe FILE_PATHS
            tokenRequest.captured.revisionUid shouldBe "REV-1"
            tokenRequest.captured.revisionName shouldBe "Revision 1"
        }

        "POST upload-urls uses the case region tag for the token and upload URLs" {
            coEvery { casesApiClient.getCase(any()) } answers {
                HttpResponse.ok(
                    CaseResponse(
                        code = firstArg(),
                        doctorFirstName = null, doctorLastName = null,
                        patientFirstName = null, patientLastName = null,
                        externalId = null, description = null, caseName = null,
                        status = null, approvalStatus = null, caseType = null,
                        isLocked = null, lockedByUid = null, lockedAt = null,
                        isSyncing = null, syncStartedByUid = null, syncStartedAt = null,
                        accountUid = UUID.fromString(ACCOUNT_UID),
                        accountName = "Test Account",
                        createdAt = null, updatedAt = null,
                        tags = listOf(CaseTagResponse("other", "x"), CaseTagResponse("region", "eu-central-1")),
                    )
                )
            }
            val tokenRequest = slot<CreateCaseTokenRequest>()

            client.toBlocking().exchange(
                HttpRequest.POST(
                    "/v1/viewer/cases/$CASE_CODE/files/upload-urls",
                    mapOf("filePaths" to FILE_PATHS)
                ),
                PresignedUrlsUploadResponse::class.java
            )

            coVerify { tokenApiClient.createCaseToken(CASE_CODE, capture(tokenRequest)) }
            tokenRequest.captured.region shouldBe "eu-central-1"
            coVerify(exactly = 2) { viewerFilesStorage.makeUploadUrl(any(), "eu-central-1") }
        }

        "POST upload-urls without region tag passes null region" {
            val tokenRequest = slot<CreateCaseTokenRequest>()

            client.toBlocking().exchange(
                HttpRequest.POST(
                    "/v1/viewer/cases/$CASE_CODE/files/upload-urls",
                    mapOf("filePaths" to FILE_PATHS)
                ),
                PresignedUrlsUploadResponse::class.java
            )

            coVerify { tokenApiClient.createCaseToken(CASE_CODE, capture(tokenRequest)) }
            tokenRequest.captured.region shouldBe null
            coVerify(exactly = 2) { viewerFilesStorage.makeUploadUrl(any(), null) }
        }

        "POST upload-urls returns 404 when case not found" {
            coEvery { casesApiClient.getCase(any()) } returns HttpResponse.notFound()

            val ex = shouldThrow<HttpClientResponseException> {
                client.toBlocking().exchange(
                    HttpRequest.POST(
                        "/v1/viewer/cases/CASE-NOTFOUND/files/upload-urls",
                        mapOf("filePaths" to FILE_PATHS)
                    ),
                    String::class.java
                )
            }
            ex.status shouldBe HttpStatus.NOT_FOUND
        }

        "POST upload-urls returns 403 when case belongs to a different account" {
            coEvery { casesApiClient.getCase(any()) } answers {
                val code = firstArg<String>()
                HttpResponse.ok(
                    CaseResponse(
                        code = code,
                        doctorFirstName = null, doctorLastName = null,
                        patientFirstName = null, patientLastName = null,
                        externalId = null, description = null, caseName = null,
                        status = null, approvalStatus = null, caseType = null,
                        isLocked = null, lockedByUid = null, lockedAt = null,
                        isSyncing = null, syncStartedByUid = null, syncStartedAt = null,
                        accountUid = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff"),
                        accountName = "Other Account",
                        createdAt = null, updatedAt = null,
                    )
                )
            }

            val ex = shouldThrow<HttpClientResponseException> {
                client.toBlocking().exchange(
                    HttpRequest.POST(
                        "/v1/viewer/cases/$CASE_CODE/files/upload-urls",
                        mapOf("filePaths" to FILE_PATHS)
                    ),
                    String::class.java
                )
            }
            ex.status shouldBe HttpStatus.FORBIDDEN
        }

        "POST upload-complete returns 200 with public token" {
            val response = client.toBlocking().exchange(
                HttpRequest.POST(
                    "/v1/viewer/cases/$CASE_CODE/files/upload-complete",
                    mapOf("tokenId" to TOKEN_ID, "filePaths" to FILE_PATHS)
                ),
                UploadCompleteResponse::class.java
            )

            response.status() shouldBe HttpStatus.OK
            response.body()!!.publicToken shouldBe TOKEN
            response.body()!!.patientViewerLink shouldBe "https://patient.clinic.example.com/?caseCode=$CASE_CODE&ref=$TOKEN"
        }

        "POST upload-complete returns no patient viewer link when the application links are unavailable" {
            coEvery { casesApiClient.getApplicationLinks(any()) } returns HttpResponse.status(HttpStatus.FORBIDDEN)

            val response = client.toBlocking().exchange(
                HttpRequest.POST(
                    "/v1/viewer/cases/$CASE_CODE/files/upload-complete",
                    mapOf("tokenId" to TOKEN_ID, "filePaths" to FILE_PATHS)
                ),
                UploadCompleteResponse::class.java
            )

            response.status() shouldBe HttpStatus.OK
            response.body()!!.publicToken shouldBe TOKEN
            response.body()!!.patientViewerLink shouldBe null
        }

        "POST upload-complete returns 404 when token not found" {
            coEvery { tokenApiClient.findByTokenId(any()) } returns HttpResponse.notFound()

            val ex = shouldThrow<HttpClientResponseException> {
                client.toBlocking().exchange(
                    HttpRequest.POST(
                        "/v1/viewer/cases/$CASE_CODE/files/upload-complete",
                        mapOf("tokenId" to "GR-NOTFOUND", "filePaths" to FILE_PATHS)
                    ),
                    String::class.java
                )
            }
            ex.status shouldBe HttpStatus.NOT_FOUND
        }

        "POST upload-complete returns 400 when file paths do not match token" {
            val ex = shouldThrow<HttpClientResponseException> {
                client.toBlocking().exchange(
                    HttpRequest.POST(
                        "/v1/viewer/cases/$CASE_CODE/files/upload-complete",
                        mapOf("tokenId" to TOKEN_ID, "filePaths" to listOf("wrong-file.stl"))
                    ),
                    String::class.java
                )
            }
            ex.status shouldBe HttpStatus.BAD_REQUEST
        }

        "GET download-url returns 200 with presigned download URLs" {
            val response = client.toBlocking().exchange(
                HttpRequest.GET<Any>("/v1/viewer/cases/$CASE_CODE/files/download-url"),
                PresignedUrlsDownloadResponse::class.java
            )

            response.status() shouldBe HttpStatus.OK
            response.body()!!.caseFileUrls shouldHaveSize 2
            response.body()!!.caseFileUrls.map { it.filePath } shouldContainAll FILE_PATHS
        }

        "GET download-url uses the region from token claims" {
            coEvery { tokenApiClient.fetchCaseTokenClaims(any()) } answers {
                HttpResponse.ok(
                    TokenGrantedDataResponse(
                        accountUid = ACCOUNT_UID,
                        permissions = listOf("patient_case_read"),
                        caseCode = firstArg(),
                        userUid = USER_UID,
                        filePaths = FILE_PATHS,
                        tokenId = TOKEN_ID,
                        token = TOKEN,
                        region = "eu-central-1",
                    )
                )
            }

            client.toBlocking().exchange(
                HttpRequest.GET<Any>("/v1/viewer/cases/$CASE_CODE/files/download-url"),
                PresignedUrlsDownloadResponse::class.java
            )

            coVerify(exactly = 2) { viewerFilesStorage.makeDownloadUrl(any(), "eu-central-1") }
        }

        "GET download-url returns 404 when token claims not found" {
            coEvery { tokenApiClient.fetchCaseTokenClaims(any()) } returns HttpResponse.notFound()

            val ex = shouldThrow<HttpClientResponseException> {
                client.toBlocking().exchange(
                    HttpRequest.GET<Any>("/v1/viewer/cases/CASE-NOTFOUND/files/download-url"),
                    String::class.java
                )
            }
            ex.status shouldBe HttpStatus.NOT_FOUND
        }

        "GET download-url returns 403 when token belongs to a different account" {
            coEvery { tokenApiClient.fetchCaseTokenClaims(any()) } answers {
                val code = firstArg<String>()
                HttpResponse.ok(
                    TokenGrantedDataResponse(
                        accountUid = "ffffffff-ffff-ffff-ffff-ffffffffffff",
                        permissions = listOf("patient_case_read"),
                        caseCode = code,
                        userUid = USER_UID,
                        filePaths = FILE_PATHS,
                        tokenId = TOKEN_ID,
                        token = TOKEN,
                    )
                )
            }

            val ex = shouldThrow<HttpClientResponseException> {
                client.toBlocking().exchange(
                    HttpRequest.GET<Any>("/v1/viewer/cases/$CASE_CODE/files/download-url"),
                    String::class.java
                )
            }
            ex.status shouldBe HttpStatus.FORBIDDEN
        }
    
        "token restricted to a case rejects every endpoint for another case" {
            authenticateWithRestrictions(mapOf(RESTRICTED_CASE_CODE_ATTR to "CASE-OTHER"))

            statusOf(
                HttpRequest.POST("/v1/viewer/cases/$CASE_CODE/files/upload-urls", mapOf("filePaths" to FILE_PATHS))
            ) shouldBe HttpStatus.FORBIDDEN
            statusOf(
                HttpRequest.POST("/v1/viewer/cases/$CASE_CODE/files/upload-complete", mapOf("tokenId" to TOKEN_ID, "filePaths" to FILE_PATHS))
            ) shouldBe HttpStatus.FORBIDDEN
            statusOf(HttpRequest.GET<Any>("/v1/viewer/cases/$CASE_CODE/files/download-url")) shouldBe HttpStatus.FORBIDDEN
        }

        "token restricted to a case and its files allows only those files" {
            authenticateWithRestrictions(
                mapOf(RESTRICTED_CASE_CODE_ATTR to CASE_CODE, RESTRICTED_FILE_PATHS_ATTR to FILE_PATHS)
            )

            statusOf(
                HttpRequest.POST("/v1/viewer/cases/$CASE_CODE/files/upload-urls", mapOf("filePaths" to FILE_PATHS))
            ) shouldBe HttpStatus.CREATED
            statusOf(
                HttpRequest.POST("/v1/viewer/cases/$CASE_CODE/files/upload-urls", mapOf("filePaths" to listOf("other.stl")))
            ) shouldBe HttpStatus.FORBIDDEN
            statusOf(HttpRequest.GET<Any>("/v1/viewer/cases/$CASE_CODE/files/download-url")) shouldBe HttpStatus.OK
        }

        "token restricted to files rejects download of files outside the restriction" {
            authenticateWithRestrictions(
                mapOf(RESTRICTED_CASE_CODE_ATTR to CASE_CODE, RESTRICTED_FILE_PATHS_ATTR to listOf("file1.stl"))
            )

            statusOf(HttpRequest.GET<Any>("/v1/viewer/cases/$CASE_CODE/files/download-url")) shouldBe HttpStatus.FORBIDDEN
        }
    }
}
