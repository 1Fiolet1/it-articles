package ru.seleznev.catalog.services

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.seleznev.catalog.domain.Category
import ru.seleznev.catalog.exceptions.CategoryNotFoundException
import ru.seleznev.catalog.mappers.toDomain
import ru.seleznev.catalog.springdata.SpringDataCategoryRepository

@Service
class CategoryService(
    private val categoryRepository: SpringDataCategoryRepository,
) {
    @Transactional(readOnly = true)
    fun list(): List<Category> = categoryRepository.findAll().map { it.toDomain() }

    @Transactional(readOnly = true)
    fun getById(id: Long): Category = categoryRepository.findByIdOrNull(id)?.toDomain() ?: throw CategoryNotFoundException(id)
}
