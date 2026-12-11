package io.smileinspector.patientviewerservice.service

import io.smileinspector.patientviewerservice.dto.CaseFileUrl
import io.micronaut.context.annotation.Value
import io.smileinspector.patientviewerservice.storage.region.AccountMirrors
import io.smileinspector.patientviewerservice.storage.region.RegionalStorageResolver
import jakarta.inject.Singleton
import kotlinx.coroutines.future.await
import software.amazon.awssdk.core.async.AsyncRequestBody
import software.amazon.awssdk.core.async.AsyncResponseTransformer
import software.amazon.awssdk.services.s3.model.CopyObjectRequest
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request
import software.amazon.awssdk.services.s3.model.ObjectIdentifier
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest
import java.time.Duration

private const val MAX_S3_CHUNK_OPERATIONS = 1000

@Singleton
open class ViewerFilesStorage(
    private val regionalStorageResolver: RegionalStorageResolver,
    private val accountMirrors: AccountMirrors,
    @Value("\${aws.region:us-east-1}") private val defaultRegion: String,
) {
    open suspend fun ping() {
        val storage = regionalStorageResolver.forRegion(null)
        storage.s3Client.headBucket { it.bucket(storage.bucket) }.await()
    }

    open suspend fun makeUploadUrl(key: String, region: String?): CaseFileUrl {
        val storage = regionalStorageResolver.forRegion(region)
        val expiresInSeconds = 15 * 60
        val uploadRequest = PutObjectRequest.builder()
            .bucket(storage.bucket)
            .key(key)
            .build()
        val presignRequest = PutObjectPresignRequest.builder()
            .signatureDuration(Duration.ofSeconds(expiresInSeconds.toLong()))
            .putObjectRequest(uploadRequest)
            .build()
        val presignedRequest = storage.s3Presigner.presignPutObject(presignRequest)

        val url = accountMirrors.mirroredUrl(presignedRequest.url(), storage.bucket, region ?: defaultRegion)
        return CaseFileUrl(key, url, expiresInSeconds)
    }

    open suspend fun makeDownloadUrl(key: String, region: String?): CaseFileUrl {
        val storage = regionalStorageResolver.forRegion(region)
        val expiresInSeconds = 15 * 60
        val downloadRequest = GetObjectRequest.builder()
            .bucket(storage.bucket)
            .key(key)
            .build()
        val presignRequest = GetObjectPresignRequest.builder()
            .signatureDuration(Duration.ofSeconds(expiresInSeconds.toLong()))
            .getObjectRequest(downloadRequest)
            .build()
        val presignedRequest = storage.s3Presigner.presignGetObject(presignRequest)

        val url = accountMirrors.mirroredUrl(presignedRequest.url(), storage.bucket, region ?: defaultRegion)
        return CaseFileUrl(key, url, expiresInSeconds)
    }

    open suspend fun deleteFile(key: String, region: String?) {
        val storage = regionalStorageResolver.forRegion(region)
        val deleteRequest = DeleteObjectRequest.builder()
            .bucket(storage.bucket)
            .key(key)
            .build()
        storage.s3Client.deleteObject(deleteRequest).await()
    }

    open suspend fun deleteFiles(keys: List<String>, region: String?) {
        if (keys.isEmpty()) return
        val storage = regionalStorageResolver.forRegion(region)
        val chunks = keys.chunked(MAX_S3_CHUNK_OPERATIONS)
        for (chunk in chunks) {
            val identifiers = chunk.map { ObjectIdentifier.builder().key(it).build() }
            val request = DeleteObjectsRequest.builder()
                .bucket(storage.bucket)
                .delete { it.objects(identifiers) }
                .build()
            storage.s3Client.deleteObjects(request).await()
        }
    }

    open suspend fun listKeys(prefix: String, region: String?): List<String> {
        val storage = regionalStorageResolver.forRegion(region)
        val keys = mutableListOf<String>()
        var continuationToken: String? = null
        do {
            val request = ListObjectsV2Request.builder()
                .bucket(storage.bucket)
                .prefix(prefix)
                .continuationToken(continuationToken)
                .build()
            val response = storage.s3Client.listObjectsV2(request).await()
            response.contents().mapTo(keys) { it.key() }
            continuationToken = response.nextContinuationToken()
        } while (response.isTruncated)
        return keys
    }

    open suspend fun isSameStore(sourceRegion: String?, targetRegion: String?): Boolean =
        regionalStorageResolver.forRegion(sourceRegion).sharesStoreWith(regionalStorageResolver.forRegion(targetRegion))

    open suspend fun copyFile(key: String, sourceRegion: String?, targetRegion: String?) {
        val source = regionalStorageResolver.forRegion(sourceRegion)
        val target = regionalStorageResolver.forRegion(targetRegion)
        if (source.sharesStoreWith(target)) {
            val copyRequest = CopyObjectRequest.builder()
                .sourceBucket(source.bucket)
                .sourceKey(key)
                .destinationBucket(target.bucket)
                .destinationKey(key)
                .build()
            source.s3Client.copyObject(copyRequest).await()
            return
        }
        val getRequest = GetObjectRequest.builder()
            .bucket(source.bucket)
            .key(key)
            .build()
        val content = source.s3Client.getObject(getRequest, AsyncResponseTransformer.toBytes()).await()
        val putRequest = PutObjectRequest.builder()
            .bucket(target.bucket)
            .key(key)
            .build()
        target.s3Client.putObject(putRequest, AsyncRequestBody.fromBytes(content.asByteArray())).await()
    }
}
