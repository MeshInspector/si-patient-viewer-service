package io.smileinspector.patientviewerservice.service

import io.github.oshai.kotlinlogging.KotlinLogging
import io.smileinspector.patientviewerservice.auth.Permission
import io.smileinspector.patientviewerservice.client.dto.Case
import io.smileinspector.patientviewerservice.region.RegionRestrictedAccountsProvider
import jakarta.inject.Singleton
import kotlinx.coroutines.CancellationException
import java.util.UUID

private val logger = KotlinLogging.logger {}

@Singleton
open class AccessControlService(
    private val userSecurityContext: UserSecurityContext,
    private val regionRestrictedAccountsProvider: RegionRestrictedAccountsProvider,
) {

    open suspend fun canAccessAccountRegion(accountUid: UUID): Boolean {
        if (!userSecurityContext.isRegionRestricted()) return true
        if (accountUid == userSecurityContext.getAccountUid()) return true
        val restrictedAccountUids = try {
            regionRestrictedAccountsProvider.get()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.warn(e) { "Region restricted accounts are unavailable, denying access" }
            throw IllegalAccessException("Account regions cannot be verified")
        }
        return accountUid !in restrictedAccountUids
    }

    open suspend fun canAccessAccount(accountUid: String): Boolean {
        if (accountUid == userSecurityContext.getAccountUid().toString()) return true
        val parsedAccountUid = runCatching { UUID.fromString(accountUid) }.getOrNull() ?: return false
        return hasRootAccessTo(parsedAccountUid)
    }

    private suspend fun hasRootAccessTo(accountUid: UUID): Boolean =
        userSecurityContext.hasRootPermission() && canAccessAccountRegion(accountUid)

    open suspend fun canShareCase(case: Case): Boolean {
        val hasRootPermission = hasRootAccessTo(case.accountUid)
        val isSameAccount = case.accountUid == userSecurityContext.getAccountUid()
        return hasRootPermission || (isSameAccount && userSecurityContext.hasPermission(Permission.CASES_WRITE))
    }

    open suspend fun canRelocateCaseFiles(case: Case): Boolean =
        hasRootAccessTo(case.accountUid) ||
            (case.accountUid == userSecurityContext.getAccountUid() && userSecurityContext.hasAccountAdminPermission())

    open fun hasRootPermission(): Boolean = userSecurityContext.hasRootPermission()

    open fun checkCaseRestriction(caseCode: String) {
        val restrictedCaseCode = userSecurityContext.getRestrictedCaseCode() ?: return
        if (restrictedCaseCode != caseCode) {
            throw IllegalAccessException("Token is restricted to case $restrictedCaseCode and cannot access case $caseCode")
        }
    }

    open fun checkFilePathsRestriction(filePaths: Collection<String>) {
        val restrictedFilePaths = userSecurityContext.getRestrictedFilePaths() ?: return
        val notAllowed = filePaths.filterNot { it in restrictedFilePaths }
        if (notAllowed.isNotEmpty()) {
            throw IllegalAccessException("Token does not grant access to files: $notAllowed")
        }
    }
}
