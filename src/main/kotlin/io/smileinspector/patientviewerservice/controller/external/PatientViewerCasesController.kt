package io.smileinspector.patientviewerservice.controller.external

import io.micronaut.http.HttpStatus
import io.micronaut.http.MediaType
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.Post
import io.micronaut.http.annotation.Produces
import io.micronaut.http.annotation.Status
import io.micronaut.openapi.annotation.OpenAPIGroup
import io.smileinspector.patientviewerservice.annotation.PermissionsAllowed
import io.smileinspector.patientviewerservice.auth.Permission
import io.smileinspector.patientviewerservice.client.dto.FilePathsRequest
import io.smileinspector.patientviewerservice.client.dto.UploadCompleteResponse
import io.smileinspector.patientviewerservice.dto.PresignedUrlsDownloadResponse
import io.smileinspector.patientviewerservice.dto.PresignedUrlsUploadResponse
import io.smileinspector.patientviewerservice.dto.UploadCompleteRequest
import io.smileinspector.patientviewerservice.service.PatientViewerService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.enums.ParameterIn
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid

@Controller("/v1/viewer/cases")
@Tag(name = "Patient Viewer")
@OpenAPIGroup("public")
open class PatientViewerCasesController(
    private val patientViewerService: PatientViewerService,
) {

    @PermissionsAllowed(Permission.CASES_WRITE, Permission.ROOT_ADMIN)
    @Post("/{caseCode}/files/upload-urls")
    @Produces(MediaType.APPLICATION_JSON)
    @Status(HttpStatus.CREATED)
    open suspend fun createUpload(
        @PathVariable caseCode: String,
        @Body @Valid dto: FilePathsRequest,
    ): PresignedUrlsUploadResponse = patientViewerService.createUpload(caseCode, dto)

    @PermissionsAllowed(Permission.CASES_WRITE, Permission.ROOT_ADMIN)
    @Post("/{caseCode}/files/upload-complete")
    @Status(HttpStatus.OK)
    open suspend fun completeUpload(
        @PathVariable caseCode: String,
        @Body @Valid dto: UploadCompleteRequest
    ): UploadCompleteResponse = patientViewerService.completeUpload(caseCode, dto)

    @PermissionsAllowed(Permission.PATIENT_CASE_READ, Permission.CASES_READ)
    @Get("/{caseCode}/files/download-url")
    @Produces(MediaType.APPLICATION_JSON)
    @Status(HttpStatus.OK)
    @Operation(parameters = [Parameter(
        name = "Authorization",
        `in` = ParameterIn.HEADER,
        required = true,
        description = "Bearer token (patient public token or internal JWT)",
        schema = Schema(type = "string", example = "Bearer pt-xxxx"),
    )])
    open suspend fun createDownloadUrl(
        @PathVariable caseCode: String
    ): PresignedUrlsDownloadResponse = patientViewerService.createDownloadUrl(caseCode)
}