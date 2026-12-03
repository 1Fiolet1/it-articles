package ru.seleznev.catalog.services

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.mock
import ru.seleznev.catalog.domain.Tag
import ru.seleznev.catalog.entities.TagEntity
import ru.seleznev.catalog.exceptions.TagNotFoundException
import ru.seleznev.catalog.springdata.SpringDataTagRepository

class TagServiceTest {

    private val repository = mock(SpringDataTagRepository::class.java)
    private val service = TagService(repository)

    @Test
    fun `all requested tags are returned`() {
        val kotlinTag = TagEntity(id = 1, name = "Kotlin", slug = "kotlin")
        val springTag = TagEntity(id = 2, name = "Spring", slug = "spring")
        doReturn(listOf(springTag, kotlinTag)).`when`(repository).findAllById(setOf(1L, 2L))

        val result = service.getAllByIds(setOf(1, 2))

        assertEquals(
            listOf(
                Tag(id = 1, name = "Kotlin", slug = "kotlin"),
                Tag(id = 2, name = "Spring", slug = "spring"),
            ),
            result,
        )
    }

    @Test
    fun `missing requested tag is rejected`() {
        val kotlinTag = TagEntity(id = 1, name = "Kotlin", slug = "kotlin")
        doReturn(listOf(kotlinTag)).`when`(repository).findAllById(setOf(1L, 2L))

        assertFailsWith<TagNotFoundException> {
            service.getAllByIds(setOf(1, 2))
        }
    }
}
