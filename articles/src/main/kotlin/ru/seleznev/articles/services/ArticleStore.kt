package ru.seleznev.articles.services

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.seleznev.articles.domain.Article
import ru.seleznev.articles.mappers.toDomain
import ru.seleznev.articles.mappers.toEntity
import ru.seleznev.articles.springdata.SpringDataArticleRepository
import ru.seleznev.contracts.ArticleTagsChanged

@Service
class ArticleStore(
    private val articles: SpringDataArticleRepository,
    private val jdbc: JdbcTemplate,
) {
    @Transactional
    fun save(article: Article): Article {
        val saved = articles.saveAndFlush(article.toEntity()).toDomain()
        val event =
            ArticleTagsChanged
                .newBuilder()
                .setArticleId(requireNotNull(saved.id))
                .setVersion(saved.version)
                .addAllTagIds(saved.tagIds)
                .build()
        jdbc.update("INSERT INTO article_outbox(article_id, payload) VALUES (?, ?)", event.articleId, event.toByteArray())
        return saved
    }
}
