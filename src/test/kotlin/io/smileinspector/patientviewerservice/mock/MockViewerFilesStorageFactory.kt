package io.smileinspector.patientviewerservice.mock

import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Replaces
import io.mockk.mockk
import io.smileinspector.patientviewerservice.service.ViewerFilesStorage
import jakarta.inject.Singleton

@Factory
class MockViewerFilesStorageFactory {

    companion object {
        val mock: ViewerFilesStorage = mockk()
    }

    @Singleton
    @Replaces(ViewerFilesStorage::class)
    fun mockViewerFilesStorage(): ViewerFilesStorage = mock
}