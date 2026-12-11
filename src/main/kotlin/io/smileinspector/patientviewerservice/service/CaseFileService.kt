package io.smileinspector.patientviewerservice.service

import io.smileinspector.patientviewerservice.dto.CaseFileUrl
import jakarta.inject.Singleton

@Singleton
open class CaseFileService(
    private val storageService: ViewerFilesStorage,
) {
    open suspend fun getUrlsToUploadFiles(filePaths: List<String>, region: String?, makeRemotePath: (String) -> String): List<CaseFileUrl> {
        return filePaths.map { filePath ->
            val remoteFilePath = makeRemotePath(filePath)
            val dto = storageService.makeUploadUrl(remoteFilePath, region)
            CaseFileUrl(filePath, dto.url, dto.expiresIn)
        }
    }

    open suspend fun getUrlsToDownloadFiles(filePaths: List<String>, region: String?, makeRemotePath: (String) -> String): List<CaseFileUrl> {
        return filePaths.map { makeDownloadUrl(it, region, makeRemotePath) }
    }

    open suspend fun makeDownloadUrl(filePath: String, region: String?, makeRemotePath: (String) -> String): CaseFileUrl {
        val remoteFilePath = makeRemotePath(filePath)
        val dto = storageService.makeDownloadUrl(remoteFilePath, region)
        return CaseFileUrl(filePath, dto.url, dto.expiresIn)
    }
}
