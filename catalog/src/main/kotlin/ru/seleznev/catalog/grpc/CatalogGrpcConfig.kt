package ru.seleznev.catalog.grpc

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import ru.seleznev.contracts.GrpcEndpoint

@Configuration
class CatalogGrpcConfig {
    @Bean(destroyMethod = "close")
    fun catalogEndpoint(
        @Value("\${grpc.port}") port: Int,
        service: CatalogGrpcService,
    ): GrpcEndpoint = GrpcEndpoint(port, service)
}
