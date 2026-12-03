package ru.seleznev.contracts

import io.grpc.BindableService
import io.grpc.ServerBuilder
import java.util.concurrent.TimeUnit

class GrpcEndpoint(
    port: Int,
    service: BindableService,
) : AutoCloseable {
    private val server =
        ServerBuilder
            .forPort(port)
            .addService(service)
            .build()
            .start()

    fun awaitTermination() {
        server.awaitTermination()
    }

    override fun close() {
        server.shutdown()
        try {
            if (!server.awaitTermination(15, TimeUnit.SECONDS)) {
                server.shutdownNow()
                server.awaitTermination(5, TimeUnit.SECONDS)
            }
        } catch (_: InterruptedException) {
            server.shutdownNow()
            Thread.currentThread().interrupt()
        }
    }
}
