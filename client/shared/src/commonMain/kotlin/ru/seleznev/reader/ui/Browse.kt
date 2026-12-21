package ru.seleznev.reader.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import ru.seleznev.reader.data.*
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Feed(
    state: Load<List<Article>>,
    topRated: Load<List<RankedArticle>>,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onOpen: (Article) -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().clipToBounds().verticalOverscrollStretch(passPullToRefresh = true),
            contentPadding = PaddingValues(start = 22.dp, top = 14.dp, end = 22.dp, bottom = 16.dp + bottomPadding),
            overscrollEffect = null,
        ) {
            val articles = (state as? Load.Data)?.value.orEmpty().associateBy { it.id }
            val ranked = (topRated as? Load.Data)?.value.orEmpty().mapNotNull { rating ->
                articles[rating.articleId]?.let { article -> article to rating }
            }
            if (ranked.isNotEmpty()) {
                item(key = "top-rated") {
                    Text("Лучшие по оценкам", style = MaterialTheme.typography.headlineMedium)
                    LazyRow(
                        Modifier.padding(top = 12.dp, bottom = 22.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(ranked, key = { (article, _) -> article.id }) { (article, rating) ->
                            RankedCard(article, rating) { onOpen(article) }
                        }
                    }
                    Text("Свежие статьи", style = MaterialTheme.typography.headlineMedium)
                }
            }
            articleItems(state, "Лента пока пуста", "Опубликуйте первую статью кнопкой «Создать статью».", onRefresh, onOpen)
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
    bottomPadding: Dp = 0.dp,
) {
    var searchText by rememberSaveable { mutableStateOf(filters.search) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun submit() {
        focus.clearFocus()
        onSearch(filters.copy(search = searchText))
    }

    LazyColumn(modifier, contentPadding = PaddingValues(start = 22.dp, top = 16.dp, end = 22.dp, bottom = 16.dp + bottomPadding)) {
        item {
            OutlinedTextField(
                value = searchText, onValueChange = { searchText = it.take(200) },
                modifier = Modifier.fillMaxWidth(), label = { Text("Заголовок или текст") },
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
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(190), expandFrom = Alignment.Top) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(170), shrinkTowards = Alignment.Top) + fadeOut(tween(120)),
            ) {
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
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
) {
    when (state) {
        Load.Loading -> item { Loading("Загружаем статьи") }
        is Load.Failed -> item { Feedback("Статьи недоступны", state.message, "Повторить", retry) }
        is Load.Data -> {
            if (state.value.isEmpty()) item { Feedback(emptyTitle, emptyMessage) }
            else items(state.value, key = { it.id }) { ArticleCard(it, onOpen) }
        }
    }
}

@Composable
private fun RankedCard(article: Article, rating: RankedArticle, onOpen: () -> Unit) {
    val tenths = (rating.average * 10).roundToInt()
    Column(
        Modifier.width(220.dp).heightIn(min = 142.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .clickable(role = Role.Button, onClickLabel = "Открыть статью", onClick = onOpen)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "★ ${tenths / 10},${tenths % 10} · ${rating.count}",
            color = Cobalt,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.semantics {
                contentDescription = "Средняя оценка ${tenths / 10},${tenths % 10} из 5, голосов ${rating.count}"
            },
        )
        Text(article.title, style = MaterialTheme.typography.titleLarge, maxLines = 2,
            overflow = TextOverflow.Ellipsis, color = Ink)
        Text(article.category.name, style = MaterialTheme.typography.bodySmall, color = SecondaryInk)
    }
}

@Composable
private fun ArticleCard(article: Article, onOpen: (Article) -> Unit) {
    val modifier = Modifier.fillMaxWidth()
        .clickable(role = Role.Button, onClickLabel = "Открыть статью") { onOpen(article) }
        .padding(vertical = 16.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(article.category.name, color = Cobalt, style = MaterialTheme.typography.labelLarge)
        Text(article.title, style = MaterialTheme.typography.titleLarge, color = Ink)
        Text(article.content.trim().replace(Regex("\\s+"), " "), maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = SecondaryInk, style = MaterialTheme.typography.bodyMedium)
        Text("${article.author.username} · ${article.createdAt.readerDate()}",
            color = SecondaryInk, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    }
    HorizontalDivider(color = Rule)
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
        LazyColumn(
            Modifier.fillMaxSize().clipToBounds().verticalOverscrollStretch(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 22.dp),
            overscrollEffect = null,
        ) {
            when (state) {
                Load.Loading -> item { ArticleSkeleton() }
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
private fun Modifier.verticalOverscrollStretch(passPullToRefresh: Boolean = false): Modifier {
    val distance = with(LocalDensity.current) { 150.dp.toPx() }
    var pull by remember { mutableFloatStateOf(0f) }
    var pivot by remember { mutableFloatStateOf(0f) }
    val scale by animateFloatAsState(
        targetValue = 1f + abs(pull / distance) * 0.045f,
        animationSpec = tween(if (pull == 0f) 170 else 75),
        label = "Растяжение при прокрутке за край",
    )
    val connection = remember(distance, passPullToRefresh) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y == 0f) {
                    pull = 0f
                    return Offset.Zero
                }
                pivot = if (available.y > 0f) 0f else 1f
                pull = (pull + available.y).coerceIn(-distance, distance)
                return if (passPullToRefresh && available.y > 0f) Offset.Zero else Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pull = 0f
                return Velocity.Zero
            }
        }
    }
    return nestedScroll(connection).graphicsLayer {
        scaleY = scale
        transformOrigin = TransformOrigin(0.5f, pivot)
    }
}

@Composable
private fun ArticleSkeleton() {
    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = "Загружаем статью" },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SkeletonLine(0.23f, 13)
        SkeletonLine(0.91f, 28)
        SkeletonLine(0.68f, 28)
        SkeletonLine(0.39f, 12)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(62.dp, 23.dp).background(Rule, RoundedCornerShape(12.dp)))
            Box(Modifier.size(79.dp, 23.dp).background(Rule, RoundedCornerShape(12.dp)))
        }
        HorizontalDivider(Modifier.padding(vertical = 5.dp), color = Rule)
        for (width in listOf(1f, 0.96f, 0.98f, 0.66f, 0.94f, 0.81f)) {
            SkeletonLine(width, 15)
        }
    }
}

