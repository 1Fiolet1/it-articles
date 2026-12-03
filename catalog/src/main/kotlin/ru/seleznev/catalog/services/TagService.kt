package ru.seleznev.catalog.services

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.seleznev.catalog.application.TagReader
import ru.seleznev.catalog.domain.Tag
import ru.seleznev.catalog.exceptions.TagNotFoundException
import ru.seleznev.catalog.mappers.toDomain
import ru.seleznev.catalog.springdata.SpringDataTagRepository

@Service
class TagService(
    private val tagRepository: SpringDataTagRepository,
) : TagReader {

    @Transactional(readOnly = true)
    override fun list(): List<Tag> {
        return tagRepository.findAll().map { it.toDomain() }
    }

    @Transactional(readOnly = true)
    override fun getAllByIds(ids: Set<Long>): List<Tag> {
        if (ids.isEmpty()) {
            return emptyList()
        }

        val tags = tagRepository.findAllById(ids).map { it.toDomain() }
        val foundIds = tags.mapNotNull { it.id }.toSet()
        val missingId = ids.firstOrNull { it !in foundIds }
        if (missingId != null) {
            throw TagNotFoundException(missingId)
        }

        return tags.sortedBy { it.name }
    }
}
