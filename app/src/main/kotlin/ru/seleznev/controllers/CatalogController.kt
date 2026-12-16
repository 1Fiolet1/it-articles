package ru.seleznev.controllers

import io.swagger.v3.oas.annotations.Operation
import kotlinx.coroutines.runBlocking
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import ru.seleznev.dto.CategoryResponse
import ru.seleznev.dto.PopularTagResponse
import ru.seleznev.dto.TagResponse
import ru.seleznev.grpc.CatalogClient

@RestController
class CatalogController(
    private val catalog: CatalogClient,
) {
    @GetMapping("/api/categories")
    @Operation(summary = "Получить список категорий")
    fun categories(): List<CategoryResponse> = runBlocking { catalog.categories().map { CategoryResponse(it.id, it.name, it.slug) } }

    @GetMapping("/api/tags")
    @Operation(summary = "Получить список тегов")
    fun tags(): List<TagResponse> = runBlocking { catalog.tags().map { TagResponse(it.id, it.name, it.slug) } }

    @GetMapping("/api/tags/popular")
    @Operation(summary = "Получить популярные теги по количеству статей")
    fun popularTags(): List<PopularTagResponse> =
        runBlocking {
            catalog.popularTags().map { PopularTagResponse(it.tag.id, it.tag.name, it.tag.slug, it.articleCount) }
        }
}
