package ru.seleznev.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.seleznev.reader.data.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Feed(
    state: Load<List<Article>>,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onOpen: (Article) -> Unit,
    modifier: Modifier = Modifier,
) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
            item {
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Mark()
                    Text("IT Articles", style = MaterialTheme.typography.titleMedium, color = Ink)
                }
                Box(Modifier.padding(top = 24.dp, bottom = 20.dp)) {
                    PageTitle("Лента")
                }
            }
            articleItems(state, "Лента пока пуста", "Опубликуйте первую статью через вкладку «Написать».", onRefresh, onOpen, true)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchPage(
    state: Load<List<Article>>?,
    filters: Filters,
    catalog: Load<Catalog>,
    onSearch: (Filters) -> Unit,
    onCatalog: () -> Unit,
    onOpen: (Article) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchText by remember { mutableStateOf(filters.search) }
    var expanded by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun submit() {
        focus.clearFocus()
        onSearch(filters.copy(search = searchText))
    }

    LazyColumn(modifier, contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp)) {
        item {
            PageTitle("Поиск")
            OutlinedTextField(
                value = searchText, onValueChange = { searchText = it.take(200) },
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp), label = { Text("Заголовок или текст") },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                leadingIcon = { JournalGlyph(Glyph.Search, SecondaryInk) }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = {
                    expanded = !expanded
                    if (expanded) onCatalog()
                }) {
                    JournalGlyph(Glyph.Sliders, Cobalt, Modifier.padding(end = 4.dp))
                    val count = filters.tags.size + if (filters.category == null) 0 else 1
                    Text(if (count == 0) "Фильтры" else "Фильтры ($count)")
                }
                JournalButton("Найти", ::submit)
            }
            if (expanded) {
                when (catalog) {
                    Load.Loading -> Loading("Загружаем фильтры")
                    is Load.Failed -> Feedback("Фильтры недоступны", catalog.message, "Повторить", onCatalog)
                    is Load.Data -> {
                        LabelPicker("Категория", catalog.value.categories, setOfNotNull(filters.category), { pick ->
                            focus.clearFocus()
                            onSearch(filters.copy(search = searchText, category = if (filters.category == pick) null else pick))
                        })
                        LabelPicker("Теги", catalog.value.tags, filters.tags, { pick ->
                            val next = filters.tags.toggled(pick)
                            if (next.size <= 20) onSearch(filters.copy(search = searchText, tags = next))
                        })
                        if (filters.category != null || filters.tags.isNotEmpty()) {
                            TextButton(onClick = { onSearch(Filters(search = searchText)) }) { Text("Сбросить фильтры") }
                        }
                    }
                }
            }
            HorizontalDivider(color = Rule)
        }
        if (state == null) {
            item { Feedback("Что ищем?", "Введите запрос или выберите категорию и теги.") }
        } else {
            articleItems(state, "Ничего не найдено", "Попробуйте другой запрос или снимите фильтры.", ::submit, onOpen)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.articleItems(
    state: Load<List<Article>>,
    emptyTitle: String,
    emptyMessage: String,
    retry: () -> Unit,
    onOpen: (Article) -> Unit,
    featureFirst: Boolean = false,
) {
    when (state) {
        Load.Loading -> item { Loading("Загружаем статьи") }
        is Load.Failed -> item { Feedback("Статьи недоступны", state.message, "Повторить", retry) }
        is Load.Data -> {
            if (state.value.isEmpty()) item { Feedback(emptyTitle, emptyMessage) }
            else {
                if (featureFirst) item(key = state.value.first().id) {
                    ArticleCard(state.value.first(), true, onOpen)
                }
                items(if (featureFirst) state.value.drop(1) else state.value, key = { it.id }) {
                    ArticleCard(it, false, onOpen)
                }
            }
        }
    }
}

@Composable
private fun ArticleCard(article: Article, feature: Boolean, onOpen: (Article) -> Unit) {
    val modifier = Modifier.fillMaxWidth().then(
        if (feature) Modifier.background(SoftBlue, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
        else Modifier,
    ).clickable(role = Role.Button, onClickLabel = "Открыть статью") { onOpen(article) }
        .padding(horizontal = if (feature) 17.dp else 0.dp, vertical = 16.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(article.category.name, color = Cobalt, style = MaterialTheme.typography.labelLarge)
        Text(article.title, style = if (feature) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
            color = Ink)
        Text(article.content.trim().replace(Regex("\\s+"), " "), maxLines = if (feature) 3 else 2, overflow = TextOverflow.Ellipsis,
            color = SecondaryInk, style = MaterialTheme.typography.bodyMedium)
        Text("${article.author.username} · ${article.createdAt.readerDate()}",
            color = SecondaryInk, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    }
    if (!feature) HorizontalDivider(color = Rule)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Reader(
    state: Load<Article>,
    username: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onEdit: (Article) -> Unit,
    feedback: @Composable (Article) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        val article = (state as? Load.Data)?.value
        JournalHeader("Статья", onBack) {
            if (article != null && article.author.username == username) {
                TextButton(onClick = { onEdit(article) }) { Text("Изменить") }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 22.dp, vertical = 22.dp)) {
            when (state) {
                Load.Loading -> item { Loading("Открываем статью") }
                is Load.Failed -> item { Feedback("Статья недоступна", state.message, "Повторить", onRetry) }
                is Load.Data -> {
                    val value = state.value
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(value.category.name, color = Cobalt, style = MaterialTheme.typography.labelLarge)
                            Text(value.title, style = MaterialTheme.typography.headlineLarge, color = Ink)
                            Text("${value.author.username} · ${value.createdAt.readerDate()}",
                                style = MaterialTheme.typography.bodySmall, color = SecondaryInk)
                            if (value.tags.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    value.tags.forEach { tag ->
                                        Text(tag.name, style = MaterialTheme.typography.labelMedium, color = Cobalt,
                                            modifier = Modifier.background(SoftBlue, androidx.compose.foundation.shape.RoundedCornerShape(9.dp))
                                                .padding(horizontal = 9.dp, vertical = 5.dp))
                                    }
                                }
                            }
                            HorizontalDivider(color = Rule)
                            Text(value.content, style = MaterialTheme.typography.bodyLarge, color = Ink,
                                modifier = Modifier.padding(bottom = 16.dp))
                        }
                    }
                    item { feedback(value) }
                }
            }
        }
    }
}

@Composable
internal fun Profile(
    username: String?,
    mine: Load<List<Article>>,
    onLogin: () -> Unit,
    onWrite: () -> Unit,
    onSignOut: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (Article) -> Unit,
    onSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier, contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp)) {
        item {
            PageTitle("Профиль")
            if (username == null) {
                Text("Войдите, чтобы публиковать статьи и редактировать свои материалы.",
                    Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge, color = SecondaryInk)
                JournalButton("Войти", onLogin)
            } else {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(username, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onSignOut) { Text("Выйти") }
                }
                Text("Мои статьи", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineMedium)
            }
        }
        if (username != null) {
            if (mine is Load.Data && mine.value.isEmpty()) {
                item { Feedback("Публикаций пока нет", "Первая статья появится здесь после публикации.", "Написать", onWrite) }
            } else articleItems(mine, "", "", onRetry, onOpen)
        }
        if (onSettings != null) {
            item {
                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = Rule)
                TextButton(onClick = onSettings) { Text("Подключение к серверу") }
            }
        }
    }
}

internal fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item

private fun String.readerDate(): String {
    val parts = take(10).split('-')
    return if (parts.size == 3 && parts.all { it.all(Char::isDigit) }) parts.reversed().joinToString(".") else take(10)
}
