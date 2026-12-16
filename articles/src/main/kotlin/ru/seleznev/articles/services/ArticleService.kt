package ru.seleznev.articles.services

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import ru.seleznev.articles.domain.Article
import ru.seleznev.articles.exceptions.ArticleNotFoundException
import ru.seleznev.articles.mappers.toDetails
import ru.seleznev.articles.mappers.toDomain
import ru.seleznev.articles.services.commands.CreateArticleCommand
import ru.seleznev.articles.services.commands.UpdateArticleCommand
import ru.seleznev.articles.services.models.ArticleDetails
import ru.seleznev.articles.services.models.ArticleFilter
import ru.seleznev.articles.springdata.SpringDataArticleRepository

@Service
class ArticleService(
    private val articleRepository: SpringDataArticleRepository,
    private val directory: ArticleDirectory,
    private val store: ArticleStore,
) {
    private val logger = LoggerFactory.getLogger(ArticleService::class.java)

    fun create(
        username: String,
        command: CreateArticleCommand,
    ): ArticleDetails {
        val (author, labels) =
            runBlocking {
                val author = async { directory.findAuthor(username) }
                val labels = async { directory.resolveLabels(command.categoryId, command.tagIds) }
                author.await() to labels.await()
            }
        val article =
            store.save(
                Article(
                    title = command.title.trim(),
                    content = command.content.trim(),
                    authorId = author.id,
                    categoryId = command.categoryId,
                    tagIds = command.tagIds,
                ),
            )
        logger.info("Article created: id={}, authorId={}", article.id, article.authorId)
        return article.toDetails(author, labels)
    }

    fun list(filter: ArticleFilter): List<ArticleDetails> {
        val articles =
            articleRepository
                .findAll()
                .asSequence()
                .map { it.toDomain() }
                .filter { article ->
                    filter.search == null ||
                        article.title.contains(filter.search, ignoreCase = true) ||
                        article.content.contains(filter.search, ignoreCase = true)
                }.filter { article ->
                    filter.categoryId == null || article.categoryId == filter.categoryId
                }.filter { article ->
                    filter.tagIds.isEmpty() || article.tagIds.any { it in filter.tagIds }
                }.sortedByDescending { it.createdAt }
                .toList()
        return enrichAll(articles)
    }

    fun get(id: Long): ArticleDetails {
        val article = findArticle(id)
        return runBlocking { getDetails(article) }
    }

    fun listMine(username: String): List<ArticleDetails> {
        val user = runBlocking { directory.findAuthor(username) }
        val articles = articleRepository.findAllByAuthorIdOrderByCreatedAtDesc(user.id).map { it.toDomain() }
        return runBlocking {
            articles.chunked(8).flatMap { batch ->
                batch
                    .map { article ->
                        async { article.toDetails(user, directory.resolveLabels(article.categoryId, article.tagIds)) }
                    }.awaitAll()
            }
        }
    }

    fun update(
        id: Long,
        username: String,
        command: UpdateArticleCommand,
    ): ArticleDetails {
        val requester = runBlocking { directory.findAuthor(username) }
        val article = findArticle(id)
        val updated =
            article.update(
                requesterId = requester.id,
                newTitle = command.title.trim(),
                newContent = command.content.trim(),
                newCategoryId = command.categoryId,
                newTagIds = command.tagIds,
                expectedVersion = command.version,
            )
        val labels = runBlocking { directory.resolveLabels(command.categoryId, command.tagIds) }
        val saved = store.save(updated)
        logger.info("Article updated: id={}, authorId={}", saved.id, saved.authorId)
        return saved.toDetails(requester, labels)
    }

    private fun findArticle(id: Long): Article = articleRepository.findByIdOrNull(id)?.toDomain() ?: throw ArticleNotFoundException(id)

    private fun enrichAll(articles: List<Article>): List<ArticleDetails> =
        runBlocking {
            articles.chunked(8).flatMap { batch ->
                batch.map { article -> async { getDetails(article) } }.awaitAll()
            }
        }

    private suspend fun getDetails(article: Article): ArticleDetails =
        coroutineScope {
            val author = async { directory.findAuthor(article.authorId) }
            val labels = async { directory.resolveLabels(article.categoryId, article.tagIds) }
            article.toDetails(author.await(), labels.await())
        }
}
