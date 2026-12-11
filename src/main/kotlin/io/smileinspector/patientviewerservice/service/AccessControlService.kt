package io.smileinspector.patientviewerservice.service

import io.smileinspector.patientviewerservice.auth.Permission
import io.smileinspector.patientviewerservice.client.dto.Case
import jakarta.inject.Singleton

@Singleton
open class AccessControlService(private val userSecurityContext: UserSecurityContext) {

    open fun canShareCase(case: Case): Boolean {
        val hasRootPermission = userSecurityContext.hasRootPermission()
        val isSameAccount = case.accountUid == userSecurityContext.getAccountUid()
        return hasRootPermission || (isSameAccount && userSecurityContext.hasPermission(Permission.CASES_WRITE))
    }

    open fun canRelocateCaseFiles(case: Case): Boolean =
        userSecurityContext.hasRootPermission() ||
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
