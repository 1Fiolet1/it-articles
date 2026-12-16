package ru.seleznev.dto

data class PopularTagResponse(
    val id: Long,
    val name: String,
    val slug: String,
    val articleCount: Long,
)
