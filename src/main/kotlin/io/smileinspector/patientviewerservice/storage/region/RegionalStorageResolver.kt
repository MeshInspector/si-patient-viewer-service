package io.smileinspector.patientviewerservice.storage.region

import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import io.micronaut.context.annotation.Value
import io.smileinspector.patientviewerservice.exceptions.RegionCredentialsNotConfiguredException
import io.smileinspector.patientviewerservice.exceptions.RegionNotConfiguredException
import jakarta.inject.Singleton
import software.amazon.awssdk.services.s3.S3AsyncClient
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import java.time.Duration

@Singleton
open class RegionalStorageResolver(
    private val regionSettingsRepository: RegionSettingsRepository,
    private val s3ClientRegistry: S3ClientRegistry,
    @Value("\${aws.s3.bucket-name}") private val defaultBucket: String,
    @Value("\${aws.region:us-east-1}") private val defaultRegion: String,
    @Value("\${regional-storage.settings-cache.ttl-minutes:1440}") private val settingsCacheTtlMinutes: Long,
    @Value("\${regional-storage.settings-cache.max-size:10000}") private val settingsCacheMaxSize: Long,
) {
    private val settingsCache: Cache<String, RegionalStorageSettings> = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofMinutes(settingsCacheTtlMinutes))
        .maximumSize(settingsCacheMaxSize)
        .build()

    open suspend fun forRegion(region: String?): RegionalStorage {
        if (region.isNullOrBlank()) return getStorageForSettings(defaultSettings())
        val settings = settingsCache.getIfPresent(region)
            ?: resolveSettings(region).also { settingsCache.put(region, it) }
        return getStorageForSettings(settings)
    }

    private suspend fun resolveSettings(region: String): RegionalStorageSettings {
        val regionSettings = regionSettingsRepository.findRegionSettings(region)
            ?: throw RegionNotConfiguredException("no storage settings for region '$region'")
        if (regionSettings.isCustomEndpoint && (regionSettings.accessKey.isNullOrBlank() || regionSettings.secretKey.isNullOrBlank())) {
            throw RegionCredentialsNotConfiguredException("region '$region' has a custom endpoint but no credentials configured")
        }
        return regionSettings
    }

    private fun defaultSettings(): RegionalStorageSettings =
        RegionalStorageSettings(
            region = DEFAULT_REGION_KEY,
            bucket = defaultBucket,
            signingRegion = defaultRegion,
        )

    private fun getStorageForSettings(settings: RegionalStorageSettings): RegionalStorage {
        val clients = s3ClientRegistry.getClients(settings)
        return RegionalStorage(settings.bucket, clients.s3Client, clients.s3Presigner, settings.endpoint)
    }

    companion object {
        private const val DEFAULT_REGION_KEY = "__default__"
    }
}

class RegionalStorage(
    val bucket: String,
    val s3Client: S3AsyncClient,
    val s3Presigner: S3Presigner,
    val endpoint: String? = null,
) {
    fun sharesStoreWith(other: RegionalStorage): Boolean =
        bucket == other.bucket && endpoint.orEmpty() == other.endpoint.orEmpty()
}
