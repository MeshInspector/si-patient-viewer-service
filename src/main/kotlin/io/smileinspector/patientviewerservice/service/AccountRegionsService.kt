package io.smileinspector.patientviewerservice.service

import io.smileinspector.patientviewerservice.client.AccountRegionsApiClient
import jakarta.inject.Singleton
import java.util.UUID

@Singleton
open class AccountRegionsService(private val accountRegionsApiClient: AccountRegionsApiClient) {

    open suspend fun checkRegionEnabled(accountUid: UUID, region: String) {
        val accountRegions = accountRegionsApiClient.getAccountRegions(accountUid).getBodyOrThrow()
            ?: throw IllegalArgumentException("Regions of account $accountUid are not found")
        val enabled = region == accountRegions.defaultRegion ||
            accountRegions.regions.any { it.region == region && (it.isEnabled || it.isDefault) }
        require(enabled) { "Region '$region' is not available for account $accountUid" }
    }
}
