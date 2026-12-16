package ru.seleznev.grpc

import io.grpc.ManagedChannelBuilder
import jakarta.annotation.PreDestroy
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import ru.seleznev.contracts.Credentials
import ru.seleznev.contracts.UserId
import ru.seleznev.contracts.UserProfile
import ru.seleznev.contracts.Username
import ru.seleznev.contracts.UsersServiceGrpcKt
import java.util.concurrent.TimeUnit

@Component
class UsersClient(
    @Value("\${grpc.users-target}") target: String,
    private val calls: RpcCalls,
) {
    private val channel =
        ManagedChannelBuilder
            .forTarget(target)
            .usePlaintext()
            .disableRetry()
            .build()
    private val stub = UsersServiceGrpcKt.UsersServiceCoroutineStub(channel)

    suspend fun register(
        username: String,
        password: String,
    ): UserProfile =
        calls.call("users", retryOnUnavailable = false) { timeout ->
            stub.withDeadlineAfter(timeout, TimeUnit.MILLISECONDS).register(credentials(username, password))
        }

    suspend fun authenticate(
        username: String,
        password: String,
    ): UserProfile =
        calls.call("users") { timeout ->
            stub.withDeadlineAfter(timeout, TimeUnit.MILLISECONDS).authenticate(credentials(username, password))
        }

    suspend fun findById(id: Long): UserProfile =
        calls.call("users") { timeout ->
            stub.withDeadlineAfter(timeout, TimeUnit.MILLISECONDS).findById(UserId.newBuilder().setId(id).build())
        }

    suspend fun findByUsername(username: String): UserProfile =
        calls.call("users") { timeout ->
            stub
                .withDeadlineAfter(timeout, TimeUnit.MILLISECONDS)
                .findByUsername(Username.newBuilder().setUsername(username).build())
        }

    @PreDestroy
    fun close() {
        channel.shutdown()
        if (!channel.awaitTermination(5, TimeUnit.SECONDS)) {
            channel.shutdownNow()
        }
    }

    private fun credentials(
        username: String,
        password: String,
    ): Credentials =
        Credentials
            .newBuilder()
            .setUsername(username)
            .setPassword(password)
            .build()
}
