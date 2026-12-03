package ru.seleznev.grpc

import org.springframework.stereotype.Component
import ru.seleznev.articles.services.ArticleDirectory
import ru.seleznev.contracts.ArticleLabels
import ru.seleznev.contracts.UserProfile

@Component
class GrpcArticleDirectory(
    private val users: UsersClient,
    private val catalog: CatalogClient,
) : ArticleDirectory {
    override suspend fun findAuthor(username: String): UserProfile = users.findByUsername(username)

    override suspend fun findAuthor(id: Long): UserProfile = users.findById(id)

    override suspend fun resolveLabels(
        categoryId: Long,
        tagIds: Set<Long>,
    ): ArticleLabels = catalog.resolveLabels(categoryId, tagIds)
}
