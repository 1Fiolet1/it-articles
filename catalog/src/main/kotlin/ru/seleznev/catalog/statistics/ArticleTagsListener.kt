package ru.seleznev.catalog.statistics

import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import ru.seleznev.contracts.ArticleTagsChanged

@Component
class ArticleTagsListener(
    private val statistics: TagStatistics,
) {
    @KafkaListener(topics = ["\${events.article-tags-topic}"])
    fun onArticleTagsChanged(payload: ByteArray) {
        statistics.replaceTags(ArticleTagsChanged.parseFrom(payload))
    }
}
