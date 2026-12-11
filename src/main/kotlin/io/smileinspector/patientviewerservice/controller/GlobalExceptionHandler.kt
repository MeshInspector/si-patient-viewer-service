package io.smileinspector.patientviewerservice.controller

import io.github.oshai.kotlinlogging.KotlinLogging
import io.micronaut.core.convert.exceptions.ConversionErrorException
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Error
import io.micronaut.http.server.exceptions.NotFoundException
import io.micronaut.security.authentication.AuthorizationException
import io.smileinspector.patientviewerservice.dto.ErrorResponse
import io.smileinspector.patientviewerservice.exceptions.ObjectNotFoundException

private val logger = KotlinLogging.logger {}

@Controller
open class GlobalExceptionHandler {

    @Error(exception = IllegalAccessException::class, global = true)
    fun handleIllegalAccess(
        request: HttpRequest<*>,
        exception: IllegalAccessException
    ): HttpResponse<ErrorResponse> {
        logger.error(exception) { "Illegal access: ${exception.message}" }
        return HttpResponse.status<ErrorResponse>(HttpStatus.FORBIDDEN).body(
            ErrorResponse(
                status = HttpStatus.FORBIDDEN.code,
                error = HttpStatus.FORBIDDEN.reason,
                message = exception.message ?: "You do not have permission to perform this action",
                path = request.path,
            )
        )
    }

    @Error(exception = IllegalArgumentException::class, global = true)
    fun handleIllegalArgumentException(
        request: HttpRequest<*>,
        exception: IllegalArgumentException
    ): HttpResponse<ErrorResponse> {
        logger.error(exception) { "Illegal argument: ${exception.message}" }
        return HttpResponse.badRequest(
            ErrorResponse(
                status = HttpStatus.BAD_REQUEST.code,
                error = HttpStatus.BAD_REQUEST.reason,
                message = exception.message ?: "Invalid request parameters",
                path = request.path,
            )
        )
    }

    @Error(exception = RuntimeException::class, global = true)
    fun handleException(
        request: HttpRequest<*>,
        exception: Exception
    ): HttpResponse<ErrorResponse> {
        logger.error(exception) { "Unexpected error while handling request ${request.path}" }
        return HttpResponse.serverError(
            ErrorResponse(
                status = HttpStatus.INTERNAL_SERVER_ERROR.code,
                error = HttpStatus.INTERNAL_SERVER_ERROR.reason,
                message = "An unexpected error occurred",
                path = request.path
            )
        )
    }

    @Error(exception = AuthorizationException::class, global = true)
    fun handleAuthorizationException(request: HttpRequest<*>, exception: AuthorizationException): HttpResponse<ErrorResponse> {
        logger.error(exception) { "Authorization error: ${exception.message}" }
        return HttpResponse.status<ErrorResponse>(HttpStatus.UNAUTHORIZED).body(
            ErrorResponse(
                status = HttpStatus.UNAUTHORIZED.code,
                error = HttpStatus.UNAUTHORIZED.reason,
                message = exception.message ?: "Authorization error",
                path = request.path
            )
        )
    }

    @Error(exception = ObjectNotFoundException::class, global = true)
    fun handleObjectNotFound(
        request: HttpRequest<*>,
        exception: ObjectNotFoundException
    ): HttpResponse<ErrorResponse> {
        logger.warn(exception) { "Object not found: ${exception.message}" }
        return HttpResponse.status<ErrorResponse>(HttpStatus.NOT_FOUND).body(
            ErrorResponse(
                status = HttpStatus.NOT_FOUND.code,
                error = HttpStatus.NOT_FOUND.reason,
                message = exception.message ?: "Object not found",
                path = request.path
            )
        )
    }

    @Error(exception = NotFoundException::class, global = true)
    fun handleNotFound(
        request: HttpRequest<*>,
        exception: NotFoundException
    ): HttpResponse<ErrorResponse> {
        logger.warn(exception) { "Page not found: ${request.path}" }
        return HttpResponse.status<ErrorResponse>(HttpStatus.NOT_FOUND).body(
            ErrorResponse(
                status = HttpStatus.NOT_FOUND.code,
                error = HttpStatus.NOT_FOUND.reason,
                message = "Page not found: ${request.path}",
                path = request.path
            )
        )
    }

    @Error(exception = ConversionErrorException::class, global = true)
    fun handleConstraintViolation(
        request: HttpRequest<*>,
        exception: ConversionErrorException
    ): HttpResponse<ErrorResponse> {
        logger.warn(exception) { "Error parsing the request: ${exception.message}" }
        return HttpResponse.badRequest(
            ErrorResponse(
                status = HttpStatus.BAD_REQUEST.code,
                error = HttpStatus.BAD_REQUEST.reason,
                message = "Error parsing the request",
                path = request.path,
            )
        )
    }
}
