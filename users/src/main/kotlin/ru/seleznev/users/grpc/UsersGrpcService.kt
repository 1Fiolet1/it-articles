package ru.seleznev.users.grpc

import io.grpc.Status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import ru.seleznev.contracts.Credentials
import ru.seleznev.contracts.UserId
import ru.seleznev.contracts.UserProfile
import ru.seleznev.contracts.Username
import ru.seleznev.contracts.UsersServiceGrpcKt
import ru.seleznev.users.domain.User
import ru.seleznev.users.exceptions.UserNotFoundException
import ru.seleznev.users.exceptions.UsernameAlreadyExistsException
import ru.seleznev.users.services.UserService

@Service
class UsersGrpcService(
    private val users: UserService,
    private val passwordEncoder: PasswordEncoder,
) : UsersServiceGrpcKt.UsersServiceCoroutineImplBase() {
    private val validUsername = Regex("[A-Za-z0-9_.-]{3,50}")

    override suspend fun register(request: Credentials): UserProfile =
        withContext(Dispatchers.IO) {
            if (!validUsername.matches(request.username) ||
                request.password.isBlank() ||
                request.password.length < 8 ||
                request.password.toByteArray().size > 72
            ) {
                throw Status.INVALID_ARGUMENT.withDescription("Invalid username or password length").asException()
            }
            try {
                users.register(request.username, request.password).toProfile()
            } catch (_: UsernameAlreadyExistsException) {
                throw duplicateUsername()
            } catch (_: DataIntegrityViolationException) {
                throw duplicateUsername()
            }
        }

    override suspend fun authenticate(request: Credentials): UserProfile =
        withContext(Dispatchers.IO) {
            if (request.password.toByteArray().size > 72) {
                throw invalidCredentials()
            }
            val user =
                try {
                    users.getByUsername(request.username)
                } catch (_: UserNotFoundException) {
                    throw invalidCredentials()
                }
            if (!passwordEncoder.matches(request.password, user.passwordHash)) {
                throw invalidCredentials()
            }
            user.toProfile()
        }

    override suspend fun findById(request: UserId): UserProfile = findUser { users.getById(request.id) }

    override suspend fun findByUsername(request: Username): UserProfile = findUser { users.getByUsername(request.username) }

    private suspend fun findUser(find: () -> User): UserProfile =
        withContext(Dispatchers.IO) {
            try {
                find().toProfile()
            } catch (_: UserNotFoundException) {
                throw Status.NOT_FOUND.withDescription("User was not found").asException()
            }
        }

    private fun duplicateUsername() = Status.ALREADY_EXISTS.withDescription("Username is already taken").asException()

    private fun invalidCredentials() = Status.UNAUTHENTICATED.withDescription("Invalid username or password").asException()

    private fun User.toProfile(): UserProfile =
        UserProfile
            .newBuilder()
            .setId(requireNotNull(id))
            .setUsername(username)
            .setCreatedAt(createdAt.toString())
            .build()
}
