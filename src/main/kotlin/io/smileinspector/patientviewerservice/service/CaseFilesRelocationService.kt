package io.smileinspector.patientviewerservice.service

import io.github.oshai.kotlinlogging.KotlinLogging
import io.smileinspector.patientviewerservice.client.dto.Case
import io.smileinspector.patientviewerservice.client.dto.MoveCaseTokensToRegionRequest
import io.smileinspector.patientviewerservice.dto.DeleteRelocatedCaseFilesRequest
import io.smileinspector.patientviewerservice.dto.DeleteRelocatedCaseFilesResponse
import io.smileinspector.patientviewerservice.dto.RelocateCaseFilesRequest
import io.smileinspector.patientviewerservice.dto.RelocateCaseFilesResponse
import io.smileinspector.patientviewerservice.exceptions.ObjectNotFoundException
import jakarta.inject.Singleton

@Singleton
open class CaseFilesRelocationService(
    private val storage: ViewerFilesStorage,
    private val tokenService: TokenService,
    private val casesService: CasesService,
    private val accountRegionsService: AccountRegionsService,
    private val accessControlService: AccessControlService,
) {
    private val logger = KotlinLogging.logger {}

    open suspend fun relocate(caseCode: String, request: RelocateCaseFilesRequest): RelocateCaseFilesResponse {
        val case = findRelocatableCase(caseCode)
        require(request.targetRegion.isNotBlank()) { "Target region is required" }
        require(request.sourceRegion != request.targetRegion) { "Files of case $caseCode are already in region '${request.targetRegion}'" }
        accountRegionsService.checkRegionEnabled(case.accountUid, request.targetRegion)

        val keysByTokenId = keysByTokenId(caseCode, request.sourceRegion)
        if (keysByTokenId.isEmpty()) return RelocateCaseFilesResponse(emptyList(), 0)
        val keys = keysByTokenId.values.flatten()

        if (!storage.isSameStore(request.sourceRegion, request.targetRegion)) {
            keys.forEach { storage.copyFile(it, request.sourceRegion, request.targetRegion) }
        }
        val tokenIds = keysByTokenId.keys.toList()
        tokenService.moveCaseTokensToRegion(caseCode, MoveCaseTokensToRegionRequest(request.targetRegion, tokenIds))
        logger.info { "Relocated ${keys.size} files of ${tokenIds.size} shares of case $caseCode from ${request.sourceRegion} to ${request.targetRegion}" }
        return RelocateCaseFilesResponse(tokenIds, keys.size)
    }

    open suspend fun deleteRelocated(caseCode: String, request: DeleteRelocatedCaseFilesRequest): DeleteRelocatedCaseFilesResponse {
        findRelocatableCase(caseCode)
        val requestedTokenIds = request.tokenIds.toSet()
        val keysByTokenId = keysByTokenId(caseCode, request.region).filterKeys { it in requestedTokenIds }
        val movedAway = keysByTokenId.filterKeys { isServedFromAnotherStore(caseCode, it, request.region) }
        val keys = movedAway.values.flatten()
        storage.deleteFiles(keys, request.region)
        logger.info { "Deleted ${keys.size} relocated files of ${movedAway.size} shares of case $caseCode in ${request.region}" }
        return DeleteRelocatedCaseFilesResponse(movedAway.keys.toList(), keys.size)
    }

    private suspend fun isServedFromAnotherStore(caseCode: String, tokenId: String, region: String?): Boolean {
        val token = tokenService.findByTokenId(tokenId) ?: return false
        return token.caseCode == caseCode && token.region != region && !storage.isSameStore(token.region, region)
    }

    private suspend fun findRelocatableCase(caseCode: String): Case {
        accessControlService.checkCaseRestriction(caseCode)
        val case = casesService.getCase(caseCode) ?: throw ObjectNotFoundException("Case not found: $caseCode")
        if (!accessControlService.canRelocateCaseFiles(case)) {
            throw IllegalAccessException("Insufficient permissions to relocate files of case $caseCode")
        }
        return case
    }

    private suspend fun keysByTokenId(caseCode: String, region: String?): Map<String, List<String>> =
        storage.listKeys("$caseCode/", region)
            .mapNotNull { key -> tokenIdOf(caseCode, key)?.let { it to key } }
            .groupBy({ it.first }, { it.second })

    private fun tokenIdOf(caseCode: String, key: String): String? =
        key.removePrefix("$caseCode/").split('/', limit = 2)
            .takeIf { it.size == 2 && it[0].isNotEmpty() && it[1].isNotEmpty() }
            ?.first()
}
