package ru.seleznev.articles.services

import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.seleznev.articles.domain.Article
import ru.seleznev.articles.exceptions.ArticleNotFoundException
import ru.seleznev.articles.mappers.toDetails
import ru.seleznev.articles.mappers.toDomain
import ru.seleznev.articles.mappers.toEntity
import ru.seleznev.articles.services.commands.CreateArticleCommand
import ru.seleznev.articles.services.commands.UpdateArticleCommand
import ru.seleznev.articles.services.models.ArticleDetails
import ru.seleznev.articles.services.models.ArticleFilter
import ru.seleznev.articles.springdata.SpringDataArticleRepository
import ru.seleznev.catalog.application.CategoryReader
import ru.seleznev.catalog.application.TagReader
import ru.seleznev.users.application.UserReader

@Service
class ArticleService(
    private val articleRepository: SpringDataArticleRepository,
    private val userReader: UserReader,
    private val categoryReader: CategoryReader,
    private val tagReader: TagReader,
) {

    private val logger = LoggerFactory.getLogger(ArticleService::class.java)

    @Transactional
    fun create(username: String, command: CreateArticleCommand): ArticleDetails {
        val author = userReader.getByUsername(username)
        val authorId = requireNotNull(author.id)
        val category = categoryReader.getById(command.categoryId)
        val tags = tagReader.getAllByIds(command.tagIds)
        val article = articleRepository.saveAndFlush(
            Article(
                title = command.title.trim(),
                content = command.content.trim(),
                authorId = authorId,
                categoryId = command.categoryId,
                tagIds = command.tagIds,
            ).toEntity(),
        ).toDomain()
        logger.info("Article created: id={}, authorId={}", article.id, article.authorId)
        return article.toDetails(author, category, tags)
    }

    @Transactional(readOnly = true)
    fun list(filter: ArticleFilter): List<ArticleDetails> {
        return articleRepository.findAll()
            .asSequence()
            .map { it.toDomain() }
            .filter { article ->
                filter.search == null ||
                    article.title.contains(filter.search, ignoreCase = true) ||
                    article.content.contains(filter.search, ignoreCase = true)
            }
            .filter { article ->
                filter.categoryId == null || article.categoryId == filter.categoryId
            }
            .filter { article ->
                filter.tagIds.isEmpty() || article.tagIds.any { it in filter.tagIds }
            }
            .sortedByDescending { it.createdAt }
            .map { getDetails(it) }
            .toList()
    }

    @Transactional(readOnly = true)
    fun get(id: Long): ArticleDetails {
        return getDetails(findArticle(id))
    }

    @Transactional(readOnly = true)
    fun listMine(username: String): List<ArticleDetails> {
        val user = userReader.getByUsername(username)
        return articleRepository.findAllByAuthorIdOrderByCreatedAtDesc(requireNotNull(user.id))
            .map { getDetails(it.toDomain()) }
    }

    @Transactional
    fun update(id: Long, username: String, command: UpdateArticleCommand): ArticleDetails {
        val requester = userReader.getByUsername(username)
        val article = findArticle(id)
        val updated = article.update(
            requesterId = requireNotNull(requester.id),
            newTitle = command.title.trim(),
            newContent = command.content.trim(),
            newCategoryId = command.categoryId,
            newTagIds = command.tagIds,
            expectedVersion = command.version,
        )
        val category = categoryReader.getById(command.categoryId)
        val tags = tagReader.getAllByIds(command.tagIds)
        val saved = articleRepository.saveAndFlush(updated.toEntity()).toDomain()
        logger.info("Article updated: id={}, authorId={}", saved.id, saved.authorId)
        return saved.toDetails(requester, category, tags)
    }

    private fun findArticle(id: Long): Article {
        return articleRepository.findByIdOrNull(id)?.toDomain() ?: throw ArticleNotFoundException(id)
    }

    private fun getDetails(article: Article): ArticleDetails {
        val author = userReader.getById(article.authorId)
        val category = categoryReader.getById(article.categoryId)
        val tags = tagReader.getAllByIds(article.tagIds)
        return article.toDetails(author, category, tags)
    }
}
