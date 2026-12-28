package ru.seleznev.reader.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.seleznev.reader.data.*
import kotlin.math.roundToInt

@Composable
internal fun ReaderFeedback(
    articleId: Long,
    api: ArticlesApi,
    credentials: Credentials?,
    onRated: () -> Unit,
    onLogin: () -> Unit,
) {
    var feedback by remember(articleId, credentials) { mutableStateOf<Load<ArticleFeedback>>(Load.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    var draft by remember(articleId) { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(articleId, credentials, attempt) {
        feedback = Load.Loading
        feedback = load { api.feedback(articleId, credentials) }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(color = Rule)
        when (val state = feedback) {
            Load.Loading -> Loading("Загружаем оценки и комментарии")
            is Load.Failed -> Feedback("Оценки и комментарии недоступны", state.message, "Повторить") { attempt++ }
            is Load.Data -> {
                val value = state.value
                val rating = value.rating
                Text("Оценка статьи", style = MaterialTheme.typography.titleLarge)
                val ratingLabel = rating.average?.let { average ->
                    val tenths = (average * 10).roundToInt()
                    "★ ${tenths / 10},${tenths % 10} из 5 · ${rating.count} оценок"
                } ?: "Оценок пока нет"
                Text(ratingLabel, color = SecondaryInk)
                if (credentials == null) {
                    TextButton(onClick = onLogin) { Text("Войти, чтобы оценить или прокомментировать") }
                } else {
                    Row(Modifier.selectableGroup()) {
                        for (stars in 1..5) {
                            val filled = stars <= (rating.myRating ?: 0)
                            Box(
                                Modifier.size(44.dp)
                                    .selectable(
                                        selected = rating.myRating == stars,
                                        enabled = !saving,
                                        role = Role.RadioButton,
                                    ) {
                                        if (saving) return@selectable
                                        saving = true
                                        error = null
                                        scope.launch {
                                            try {
                                                when (val result = load { api.rate(articleId, credentials, stars) }) {
                                                    is Load.Data -> {
                                                        feedback = Load.Data(
                                                            value.copy(
                                                                rating = result.value,
                                                                comments = value.comments.map { comment ->
                                                                    if (comment.username == credentials.username) {
                                                                        comment.copy(authorRating = result.value.myRating)
                                                                    } else comment
                                                                },
                                                            ),
                                                        )
                                                        onRated()
                                                    }
                                                    is Load.Failed -> error = result.message
                                                    Load.Loading -> Unit
                                                }
                                            } finally {
                                                saving = false
                                            }
                                        }
                                    }.semantics { contentDescription = "Оценка $stars из 5" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(if (filled) "★" else "☆", style = MaterialTheme.typography.headlineMedium,
                                    color = if (filled) Cobalt else SecondaryInk)
                            }
                        }
                    }
                }

                HorizontalDivider(color = Rule)
                Text("Комментарии · ${value.comments.size}", style = MaterialTheme.typography.titleLarge)
                if (credentials != null) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 1_000) draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !saving,
                        label = { Text("Ваш комментарий") },
                        minLines = 2,
                        maxLines = 5,
                    )
                    JournalButton(if (saving) "Сохраняем…" else "Отправить", {
                        if (!saving && draft.isNotBlank()) {
                            saving = true
                            error = null
                            val body = draft.trim()
                            scope.launch {
                                try {
                                    when (val result = load { api.comment(articleId, credentials, body) }) {
                                        is Load.Data -> {
                                            feedback = Load.Data(value.copy(comments = listOf(result.value) + value.comments))
                                            draft = ""
                                        }
                                        is Load.Failed -> error = result.message
                                        Load.Loading -> Unit
                                    }
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    }, enabled = !saving && draft.isNotBlank())
                }
                error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodyMedium) }
                if (value.comments.isEmpty()) {
                    Text("Комментариев пока нет", color = SecondaryInk)
                }
                value.comments.forEach { comment ->
                    Surface(color = Surface, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(comment.username, style = MaterialTheme.typography.titleMedium, color = Ink)
                            Text(comment.body, style = MaterialTheme.typography.bodyLarge, color = Ink)
                            comment.authorRating?.let { stars ->
                                Text(
                                    "★ $stars из 5",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Cobalt,
                                    modifier = Modifier.semantics { contentDescription = "Оценка автора комментария: $stars из 5" },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
