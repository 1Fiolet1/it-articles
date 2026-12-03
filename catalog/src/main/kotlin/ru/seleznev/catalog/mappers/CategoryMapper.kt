package ru.seleznev.catalog.mappers

import ru.seleznev.catalog.domain.Category
import ru.seleznev.catalog.dto.CategoryResponse
import ru.seleznev.catalog.entities.CategoryEntity

internal fun Category.toResponse(): CategoryResponse {
    return CategoryResponse(
        id = requireNotNull(id),
        name = name,
        slug = slug,
    )
}

internal fun CategoryEntity.toDomain(): Category {
    return Category(
        id = id,
        name = name,
        slug = slug,
    )
}
