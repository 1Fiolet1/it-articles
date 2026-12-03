package ru.seleznev.catalog.services

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.seleznev.catalog.application.CategoryReader
import ru.seleznev.catalog.domain.Category
import ru.seleznev.catalog.exceptions.CategoryNotFoundException
import ru.seleznev.catalog.mappers.toDomain
import ru.seleznev.catalog.springdata.SpringDataCategoryRepository

@Service
class CategoryService(
    private val categoryRepository: SpringDataCategoryRepository,
) : CategoryReader {

    @Transactional(readOnly = true)
    override fun list(): List<Category> {
        return categoryRepository.findAll().map { it.toDomain() }
    }

    @Transactional(readOnly = true)
    override fun getById(id: Long): Category {
        return categoryRepository.findByIdOrNull(id)?.toDomain() ?: throw CategoryNotFoundException(id)
    }
}
