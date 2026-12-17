package ru.seleznev.reader.data

internal data class Draft(
    val title: String = "",
    val content: String = "",
    val category: Label? = null,
    val tags: Set<Label> = emptySet(),
    val id: Long? = null,
    val version: Long? = null,
) {
    fun problems(): DraftProblems = DraftProblems(
        title = if (title.trim().length !in 3..200) "От 3 до 200 символов." else null,
        content = if (content.trim().length < 10) "Добавьте хотя бы 10 символов." else null,
        category = if (category == null) "Выберите категорию." else null,
        tags = if (tags.size !in 1..20) "Выберите от 1 до 20 тегов." else null,
    )

    fun payload(): ArticlePayload = ArticlePayload(
        title.trim(),
        content.trim(),
        requireNotNull(category).id,
        tags.map { it.id }.toSet(),
        version,
    )

    companion object {
        fun from(article: Article): Draft = Draft(
            article.title, article.content, article.category, article.tags.toSet(), article.id, article.version,
        )
    }
}

internal data class DraftProblems(
    val title: String?,
    val content: String?,
    val category: String?,
    val tags: String?,
) {
    val hasErrors: Boolean get() = listOf(title, content, category, tags).any { it != null }
}
