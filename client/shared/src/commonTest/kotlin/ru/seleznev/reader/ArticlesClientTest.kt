package ru.seleznev.reader

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import ru.seleznev.reader.data.ApiFailure
import ru.seleznev.reader.data.ArticlePayload
import ru.seleznev.reader.data.ArticlesApi
import ru.seleznev.reader.data.Credentials
import ru.seleznev.reader.data.Draft
import ru.seleznev.reader.data.Filters
import ru.seleznev.reader.data.Label
import ru.seleznev.reader.data.configureArticlesClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArticlesClientTest {
    @Test
    fun sendsSearchAndFiltersWithTheBackendQueryNames() = runTest {
        val engine = MockEngine { request ->
            assertEquals("/api/articles", request.url.encodedPath)
            assertEquals("Kotlin & Java", request.url.parameters["search"])
            assertEquals("4", request.url.parameters["categoryId"])
            assertEquals("1,2", request.url.parameters["tagIds"])
            assertNull(request.headers[HttpHeaders.Authorization])
            respond("[]", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        HttpClient(engine) { configureArticlesClient() }.use { http ->
            val api = ArticlesApi(http, "http://demo.local:8080/")
            assertTrue(api.articles(Filters("Kotlin & Java", Label(4, "Backend"), setOf(Label(1, "Kotlin"), Label(2, "Java")))).isEmpty())
        }
    }

    @Test
    fun sendsBasicAuthAndSurfacesConflictWithoutRetryingTheWrite() = runTest {
        var requests = 0
        val engine = MockEngine { request ->
            requests++
            assertEquals(HttpMethod.Put, request.method)
            assertEquals("/api/articles/12", request.url.encodedPath)
            assertEquals("Basic dXNlcjpwYXNzd29yZA==", request.headers[HttpHeaders.Authorization])
            respond("", HttpStatusCode.Conflict)
        }
        HttpClient(engine) { configureArticlesClient() }.use { http ->
            val api = ArticlesApi(http, "http://demo.local")
            val error = assertFailsWith<ApiFailure> {
                api.update(12, Credentials("user", "password"), ArticlePayload("Kotlin", "Some draft text", 4, setOf(1), 2))
            }
            assertEquals(409, error.status)
            assertEquals(1, requests)
        }
    }

    @Test
    fun draftValidatesRequiredFieldsAndCarriesVersionOnEdit() {
        assertTrue(Draft().problems().hasErrors)
        val valid = Draft(" Kotlin ", "  A test article  ", Label(4, "Backend"), setOf(Label(1, "Kotlin")), 12L, 3L)
        assertFalse(valid.problems().hasErrors)
        val payload = valid.payload()
        assertEquals("Kotlin", payload.title)
        assertEquals("A test article", payload.content)
        assertEquals(3L, payload.version)
        assertEquals(setOf(1L), payload.tagIds)
    }
}
