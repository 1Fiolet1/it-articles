package ru.seleznev.feedback

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.seleznev.articles.exceptions.ArticleNotFoundException

@Service
class ArticleFeedbackService(
    private val jdbc: JdbcTemplate,
) {
    private val mapComment =
        RowMapper { row, _ ->
            ArticleComment(
                id = row.getLong("id"),
                username = row.getString("username"),
                body = row.getString("body"),
                createdAt = row.getTimestamp("created_at").toInstant(),
            )
        }

    @Transactional(readOnly = true)
    fun get(
        articleId: Long,
        username: String?,
    ): ArticleFeedback {
        requireArticle(articleId)
        val comments =
            jdbc.query(
                """
                SELECT id, username, body, created_at
                FROM article_comments WHERE article_id = ? ORDER BY id DESC
                """.trimIndent(),
                mapComment,
                articleId,
            )
        return ArticleFeedback(rating(articleId, username), comments)
    }

    @Transactional
    fun rate(
        articleId: Long,
        username: String,
        stars: Int,
    ): RatingSummary {
        requireArticle(articleId)
        jdbc.update(
            """
            INSERT INTO article_ratings (article_id, username, stars) VALUES (?, ?, ?)
            ON CONFLICT (article_id, username) DO UPDATE SET stars = EXCLUDED.stars
            """.trimIndent(),
            articleId,
            username,
            stars,
        )
        return rating(articleId, username)
    }

    @Transactional
    fun comment(
        articleId: Long,
        username: String,
        body: String,
    ): ArticleComment {
        requireArticle(articleId)
        return checkNotNull(
            jdbc.queryForObject(
                """
                INSERT INTO article_comments (article_id, username, body) VALUES (?, ?, ?)
                RETURNING id, username, body, created_at
                """.trimIndent(),
                mapComment,
                articleId,
                username,
                body,
            ),
        )
    }

    private fun rating(
        articleId: Long,
        username: String?,
    ): RatingSummary =
        checkNotNull(
            jdbc.queryForObject(
                """
                SELECT AVG(stars) AS average, COUNT(*) AS count,
                       MAX(CASE WHEN username = ? THEN stars END) AS my_rating
                FROM article_ratings
                WHERE article_id = ?
                """.trimIndent(),
                { row, _ ->
                    RatingSummary(
                        average = row.getBigDecimal("average")?.toDouble(),
                        count = row.getLong("count"),
                        myRating = row.getObject("my_rating", Int::class.javaObjectType),
                    )
                },
                username,
                articleId,
            ),
        )

    private fun requireArticle(articleId: Long) {
        val exists = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM articles WHERE id = ?)", Boolean::class.java, articleId)
        if (exists != true) throw ArticleNotFoundException(articleId)
    }
}
