package ru.seleznev.catalog.mappers

import ru.seleznev.catalog.domain.Tag
import ru.seleznev.catalog.entities.TagEntity

internal fun TagEntity.toDomain(): Tag =
    Tag(
        id = id,
        name = name,
        slug = slug,
    )
