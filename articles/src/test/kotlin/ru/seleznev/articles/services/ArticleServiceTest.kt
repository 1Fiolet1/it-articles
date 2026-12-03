package ru.seleznev.articles.services

import java.time.Instant
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.mockito.Answers
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.mock
import org.mockito.stubbing.Answer
import ru.seleznev.articles.entities.ArticleEntity
import ru.seleznev.articles.exceptions.ArticleAccessDeniedException
import ru.seleznev.articles.exceptions.ArticleVersionConflictException
import ru.seleznev.articles.services.commands.CreateArticleCommand
import ru.seleznev.articles.services.commands.UpdateArticleCommand
import ru.seleznev.articles.services.models.ArticleFilter
import ru.seleznev.articles.springdata.SpringDataArticleRepository
import ru.seleznev.catalog.application.CategoryReader
import ru.seleznev.catalog.application.TagReader
import ru.seleznev.catalog.domain.Category
import ru.seleznev.catalog.domain.Tag
import ru.seleznev.users.application.UserReader
import ru.seleznev.users.domain.User

class ArticleServiceTest {

    private val alice = User(id = 1, username = "alice", passwordHash = "hash")
    private val bob = User(id = 2, username = "bob", passwordHash = "hash")
    private val category = Category(id = 10, name = "Backend", slug = "backend")
    private val tag = Tag(id = 20, name = "Kotlin", slug = "kotlin")
    private val userReader = mock(UserReader::class.java)
    private val categoryReader = mock(CategoryReader::class.java)
    private val tagReader = mock(TagReader::class.java)
    private var savedArticle: ArticleEntity? = null
    private val repository = mock(
        SpringDataArticleRepository::class.java,
        Answer { invocation ->
            if (invocation.method.name == "saveAndFlush") {
                val article = invocation.getArgument<ArticleEntity>(0)
                savedArticle = article
                article.id = 100L
                article
            } else {
                Answers.RETURNS_DEFAULTS.answer(invocation)
            }
        },
    )
    private val service = ArticleService(repository, userReader, categoryReader, tagReader)

    @Test
    fun `authenticated user becomes article author`() {
        doReturn(alice).`when`(userReader).getByUsername("alice")
        doReturn(category).`when`(categoryReader).getById(10)
        doReturn(listOf(tag)).`when`(tagReader).getAllByIds(setOf(20))

        val created = service.create(
            username = "alice",
            command = CreateArticleCommand(
                title = "  Kotlin and Spring  ",
                content = "  Meaningful article content  ",
                categoryId = 10,
                tagIds = setOf(20),
            ),
        )

        assertEquals(1, savedArticle?.authorId)
        assertEquals("Kotlin and Spring", savedArticle?.title)
        assertEquals("Meaningful article content", savedArticle?.content)
        assertEquals(setOf(20L), savedArticle?.tagIds?.toSet())
        assertEquals(1, created.authorId)
        assertEquals("alice", created.authorUsername)
        assertEquals("Backend", created.categoryName)
    }

    @Test
    fun `article list combines search and filters and returns newest first`() {
        val older = ArticleEntity(
            id = 100,
            title = "Spring tips",
            content = "Using Kotlin with Spring",
            authorId = 1,
            categoryId = 10,
            tagIds = mutableSetOf(20),
            createdAt = Instant.parse("2026-10-01T10:00:00Z"),
        )
        val newer = ArticleEntity(
            id = 101,
            title = "Kotlin tips",
            authorId = 1,
            categoryId = 10,
            tagIds = mutableSetOf(21),
            createdAt = Instant.parse("2026-10-02T10:00:00Z"),
        )
        val wrongCategory = ArticleEntity(
            id = 102, title = "Kotlin", categoryId = 11, tagIds = mutableSetOf(20),
        )
        val wrongTag = ArticleEntity(
            id = 103, title = "Kotlin", categoryId = 10, tagIds = mutableSetOf(22),
        )
        val wrongSearch = ArticleEntity(
            id = 104, title = "Java", categoryId = 10, tagIds = mutableSetOf(20),
        )
        doReturn(listOf(older, newer, wrongCategory, wrongTag, wrongSearch)).`when`(repository).findAll()
        doReturn(alice).`when`(userReader).getById(1)
        doReturn(category).`when`(categoryReader).getById(10)
        doReturn(listOf(tag)).`when`(tagReader).getAllByIds(setOf(20))
        doReturn(listOf(Tag(id = 21, name = "Spring", slug = "spring")))
            .`when`(tagReader).getAllByIds(setOf(21))

        val result = service.list(ArticleFilter(search = "KOTLIN", categoryId = 10, tagIds = setOf(20, 21)))

        assertEquals(listOf(101L, 100L), result.map { it.id })
    }

    @Test
    fun `user cannot update another author's article`() {
        val article = ArticleEntity(
            id = 100,
            title = "Original title",
            content = "Meaningful article content",
            authorId = 1,
            categoryId = 10,
            tagIds = mutableSetOf(20),
        )
        doReturn(bob).`when`(userReader).getByUsername("bob")
        doReturn(Optional.of(article)).`when`(repository).findById(100)

        assertFailsWith<ArticleAccessDeniedException> {
            service.update(
                id = 100,
                username = "bob",
                command = UpdateArticleCommand(
                    title = "Changed title",
                    content = "Changed article content",
                    categoryId = 10,
                    tagIds = setOf(20),
                    version = 0,
                ),
            )
        }

        assertEquals(null, savedArticle)
    }

    @Test
    fun `stale article version is rejected`() {
        val article = ArticleEntity(
            id = 100,
            title = "Original title",
            content = "Meaningful article content",
            authorId = 1,
            categoryId = 10,
            tagIds = mutableSetOf(20),
            version = 0,
        )
        doReturn(alice).`when`(userReader).getByUsername("alice")
        doReturn(Optional.of(article)).`when`(repository).findById(100)

        assertFailsWith<ArticleVersionConflictException> {
            service.update(
                id = 100,
                username = "alice",
                command = UpdateArticleCommand(
                    title = "Changed title",
                    content = "Changed article content",
                    categoryId = 10,
                    tagIds = setOf(20),
                    version = 99,
                ),
            )
        }

        assertEquals(null, savedArticle)
    }
}
