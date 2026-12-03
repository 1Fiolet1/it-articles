package ru.seleznev.catalog.statistics

import com.google.protobuf.InvalidProtocolBufferException
import org.apache.kafka.clients.admin.NewTopic
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.TopicBuilder
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.util.backoff.FixedBackOff

@Configuration
class KafkaConfig {
    @Bean
    fun articleTagsTopic(
        @Value("\${events.article-tags-topic}") topic: String,
    ): NewTopic =
        TopicBuilder
            .name(topic)
            .partitions(1)
            .replicas(1)
            .build()

    @Bean
    fun kafkaErrorHandler(): DefaultErrorHandler =
        DefaultErrorHandler(FixedBackOff(1_000L, FixedBackOff.UNLIMITED_ATTEMPTS)).apply {
            addNotRetryableExceptions(InvalidProtocolBufferException::class.java, IllegalArgumentException::class.java)
        }
}
