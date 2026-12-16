package ru.seleznev.grpc

import com.google.protobuf.Empty
import io.grpc.ManagedChannelBuilder
import jakarta.annotation.PreDestroy
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import ru.seleznev.contracts.ArticleLabelIds
import ru.seleznev.contracts.ArticleLabels
import ru.seleznev.contracts.CatalogServiceGrpcKt
import ru.seleznev.contracts.CategoryInfo
import ru.seleznev.contracts.PopularTag
import ru.seleznev.contracts.TagInfo
import java.util.concurrent.TimeUnit

@Component
class CatalogClient(
    @Value("\${grpc.catalog-target}") target: String,
    private val calls: RpcCalls,
) {
    private val channel =
        ManagedChannelBuilder
            .forTarget(target)
            .usePlaintext()
            .disableRetry()
            .build()
    private val stub = CatalogServiceGrpcKt.CatalogServiceCoroutineStub(channel)

    suspend fun categories(): List<CategoryInfo> =
        calls.call("catalog") { timeout ->
            stub.withDeadlineAfter(timeout, TimeUnit.MILLISECONDS).listCategories(Empty.getDefaultInstance()).categoriesList
        }

    suspend fun tags(): List<TagInfo> =
        calls.call("catalog") { timeout ->
            stub.withDeadlineAfter(timeout, TimeUnit.MILLISECONDS).listTags(Empty.getDefaultInstance()).tagsList
        }

    suspend fun popularTags(): List<PopularTag> =
        calls.call("catalog") { timeout ->
            stub.withDeadlineAfter(timeout, TimeUnit.MILLISECONDS).listPopularTags(Empty.getDefaultInstance()).tagsList
        }

    suspend fun resolveLabels(
        categoryId: Long,
        tagIds: Set<Long>,
    ): ArticleLabels =
        calls.call("catalog") { timeout ->
            val request =
                ArticleLabelIds
                    .newBuilder()
                    .setCategoryId(categoryId)
                    .addAllTagIds(tagIds)
                    .build()
            stub.withDeadlineAfter(timeout, TimeUnit.MILLISECONDS).resolveArticleLabels(request)
        }

    @PreDestroy
    fun close() {
        channel.shutdown()
        if (!channel.awaitTermination(5, TimeUnit.SECONDS)) {
            channel.shutdownNow()
        }
    }
}
