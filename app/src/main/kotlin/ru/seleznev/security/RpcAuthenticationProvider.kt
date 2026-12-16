package ru.seleznev.security

import io.grpc.Status
import kotlinx.coroutines.runBlocking
import org.springframework.security.authentication.AuthenticationProvider
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.InternalAuthenticationServiceException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.authority.AuthorityUtils
import org.springframework.stereotype.Component
import ru.seleznev.grpc.DownstreamFailure
import ru.seleznev.grpc.UsersClient

@Component
class RpcAuthenticationProvider(
    private val users: UsersClient,
) : AuthenticationProvider {
    override fun authenticate(authentication: Authentication): Authentication {
        val password = authentication.credentials as? String ?: throw BadCredentialsException("Invalid credentials")
        val user =
            try {
                runBlocking { users.authenticate(authentication.name, password) }
            } catch (failure: DownstreamFailure) {
                if (failure.status.code == Status.Code.UNAUTHENTICATED) {
                    throw BadCredentialsException("Invalid credentials")
                }
                throw InternalAuthenticationServiceException(failure.publicMessage, failure)
            }
        return UsernamePasswordAuthenticationToken.authenticated(
            user.username,
            null,
            AuthorityUtils.createAuthorityList("ROLE_USER"),
        )
    }

    override fun supports(authentication: Class<*>): Boolean =
        UsernamePasswordAuthenticationToken::class.java.isAssignableFrom(authentication)
}
