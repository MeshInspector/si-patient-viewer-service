package io.smileinspector.patientviewerservice.service

import io.github.oshai.kotlinlogging.KotlinLogging
import io.smileinspector.patientviewerservice.client.dto.CaseTagResponse
import io.smileinspector.patientviewerservice.client.dto.CreateCaseTokenRequest
import io.smileinspector.patientviewerservice.client.dto.FilePathsRequest
import io.smileinspector.patientviewerservice.client.dto.UploadCompleteResponse
import io.smileinspector.patientviewerservice.dto.PresignedUrlsDownloadResponse
import io.smileinspector.patientviewerservice.dto.PresignedUrlsUploadResponse
import io.smileinspector.patientviewerservice.dto.UploadCompleteRequest
import io.smileinspector.patientviewerservice.exceptions.ObjectNotFoundException
import jakarta.inject.Singleton

@Singleton
open class PatientViewerService(
    private val tokenService: TokenService,
    private val caseFileService: CaseFileService,
    private val userSecurityContext: UserSecurityContext,
    private val accessControlService: AccessControlService,
    private val casesService: CasesService,
) {
    private val logger = KotlinLogging.logger {}
    private fun makeRemotePath(caseCode: String, middlePathPart: String): (String) -> String = { filePath -> "$caseCode/$middlePathPart/$filePath" }

    open suspend fun createUpload(caseCode: String, dto: FilePathsRequest): PresignedUrlsUploadResponse {
        accessControlService.checkCaseRestriction(caseCode)
        accessControlService.checkFilePathsRestriction(dto.filePaths)
        val case = casesService.getCase(caseCode) ?: throw ObjectNotFoundException("Case not found: $caseCode")
        if (!accessControlService.canShareCase(case)) {
            throw IllegalAccessException("Illegal Access: insufficient permissions to share this case")
        }
        val region = case.tags.find { it.name == CaseTagResponse.REGION }?.value
        val tokenData = tokenService.createCaseToken(
            caseCode,
            CreateCaseTokenRequest(dto.filePaths, dto.revisionUid, dto.revisionName, region)
        )
        val uploadFileUrls = caseFileService.getUrlsToUploadFiles(dto.filePaths, region, makeRemotePath(caseCode, tokenData.tokenId))
        return PresignedUrlsUploadResponse(tokenId = tokenData.tokenId, caseFileUrls = uploadFileUrls)
    }

    open suspend fun completeUpload(caseCode: String, uploadComplete: UploadCompleteRequest): UploadCompleteResponse {
        accessControlService.checkCaseRestriction(caseCode)
        accessControlService.checkFilePathsRestriction(uploadComplete.filePaths)
        val case = casesService.getCase(caseCode) ?: throw ObjectNotFoundException("Case not found: $caseCode")
        if (!accessControlService.canShareCase(case)) {
            throw IllegalAccessException("Illegal Access: insufficient permissions to share this case")
        }
        val tokenData = tokenService.findByTokenId(uploadComplete.tokenId) ?: throw ObjectNotFoundException("Token not found: $uploadComplete.tokenId")
        if (tokenData.caseCode == null || tokenData.caseCode != caseCode) throw IllegalArgumentException("Illegal Access: Token ID does not match case code")
        if (!accessControlService.hasRootPermission() && tokenData.accountUid != userSecurityContext.getAccountUid().toString()) {
            throw IllegalAccessException("Illegal Access: token does not belong to the current account")
        }
        if (tokenData.filePaths != null && tokenData.filePaths.toSet() != uploadComplete.filePaths.toSet()) throw IllegalArgumentException("Illegal Access: File paths do not match")
        return UploadCompleteResponse(tokenData.token, findPatientViewerLink(caseCode, tokenData.token))
    }

    private suspend fun findPatientViewerLink(caseCode: String, publicToken: String): String? =
        try {
            casesService.getApplicationLinks(caseCode)?.let { "https://${it.patientViewerDomain}/?caseCode=$caseCode&ref=$publicToken" }
        } catch (e: Exception) {
            logger.error(e) { "Failed to build the patient viewer link of case $caseCode" }
            null
        }

    open suspend fun createDownloadUrl(caseCode: String): PresignedUrlsDownloadResponse {
        logger.info { "createDownloadUrl called: $caseCode" }
        accessControlService.checkCaseRestriction(caseCode)
        val tokenClaims = tokenService.fetchCaseTokenClaims(caseCode) ?: throw ObjectNotFoundException("Case not found: $caseCode")
        logger.info { "tokenClaims retrieved: tokenId=${tokenClaims.tokenId}, caseCode=${tokenClaims.caseCode}" }
        if (!accessControlService.hasRootPermission() && tokenClaims.accountUid != userSecurityContext.getAccountUid().toString()) {
            throw IllegalAccessException("Illegal Access: token does not belong to the current account")
        }
        if (tokenClaims.caseCode == null || tokenClaims.caseCode != caseCode) throw IllegalArgumentException("Illegal Access: Token ID does not match case code")
        val filePaths = tokenClaims.filePaths ?: throw IllegalArgumentException("File paths are required for download URL creation")
        accessControlService.checkFilePathsRestriction(filePaths)
        return PresignedUrlsDownloadResponse(caseFileService.getUrlsToDownloadFiles(
            filePaths,
            tokenClaims.region,
            makeRemotePath(caseCode, tokenClaims.tokenId)
        ))
    }
}