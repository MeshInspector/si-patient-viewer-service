package io.smileinspector.patientviewerservice.config

import io.micronaut.openapi.annotation.OpenAPIGroupInfo
import io.swagger.v3.oas.annotations.OpenAPIDefinition
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType
import io.swagger.v3.oas.annotations.info.Info
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.security.SecurityScheme
import io.swagger.v3.oas.annotations.tags.Tag

@OpenAPIDefinition(
    info = Info(
        title = "Patient Viewer API",
        version = "1.0.0",
        description = "The Patient Viewer API provides secure file upload and download operations for SmileInspector viewer workflows. It allows integrations to generate presigned file URLs, complete upload sessions, and return public access tokens that support patient-facing or viewer-based file exchange."
    ),
    security = [SecurityRequirement(name = "BearerAuth")],
)
@SecurityScheme(
    name = "BearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT",
    `in` = SecuritySchemeIn.HEADER,
)
@OpenAPIGroupInfo(
    names = ["public"],
    info = OpenAPIDefinition(
        info = Info(
            title = "Patient Viewer API",
            version = "1.0.0",
            description = "The Patient Viewer API provides secure file upload and download operations for SmileInspector viewer workflows. It allows integrations to generate presigned file URLs, complete upload sessions, and return public access tokens that support patient-facing or viewer-based file exchange.",
        ),
        security = [SecurityRequirement(name = "BearerAuth")],
        tags = [Tag(
            name = "Patient Viewer",
            description = "Operations for patient viewer access",
        )],
    ),
)
@OpenAPIGroupInfo(
    names = ["private"],
    info = OpenAPIDefinition(
        info = Info(
            title = "Patient Viewer API (Private)",
            version = "1.0.0",
            description = "The Patient Viewer API provides secure file upload and download operations for SmileInspector viewer workflows. It allows integrations to generate presigned file URLs, complete upload sessions, and return public access tokens that support patient-facing or viewer-based file exchange.",
        ),
        security = [SecurityRequirement(name = "BearerAuth")],
        tags = [Tag(
            name = "Patient Viewer",
            description = "Operations for patient viewer access",
        )],
    ),
)
class OpenApiDefinition
