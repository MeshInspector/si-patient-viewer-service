package io.smileinspector.patientviewerservice.storage.region

import io.micronaut.context.annotation.Value
import io.smileinspector.patientviewerservice.exceptions.RegionNotConfiguredException
import jakarta.inject.Singleton
import kotlinx.coroutines.future.await
import org.slf4j.LoggerFactory
import software.amazon.awssdk.services.dynamodb.DynamoDbAsyncClient
import software.amazon.awssdk.services.dynamodb.model.AttributeValue
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest

private const val HEALTH_CHECK_KEY = "health-check"

@Singleton
open class RegionSettingsRepository(
    private val dynamoDbAsyncClient: DynamoDbAsyncClient,
    @Value("\${regional-storage.region-settings-table:viewer-region-settings}")
    private val regionSettingsTable: String,
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    open suspend fun ping() {
        val request = GetItemRequest.builder()
            .tableName(regionSettingsTable)
            .key(mapOf("region" to AttributeValue.builder().s(HEALTH_CHECK_KEY).build()))
            .build()
        dynamoDbAsyncClient.getItem(request).await()
    }

    open suspend fun findRegionSettings(region: String): RegionalStorageSettings? {
        val request = GetItemRequest.builder()
            .tableName(regionSettingsTable)
            .key(mapOf("region" to AttributeValue.builder().s(region).build()))
            .build()

        val item = dynamoDbAsyncClient.getItem(request).await().item()
        if (item.isNullOrEmpty()) {
            logger.warn("No settings for region={}", region)
            return null
        }

        val bucket = item["bucket"]?.s()
            ?: throw RegionNotConfiguredException("region '$region' has no bucket configured")

        return RegionalStorageSettings(
            region = region,
            bucket = bucket,
            endpoint = item["endpoint"]?.s(),
            pathStyleAccess = item["pathStyleAccess"]?.bool() ?: false,
            signingRegion = item["signingRegion"]?.s() ?: "us-east-1",
            accessKey = item["accessKey"]?.s(),
            secretKey = item["secretKey"]?.s(),
        )
    }
}
