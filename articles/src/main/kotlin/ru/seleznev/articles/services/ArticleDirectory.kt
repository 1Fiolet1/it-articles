package ru.seleznev.articles.services

import ru.seleznev.contracts.ArticleLabels
import ru.seleznev.contracts.UserProfile

interface ArticleDirectory {
    suspend fun findAuthor(username: String): UserProfile

    suspend fun findAuthor(id: Long): UserProfile

    suspend fun resolveLabels(
        categoryId: Long,
        tagIds: Set<Long>,
    ): ArticleLabels
}
