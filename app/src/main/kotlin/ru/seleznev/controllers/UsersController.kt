package ru.seleznev.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import jakarta.validation.Valid
import kotlinx.coroutines.runBlocking
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import ru.seleznev.dto.RegisterUserRequest
import ru.seleznev.dto.UserResponse
import ru.seleznev.grpc.UsersClient
import java.time.Instant

@RestController
@RequestMapping("/api/users")
class UsersController(
    private val users: UsersClient,
) {
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Зарегистрировать пользователя")
    @ApiResponse(responseCode = "201", description = "Пользователь зарегистрирован")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации запроса")
    @ApiResponse(responseCode = "409", description = "Имя пользователя уже занято")
    fun register(
        @Valid @RequestBody request: RegisterUserRequest,
    ): UserResponse =
        runBlocking {
            val user = users.register(request.username, request.password)
            UserResponse(user.id, user.username, Instant.parse(user.createdAt))
        }
}
