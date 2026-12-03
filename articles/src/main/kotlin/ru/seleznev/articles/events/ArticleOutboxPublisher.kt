package ru.seleznev.articles.events

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.concurrent.TimeUnit

@Component
class ArticleOutboxPublisher(
    private val jdbc: JdbcTemplate,
    private val kafka: KafkaTemplate<String, ByteArray>,
    @param:Value("\${events.article-tags-topic}") private val topic: String,
) {
    private val logger = LoggerFactory.getLogger(ArticleOutboxPublisher::class.java)

    @Scheduled(fixedDelayString = "\${events.publisher-delay-ms:1000}")
    @Transactional
    fun publishNext() {
        val event =
            jdbc
                .query(
                    """
                    SELECT id, article_id, payload FROM article_outbox
                    WHERE sent_at IS NULL ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED
                    """.trimIndent(),
                ) { row, _ -> PendingEvent(row.getLong("id"), row.getLong("article_id"), row.getBytes("payload")) }
                .firstOrNull() ?: return

        try {
            kafka.send(topic, event.articleId.toString(), event.payload).get(4, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            return
        } catch (exception: Exception) {
            logger.warn("Outbox event {} will be retried: {}", event.id, exception.javaClass.simpleName)
            return
        }

        jdbc.update("UPDATE article_outbox SET sent_at = CURRENT_TIMESTAMP WHERE id = ?", event.id)
    }

    private data class PendingEvent(
        val id: Long,
        val articleId: Long,
        val payload: ByteArray,
    )
}
