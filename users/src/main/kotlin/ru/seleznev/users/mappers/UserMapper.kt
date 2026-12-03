package ru.seleznev.users.mappers

import ru.seleznev.users.domain.User
import ru.seleznev.users.dto.UserResponse
import ru.seleznev.users.entities.UserEntity

internal fun User.toResponse(): UserResponse {
    return UserResponse(
        id = requireNotNull(id),
        username = username,
        createdAt = createdAt,
    )
}

internal fun User.toEntity(): UserEntity {
    return UserEntity(
        id = id,
        username = username,
        passwordHash = passwordHash,
        createdAt = createdAt,
    )
}

internal fun UserEntity.toDomain(): User {
    return User(
        id = id,
        username = username,
        passwordHash = passwordHash,
        createdAt = createdAt,
    )
}
