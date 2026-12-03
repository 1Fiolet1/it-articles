package ru.seleznev.catalog.mappers

import ru.seleznev.catalog.domain.Tag
import ru.seleznev.catalog.dto.TagResponse
import ru.seleznev.catalog.entities.TagEntity

internal fun Tag.toResponse(): TagResponse {
    return TagResponse(
        id = requireNotNull(id),
        name = name,
        slug = slug,
    )
}

internal fun TagEntity.toDomain(): Tag {
    return Tag(
        id = id,
        name = name,
        slug = slug,
    )
}
