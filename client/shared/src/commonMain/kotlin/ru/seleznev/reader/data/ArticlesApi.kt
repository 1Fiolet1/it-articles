package ru.seleznev.reader.data

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.basicAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json

internal class ApiFailure(val status: Int) : Exception()

internal fun HttpClientConfig<*>.configureArticlesClient() {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    install(HttpTimeout) {
        connectTimeoutMillis = 4_000
        requestTimeoutMillis = 12_000
    }
}

internal class ArticlesApi(
    private val http: HttpClient,
    baseUrl: String,
) {
    private val root = baseUrl.trimEnd('/')

    suspend fun articles(filters: Filters = Filters()): List<Article> =
        http.get("$root/api/articles") {
            if (filters.search.isNotBlank()) parameter("search", filters.search.trim())
            filters.category?.let { parameter("categoryId", it.id) }
            if (filters.tags.isNotEmpty()) parameter("tagIds", filters.tags.joinToString(",") { it.id.toString() })
        }.read()

    suspend fun topRated(): List<RankedArticle> = http.get("$root/api/articles/top-rated").read()

    suspend fun article(id: Long): Article = http.get("$root/api/articles/$id").read()

    suspend fun feedback(id: Long, credentials: Credentials?): ArticleFeedback =
        http.get("$root/api/articles/$id/feedback") {
            credentials?.let { authorize(it) }
        }.read()

    suspend fun rate(id: Long, credentials: Credentials, stars: Int): RatingSummary =
        http.put("$root/api/articles/$id/feedback/rating") {
            authorize(credentials)
            contentType(ContentType.Application.Json)
            setBody(RatingPayload(stars))
        }.read()

    suspend fun comment(id: Long, credentials: Credentials, body: String): ArticleComment =
        http.post("$root/api/articles/$id/feedback/comments") {
            authorize(credentials)
            contentType(ContentType.Application.Json)
            setBody(CommentPayload(body))
        }.read()

    suspend fun catalog(): Catalog = coroutineScope {
        val categories = async { http.get("$root/api/categories").read<List<Label>>() }
        val tags = async { http.get("$root/api/tags").read<List<Label>>() }
        Catalog(categories.await(), tags.await())
    }

    suspend fun mine(credentials: Credentials): List<Article> =
        http.get("$root/api/me/articles") { authorize(credentials) }.read()

    suspend fun register(credentials: Credentials) {
        http.post("$root/api/users/register") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }.checkStatus()
    }

    suspend fun publish(credentials: Credentials, payload: ArticlePayload): Article =
        http.post("$root/api/articles") {
            authorize(credentials)
            contentType(ContentType.Application.Json)
            setBody(payload)
        }.read()

    suspend fun update(id: Long, credentials: Credentials, payload: ArticlePayload): Article =
        http.put("$root/api/articles/$id") {
            authorize(credentials)
            contentType(ContentType.Application.Json)
            setBody(payload)
        }.read()

    private fun HttpRequestBuilder.authorize(credentials: Credentials) {
        basicAuth(credentials.username, credentials.password)
    }

    private fun HttpResponse.checkStatus() {
        if (!status.isSuccess()) throw ApiFailure(status.value)
    }

    private suspend inline fun <reified T> HttpResponse.read(): T {
        checkStatus()
        return body()
    }
}

internal suspend fun <T> load(block: suspend () -> T): Load<T> =
    try {
        Load.Data(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Load.Failed(messageFor(error))
    }

internal fun messageFor(error: Exception, registering: Boolean = false): String =
    when ((error as? ApiFailure)?.status) {
        400 -> "Проверьте заполненные поля и попробуйте ещё раз."
        401 -> "Проверьте логин и пароль."
        403 -> "Изменить статью может только её автор."
        404 -> "Запрошенные данные больше недоступны."
        409 -> if (registering) "Такой логин уже занят." else "Статья изменилась. Загрузите актуальную версию."
        502, 503, 504 -> "Сервис временно недоступен. Попробуйте ещё раз."
        else -> "Не удалось получить ответ от сервера. Проверьте подключение и повторите."
    }
