package io.smileinspector.patientviewerservice.storage.region

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.smileinspector.patientviewerservice.exceptions.RegionCredentialsNotConfiguredException

class RegionalStorageResolverTest : StringSpec({
    fun resolver(repository: RegionSettingsRepository): RegionalStorageResolver {
        val s3ClientRegistry = mockk<S3ClientRegistry> {
            every { getClients(any()) } returns RegionalClient(mockk(), mockk())
        }
        return RegionalStorageResolver(repository, s3ClientRegistry, "default-bucket", "us-east-1", 60, 100)
    }

    "null or blank region uses the default bucket" {
        val resolver = resolver(mockk())

        resolver.forRegion(null).bucket shouldBe "default-bucket"
        resolver.forRegion(" ").bucket shouldBe "default-bucket"
    }

    "region key resolves native region settings without keys" {
        val repository = mockk<RegionSettingsRepository> {
            coEvery { findRegionSettings("us-west-2") } returns RegionalStorageSettings("us-west-2", "us-west-bucket")
        }

        resolver(repository).forRegion("us-west-2").bucket shouldBe "us-west-bucket"
    }

    "custom endpoint without keys throws" {
        val repository = mockk<RegionSettingsRepository> {
            coEvery { findRegionSettings("custom") } returns
                RegionalStorageSettings("custom", "custom-bucket", endpoint = "https://s3.custom.example.com")
        }

        shouldThrow<RegionCredentialsNotConfiguredException> {
            resolver(repository).forRegion("custom")
        }
    }
})
