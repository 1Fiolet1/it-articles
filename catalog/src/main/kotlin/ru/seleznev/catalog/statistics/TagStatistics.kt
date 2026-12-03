package ru.seleznev.catalog.statistics

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.seleznev.contracts.ArticleTagsChanged
import ru.seleznev.contracts.PopularTag
import ru.seleznev.contracts.TagInfo

@Service
class TagStatistics(
    private val jdbc: JdbcTemplate,
) {
    @Transactional
    fun replaceTags(event: ArticleTagsChanged) {
        require(event.articleId > 0 && event.version >= 0 && event.tagIdsList.all { it > 0 })
        val changed =
            jdbc.update(
                """
                INSERT INTO article_tag_snapshots(article_id, article_version)
                VALUES (?, ?)
                ON CONFLICT (article_id) DO UPDATE SET article_version = EXCLUDED.article_version
                WHERE article_tag_snapshots.article_version < EXCLUDED.article_version
                """.trimIndent(),
                event.articleId,
                event.version,
            )
        if (changed == 0) return

        jdbc.update("DELETE FROM article_tag_usage WHERE article_id = ?", event.articleId)
        event.tagIdsList.toSet().forEach { tagId ->
            jdbc.update("INSERT INTO article_tag_usage(article_id, tag_id) VALUES (?, ?)", event.articleId, tagId)
        }
    }

    @Transactional(readOnly = true)
    fun listPopular(): List<PopularTag> =
        jdbc.query(
            """
            SELECT t.id, t.name, t.slug, COUNT(u.article_id) AS article_count
            FROM tags t JOIN article_tag_usage u ON u.tag_id = t.id
            GROUP BY t.id, t.name, t.slug
            ORDER BY article_count DESC, t.name ASC
            LIMIT 10
            """.trimIndent(),
        ) { row, _ ->
            val tag =
                TagInfo
                    .newBuilder()
                    .setId(row.getLong("id"))
                    .setName(row.getString("name"))
                    .setSlug(row.getString("slug"))
                    .build()
            PopularTag
                .newBuilder()
                .setTag(tag)
                .setArticleCount(row.getLong("article_count"))
                .build()
        }
}
