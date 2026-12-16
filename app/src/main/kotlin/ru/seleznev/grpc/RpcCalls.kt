package ru.seleznev.grpc

import io.grpc.Status
import io.grpc.StatusException
import kotlinx.coroutines.delay
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class RpcCalls(
    @param:Value("\${grpc.timeout-ms}") private val timeoutMs: Long,
    @param:Value("\${grpc.retry-delay-ms}") private val retryDelayMs: Long,
) {
    suspend fun <T> call(
        service: String,
        retryOnUnavailable: Boolean = true,
        invoke: suspend (Long) -> T,
    ): T {
        var retry = retryOnUnavailable
        while (true) {
            try {
                return invoke(timeoutMs)
            } catch (exception: StatusException) {
                if (!retry || exception.status.code != Status.Code.UNAVAILABLE) {
                    throw DownstreamFailure(service, exception.status, exception)
                }
                retry = false
                delay(retryDelayMs)
            }
        }
    }
}
