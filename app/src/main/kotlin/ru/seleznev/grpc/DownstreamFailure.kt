package ru.seleznev.grpc

import io.grpc.Status
import org.springframework.http.HttpStatus

class DownstreamFailure(
    val service: String,
    val status: Status,
    cause: Throwable,
) : RuntimeException(status.description, cause) {
    val httpStatus: HttpStatus
        get() =
            when (status.code) {
                Status.Code.INVALID_ARGUMENT -> HttpStatus.BAD_REQUEST
                Status.Code.NOT_FOUND -> HttpStatus.NOT_FOUND
                Status.Code.ALREADY_EXISTS, Status.Code.ABORTED -> HttpStatus.CONFLICT
                Status.Code.UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED
                Status.Code.PERMISSION_DENIED -> HttpStatus.FORBIDDEN
                Status.Code.UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE
                Status.Code.DEADLINE_EXCEEDED -> HttpStatus.GATEWAY_TIMEOUT
                else -> HttpStatus.BAD_GATEWAY
            }

    val publicMessage: String
        get() =
            when (httpStatus) {
                HttpStatus.BAD_REQUEST, HttpStatus.NOT_FOUND, HttpStatus.CONFLICT -> status.description ?: "Request rejected"
                HttpStatus.UNAUTHORIZED -> "Invalid username or password"
                HttpStatus.FORBIDDEN -> "Access is denied"
                HttpStatus.SERVICE_UNAVAILABLE -> "Service '$service' is unavailable"
                HttpStatus.GATEWAY_TIMEOUT -> "Service '$service' timed out"
                else -> "Service '$service' returned an error"
            }
}
