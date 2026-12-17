package ru.seleznev.feedback

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.security.Principal
import java.time.Instant

@RestController
@RequestMapping("/api/articles")
class ArticleFeedbackController(
    private val feedback: ArticleFeedbackService,
) {
    @GetMapping("/top-rated")
    fun topRated(): List<RankedArticle> = feedback.topRated()

    @GetMapping("/{id}/feedback")
    fun get(
        @PathVariable id: Long,
        principal: Principal?,
    ): ArticleFeedback = feedback.get(id, principal?.name)

    @PutMapping("/{id}/feedback/rating")
    fun rate(
        @PathVariable id: Long,
        principal: Principal,
        @Valid @RequestBody request: RatingRequest,
    ): RatingSummary = feedback.rate(id, principal.name, request.stars)

    @PostMapping("/{id}/feedback/comments")
    @ResponseStatus(HttpStatus.CREATED)
    fun comment(
        @PathVariable id: Long,
        principal: Principal,
        @Valid @RequestBody request: CommentRequest,
    ): ArticleComment = feedback.comment(id, principal.name, request.body.trim())
}

data class RatingRequest(
    @field:Min(1) @field:Max(5) val stars: Int,
)

data class CommentRequest(
    @field:NotBlank @field:Size(max = 1000) val body: String,
)

data class ArticleFeedback(
    val rating: RatingSummary,
    val comments: List<ArticleComment>,
)

data class RatingSummary(
    val average: Double?,
    val count: Long,
    val myRating: Int?,
)

data class RankedArticle(
    val articleId: Long,
    val average: Double,
    val count: Long,
)

data class ArticleComment(
    val id: Long,
    val username: String,
    val body: String,
    val createdAt: Instant,
    val authorRating: Int?,
)