@Composable
private fun SkeletonLine(width: Float, height: Int) {
    Box(Modifier.fillMaxWidth(width).height(height.dp).background(Rule, RoundedCornerShape(6.dp)))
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
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    if (username == null) {
        GuestProfile(onLogin, modifier, bottomPadding)
        return
    }

    LazyColumn(modifier, contentPadding = PaddingValues(start = 22.dp, top = 16.dp, end = 22.dp, bottom = 16.dp + bottomPadding)) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, Rule),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(44.dp).background(SoftBlue, RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center,
                    ) { JournalGlyph(Glyph.Profile, Cobalt) }
                    Text(username, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onSignOut) { Text("Выйти") }
                }
            }
        }

        item {
            Text("Мои статьи", Modifier.padding(top = 28.dp, bottom = 10.dp),
                style = MaterialTheme.typography.headlineMedium)
            HorizontalDivider(color = Rule)
        }
        if (mine is Load.Data && mine.value.isEmpty()) {
            item { Feedback("Публикаций пока нет", "Первая статья появится здесь после публикации.", "Написать", onWrite) }
        } else articleItems(mine, "", "", onRetry, onOpen)
    }
}

@Composable
private fun GuestProfile(onLogin: () -> Unit, modifier: Modifier, bottomPadding: Dp) {
    BoxWithConstraints(
        modifier.padding(start = 22.dp, top = 16.dp, end = 22.dp, bottom = 16.dp + bottomPadding),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            Button(
                onClick = onLogin,
                modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp),
                shape = RoundedCornerShape(20.dp),
            ) {
                Text("Войти", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                "Войдите, чтобы публиковать статьи и редактировать свои материалы.",
                modifier = Modifier.widthIn(max = 320.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryInk,
            )
        }
    }
}

internal fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item

private fun String.readerDate(): String {
    val parts = take(10).split('-')
    return if (parts.size == 3 && parts.all { it.all(Char::isDigit) }) parts.reversed().joinToString(".") else take(10)
}
