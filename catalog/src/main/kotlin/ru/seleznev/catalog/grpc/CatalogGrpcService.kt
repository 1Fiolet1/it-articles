package ru.seleznev.catalog.grpc

import com.google.protobuf.Empty
import io.grpc.Status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service
import ru.seleznev.catalog.domain.Category
import ru.seleznev.catalog.domain.Tag
import ru.seleznev.catalog.exceptions.CategoryNotFoundException
import ru.seleznev.catalog.exceptions.TagNotFoundException
import ru.seleznev.catalog.services.CategoryService
import ru.seleznev.catalog.services.TagService
import ru.seleznev.catalog.statistics.TagStatistics
import ru.seleznev.contracts.ArticleLabelIds
import ru.seleznev.contracts.ArticleLabels
import ru.seleznev.contracts.CatalogServiceGrpcKt
import ru.seleznev.contracts.Categories
import ru.seleznev.contracts.CategoryInfo
import ru.seleznev.contracts.PopularTags
import ru.seleznev.contracts.TagInfo
import ru.seleznev.contracts.Tags

@Service
class CatalogGrpcService(
    private val categories: CategoryService,
    private val tags: TagService,
    private val statistics: TagStatistics,
) : CatalogServiceGrpcKt.CatalogServiceCoroutineImplBase() {
    override suspend fun listCategories(request: Empty): Categories =
        withContext(Dispatchers.IO) {
            Categories.newBuilder().addAllCategories(categories.list().map { it.toInfo() }).build()
        }

    override suspend fun listTags(request: Empty): Tags =
        withContext(Dispatchers.IO) {
            Tags.newBuilder().addAllTags(tags.list().map { it.toInfo() }).build()
        }

    override suspend fun resolveArticleLabels(request: ArticleLabelIds): ArticleLabels =
        withContext(Dispatchers.IO) {
            try {
                val category = categories.getById(request.categoryId)
                val articleTags = tags.getAllByIds(request.tagIdsList.toSet())
                ArticleLabels
                    .newBuilder()
                    .setCategory(category.toInfo())
                    .addAllTags(articleTags.map { it.toInfo() })
                    .build()
            } catch (exception: CategoryNotFoundException) {
                throw Status.NOT_FOUND.withDescription(exception.message).asException()
            } catch (exception: TagNotFoundException) {
                throw Status.NOT_FOUND.withDescription(exception.message).asException()
            }
        }

    override suspend fun listPopularTags(request: Empty): PopularTags =
        withContext(Dispatchers.IO) {
            PopularTags.newBuilder().addAllTags(statistics.listPopular()).build()
        }

    private fun Category.toInfo(): CategoryInfo =
        CategoryInfo
            .newBuilder()
            .setId(requireNotNull(id))
            .setName(name)
            .setSlug(slug)
            .build()

    private fun Tag.toInfo(): TagInfo =
        TagInfo
            .newBuilder()
            .setId(requireNotNull(id))
            .setName(name)
            .setSlug(slug)
            .build()
}
