package ru.seleznev.reader.data

import kotlinx.serialization.Serializable

@Serializable
internal data class Label(
    val id: Long,
    val name: String,
)

@Serializable
internal data class Author(
    val id: Long,
    val username: String,
)

@Serializable
internal data class Article(
    val id: Long,
    val title: String,
    val content: String,
    val author: Author,
    val category: Label,
    val tags: List<Label>,
    val createdAt: String,
    val version: Long,
)

@Serializable
internal data class Credentials(
    val username: String,
    val password: String,
)

@Serializable
internal data class ArticlePayload(
    val title: String,
    val content: String,
    val categoryId: Long,
    val tagIds: Set<Long>,
    val version: Long? = null,
)

internal data class Filters(
    val search: String = "",
    val category: Label? = null,
    val tags: Set<Label> = emptySet(),
)

internal data class Catalog(
    val categories: List<Label>,
    val tags: List<Label>,
)

internal sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Data<T>(val value: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}

@Serializable
internal data class ArticleFeedback(val rating: RatingSummary, val comments: List<ArticleComment>)

@Serializable
internal data class RatingSummary(val average: Double?, val count: Long, val myRating: Int? = null)

@Serializable
internal data class RankedArticle(val articleId: Long, val average: Double, val count: Long)

@Serializable
internal data class ArticleComment(
    val id: Long,
    val username: String,
    val body: String,
    val createdAt: String,
    val authorRating: Int? = null,
)

@Serializable
internal data class RatingPayload(val stars: Int)

@Serializable
internal data class CommentPayload(val body: String)
