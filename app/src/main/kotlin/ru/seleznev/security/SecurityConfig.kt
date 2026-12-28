package ru.seleznev.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import ru.seleznev.grpc.DownstreamFailure

@Configuration
class SecurityConfig {
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        authenticationProvider: RpcAuthenticationProvider,
    ): SecurityFilterChain {
        val entryPoint =
            AuthenticationEntryPoint { _, response, exception ->
                val failure = exception.cause as? DownstreamFailure
                val status = failure?.httpStatus ?: HttpStatus.UNAUTHORIZED
                if (status == HttpStatus.UNAUTHORIZED) {
                    response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"it-articles\"")
                }
                response.sendError(status.value())
            }
        http
            .csrf { it.disable() }
            .requestCache { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authenticationProvider(authenticationProvider)
            .authorizeHttpRequests { authorization ->
                authorization
                    .requestMatchers(HttpMethod.POST, "/api/users/register")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/categories/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/tags/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/articles", "/api/articles/*", "/api/articles/*/feedback")
                    .permitAll()
                    .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                    .permitAll()
                    .requestMatchers("/error")
                    .permitAll()
                    .anyRequest()
                    .authenticated()
            }.exceptionHandling { it.authenticationEntryPoint(entryPoint) }
            .httpBasic { it.authenticationEntryPoint(entryPoint) }

        return http.build()
    }
}
