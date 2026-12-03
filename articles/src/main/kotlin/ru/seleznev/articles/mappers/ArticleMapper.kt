package ru.seleznev.articles.mappers

import ru.seleznev.articles.domain.Article
import ru.seleznev.articles.dto.ArticleAuthorResponse
import ru.seleznev.articles.dto.ArticleCategoryResponse
import ru.seleznev.articles.dto.ArticleFilterRequest
import ru.seleznev.articles.dto.ArticleResponse
import ru.seleznev.articles.dto.ArticleTagResponse
import ru.seleznev.articles.dto.CreateArticleRequest
import ru.seleznev.articles.dto.UpdateArticleRequest
import ru.seleznev.articles.entities.ArticleEntity
import ru.seleznev.articles.services.commands.CreateArticleCommand
import ru.seleznev.articles.services.commands.UpdateArticleCommand
import ru.seleznev.articles.services.models.ArticleDetails
import ru.seleznev.articles.services.models.ArticleFilter
import ru.seleznev.articles.services.models.ArticleTagDetails
import ru.seleznev.catalog.domain.Category
import ru.seleznev.catalog.domain.Tag
import ru.seleznev.users.domain.User

internal fun CreateArticleRequest.toCommand(): CreateArticleCommand {
    return CreateArticleCommand(title, content, categoryId, tagIds)
}

internal fun UpdateArticleRequest.toCommand(): UpdateArticleCommand {
    return UpdateArticleCommand(title, content, categoryId, tagIds, version)
}

internal fun ArticleFilterRequest.toFilter(): ArticleFilter {
    return ArticleFilter(
        search = search?.trim()?.takeIf { it.isNotEmpty() },
        categoryId = categoryId,
        tagIds = tagIds,
    )
}

internal fun Article.toEntity(): ArticleEntity {
    return ArticleEntity(
        id = id,
        title = title,
        content = content,
        authorId = authorId,
        categoryId = categoryId,
        tagIds = tagIds.toMutableSet(),
        createdAt = createdAt,
        updatedAt = updatedAt,
        version = version,
    )
}

internal fun ArticleEntity.toDomain(): Article {
    return Article(
        id = id,
        title = title,
        content = content,
        authorId = authorId,
        categoryId = categoryId,
        tagIds = tagIds.toSet(),
        createdAt = createdAt,
        updatedAt = updatedAt,
        version = version,
    )
}

internal fun Article.toDetails(author: User, category: Category, tags: List<Tag>): ArticleDetails {
    return ArticleDetails(
        id = requireNotNull(id),
        title = title,
        content = content,
        authorId = authorId,
        authorUsername = author.username,
        categoryId = categoryId,
        categoryName = category.name,
        tags = tags.map { tag ->
            ArticleTagDetails(
                id = requireNotNull(tag.id),
                name = tag.name,
            )
        },
        createdAt = createdAt,
        updatedAt = updatedAt,
        version = version,
    )
}

internal fun ArticleDetails.toResponse(): ArticleResponse {
    return ArticleResponse(
        id = id,
        title = title,
        content = content,
        author = ArticleAuthorResponse(authorId, authorUsername),
        category = ArticleCategoryResponse(categoryId, categoryName),
        tags = tags.map { ArticleTagResponse(it.id, it.name) },
        createdAt = createdAt,
        updatedAt = updatedAt,
        version = version,
    )
}
