package ru.seleznev.users.mappers

import ru.seleznev.users.domain.User
import ru.seleznev.users.entities.UserEntity

internal fun User.toEntity(): UserEntity =
    UserEntity(
        id = id,
        username = username,
        passwordHash = passwordHash,
        createdAt = createdAt,
    )

internal fun UserEntity.toDomain(): User =
    User(
        id = id,
        username = username,
        passwordHash = passwordHash,
        createdAt = createdAt,
    )
