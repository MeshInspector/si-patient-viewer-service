package io.smileinspector.patientviewerservice.auth

import io.micronaut.core.annotation.NonNull
import io.micronaut.core.annotation.Nullable
import io.micronaut.core.order.Ordered
import io.micronaut.http.HttpRequest
import io.micronaut.security.authentication.Authentication
import io.micronaut.security.token.validator.TokenValidator
import io.smileinspector.patientviewerservice.client.dto.UserInfo
import io.smileinspector.patientviewerservice.controller.internal.HEALTH_CHECK_PATH
import io.smileinspector.patientviewerservice.service.ACCOUNT_NAME_ATTR
import io.smileinspector.patientviewerservice.service.ACCOUNT_UID_ATTR
import io.smileinspector.patientviewerservice.service.REGION_RESTRICTED_ACCESS_ATTR
import io.smileinspector.patientviewerservice.service.RESTRICTED_CASE_CODE_ATTR
import io.smileinspector.patientviewerservice.service.RESTRICTED_FILE_PATHS_ATTR
import io.smileinspector.patientviewerservice.service.USER_DISABLED_ATTR
import io.smileinspector.patientviewerservice.service.USER_EMAIL_ATTR
import io.smileinspector.patientviewerservice.service.USER_UID_ATTR
import io.smileinspector.patientviewerservice.service.UsersService
import jakarta.inject.Singleton
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.reactive.asPublisher
import org.reactivestreams.Publisher
import org.slf4j.LoggerFactory

@Singleton
class ExternalPermissionsTokenValidator(private val usersService: UsersService) : TokenValidator<HttpRequest<*>>, Ordered {

    private val log = LoggerFactory.getLogger(this::class.java)

    override fun getOrder(): Int = Ordered.HIGHEST_PRECEDENCE

    override fun validateToken(
        token: @NonNull String,
        request: @Nullable HttpRequest<*>,
    ): @NonNull Publisher<Authentication> =
        flow {
            if (request?.path == HEALTH_CHECK_PATH) return@flow // Do not load UMS on status page
            runCatching { usersService.getUserInfo("Bearer $token") }
                .onSuccess { emit(buildAuth(it)) }
                .onFailure {
                    log.warn("ExternalPermissionsTokenValidator => External auth failed: ${it.message}", it)
                }
        }
            .asPublisher()

    private fun buildAuth(response: UserInfo): Authentication =
        Authentication.build(
            response.username,
            response.permissions.map { it.permissionCode },
            buildMap {
                put(USER_UID_ATTR, response.userUid)
                put(USER_EMAIL_ATTR, response.userEmail)
                put(USER_DISABLED_ATTR, response.disabled)
                put(ACCOUNT_UID_ATTR, response.accountUid)
                put(ACCOUNT_NAME_ATTR, response.accountName)
                put(REGION_RESTRICTED_ACCESS_ATTR, response.regionRestrictedAccess)
                response.additionalRestrictions?.caseCode?.let { put(RESTRICTED_CASE_CODE_ATTR, it) }
                response.additionalRestrictions?.filePaths?.let { put(RESTRICTED_FILE_PATHS_ATTR, it) }
            },
        )
}