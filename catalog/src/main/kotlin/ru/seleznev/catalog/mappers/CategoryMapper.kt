package ru.seleznev.catalog.mappers

import ru.seleznev.catalog.domain.Category
import ru.seleznev.catalog.entities.CategoryEntity

internal fun CategoryEntity.toDomain(): Category =
    Category(
        id = id,
        name = name,
        slug = slug,
    )
