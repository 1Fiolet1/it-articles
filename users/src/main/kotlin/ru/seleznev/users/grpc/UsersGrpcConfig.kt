package ru.seleznev.users.grpc

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import ru.seleznev.contracts.GrpcEndpoint

@Configuration
class UsersGrpcConfig {
    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @Bean(destroyMethod = "close")
    fun usersEndpoint(
        @Value("\${grpc.port}") port: Int,
        service: UsersGrpcService,
    ): GrpcEndpoint = GrpcEndpoint(port, service)
}
