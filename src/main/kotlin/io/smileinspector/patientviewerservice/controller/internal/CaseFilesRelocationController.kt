package io.smileinspector.patientviewerservice.controller.internal

import io.micronaut.http.MediaType
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Consumes
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.Post
import io.micronaut.http.annotation.Produces
import io.micronaut.openapi.annotation.OpenAPIGroup
import io.smileinspector.patientviewerservice.annotation.PermissionsAllowed
import io.smileinspector.patientviewerservice.auth.Permission
import io.smileinspector.patientviewerservice.dto.DeleteRelocatedCaseFilesRequest
import io.smileinspector.patientviewerservice.dto.DeleteRelocatedCaseFilesResponse
import io.smileinspector.patientviewerservice.dto.RelocateCaseFilesRequest
import io.smileinspector.patientviewerservice.dto.RelocateCaseFilesResponse
import io.smileinspector.patientviewerservice.service.CaseFilesRelocationService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag

@Controller("/v1/viewer/cases")
@Tag(name = "Patient Viewer (Private API)")
@OpenAPIGroup("private")
open class CaseFilesRelocationController(
    private val relocationService: CaseFilesRelocationService,
) {

    @PermissionsAllowed(Permission.ROOT_ADMIN, Permission.ACCOUNT_ADMIN)
    @Post("/{caseCode}/files/relocate")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(
        summary = "Copy the patient viewer files of a case to another region",
        description = "Called by CMS when it moves or copies a case to another region. Copies the files of every " +
            "share of the case found in the source region and points their tokens at the target region. " +
            "The source files are kept; a failure may leave partial copies in the target region.",
    )
    open suspend fun relocate(
        @PathVariable caseCode: String,
        @Body request: RelocateCaseFilesRequest,
    ): RelocateCaseFilesResponse = relocationService.relocate(caseCode, request)

    @PermissionsAllowed(Permission.ROOT_ADMIN, Permission.ACCOUNT_ADMIN)
    @Post("/{caseCode}/files/relocated/delete")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(
        summary = "Delete the files of relocated shares left in the old region",
        description = "Deletes the files of the given shares in the given region, only for shares whose token " +
            "already points at another storage.",
    )
    open suspend fun deleteRelocated(
        @PathVariable caseCode: String,
        @Body request: DeleteRelocatedCaseFilesRequest,
    ): DeleteRelocatedCaseFilesResponse = relocationService.deleteRelocated(caseCode, request)
}
