package ru.seleznev.articles.services

import org.mockito.Answers
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.mock
import org.mockito.stubbing.Answer
import ru.seleznev.articles.domain.Article
import ru.seleznev.articles.entities.ArticleEntity
import ru.seleznev.articles.exceptions.ArticleAccessDeniedException
import ru.seleznev.articles.exceptions.ArticleVersionConflictException
import ru.seleznev.articles.services.commands.CreateArticleCommand
import ru.seleznev.articles.services.commands.UpdateArticleCommand
import ru.seleznev.articles.services.models.ArticleFilter
import ru.seleznev.articles.springdata.SpringDataArticleRepository
import ru.seleznev.contracts.ArticleLabels
import ru.seleznev.contracts.CategoryInfo
import ru.seleznev.contracts.TagInfo
import ru.seleznev.contracts.UserProfile
import java.time.Instant
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ArticleServiceTest {
    private val repository = mock(SpringDataArticleRepository::class.java)
    private var savedArticle: Article? = null
    private var catalogAvailable = true
    private val directory =
        object : ArticleDirectory {
            override suspend fun findAuthor(username: String): UserProfile =
                UserProfile
                    .newBuilder()
                    .setId(if (username == "alice") 1 else 2)
                    .setUsername(username)
                    .build()

            override suspend fun findAuthor(id: Long): UserProfile = findAuthor(if (id == 1L) "alice" else "bob")

            override suspend fun resolveLabels(
                categoryId: Long,
                tagIds: Set<Long>,
            ): ArticleLabels {
                check(catalogAvailable) { "Catalog unavailable" }
                val category =
                    CategoryInfo
                        .newBuilder()
                        .setId(categoryId)
                        .setName("Backend")
                        .build()
                val tags =
                    tagIds.map {
                        TagInfo
                            .newBuilder()
                            .setId(it)
                            .setName("Tag $it")
                            .build()
                    }
                return ArticleLabels
                    .newBuilder()
                    .setCategory(category)
                    .addAllTags(tags)
                    .build()
            }
        }
    private val store =
        mock(
            ArticleStore::class.java,
            Answer { invocation ->
                if (invocation.method.name == "save") {
                    val article = invocation.getArgument<Article>(0)
                    savedArticle = article
                    article.copy(id = article.id ?: 100L)
                } else {
                    Answers.RETURNS_DEFAULTS.answer(invocation)
                }
            },
        )
    private val service = ArticleService(repository, directory, store)

    @Test
    fun `authenticated user becomes article author`() {
        val result = service.create("alice", createCommand())

        assertEquals(1L, savedArticle?.authorId)
        assertEquals("Kotlin and Spring", savedArticle?.title)
        assertEquals("Meaningful article content", savedArticle?.content)
        assertEquals(setOf(20L), savedArticle?.tagIds)
        assertEquals("alice", result.authorUsername)
        assertEquals("Backend", result.categoryName)
    }

    @Test
    fun `catalog failure prevents article creation`() {
        catalogAvailable = false

        assertFailsWith<IllegalStateException> {
            service.create("alice", createCommand())
        }
        assertNull(savedArticle)
    }

    @Test
    fun `user cannot update another author's article`() {
        doReturn(Optional.of(article(100))).`when`(repository).findById(100L)

        assertFailsWith<ArticleAccessDeniedException> {
            service.update(100, "bob", updateCommand(version = 0))
        }
        assertNull(savedArticle)
    }

    @Test
    fun `stale article version is rejected`() {
        doReturn(Optional.of(article(100))).`when`(repository).findById(100L)

        assertFailsWith<ArticleVersionConflictException> {
            service.update(100, "alice", updateCommand(version = 99))
        }
        assertNull(savedArticle)
    }

    @Test
    fun `article list combines search and filters and returns newest first`() {
        val older =
            article(100).apply {
                title = "Spring tips"
                content = "Using Kotlin with Spring"
                tagIds = mutableSetOf(20L, 21L)
            }
        val newer =
            article(101).apply {
                title = "Kotlin tips"
                tagIds = mutableSetOf(20L, 21L, 22L)
            }
        val wrongCategory =
            article(102).apply {
                categoryId = 11
                tagIds = mutableSetOf(20L, 21L)
            }
        val partialTagMatch = article(103)
        val wrongSearch =
            article(104).apply {
                title = "Java"
                tagIds = mutableSetOf(20L, 21L)
            }
        doReturn(listOf(older, newer, wrongCategory, partialTagMatch, wrongSearch)).`when`(repository).findAll()

        val result = service.list(ArticleFilter(search = "KOTLIN", categoryId = 10, tagIds = setOf(20, 21)))

        assertEquals(listOf(101L, 100L), result.map { it.id })
    }

    private fun article(id: Long): ArticleEntity =
        ArticleEntity(
            id = id,
            title = "Kotlin",
            content = "Meaningful article content",
            authorId = 1,
            categoryId = 10,
            tagIds = mutableSetOf(20),
            createdAt = Instant.ofEpochSecond(id),
        )

    private fun createCommand(): CreateArticleCommand =
        CreateArticleCommand("  Kotlin and Spring  ", "  Meaningful article content  ", 10, setOf(20))

    private fun updateCommand(version: Long): UpdateArticleCommand =
        UpdateArticleCommand("Changed title", "Changed article content", 10, setOf(20), version)
}
