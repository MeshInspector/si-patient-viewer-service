package io.smileinspector.patientviewerservice.config

import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Value
import jakarta.inject.Singleton
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.presigner.S3Presigner

@Factory
class S3Config(
    @Value("\${aws.region:us-east-1}") private val region: String
) {
    @Singleton
    fun s3Presigner(): S3Presigner = S3Presigner.builder()
        .region(Region.of(region))
        .build()
}