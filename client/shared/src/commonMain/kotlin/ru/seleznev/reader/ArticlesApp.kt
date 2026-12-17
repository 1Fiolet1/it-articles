package ru.seleznev.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.mohamedrejeb.calf.ui.ExperimentalCalfUiApi
import com.mohamedrejeb.calf.ui.navigation.AdaptiveScaffold
import ru.seleznev.reader.data.*
import ru.seleznev.reader.ui.*

@Composable
fun ArticlesApp(
    initialApiUrl: String,
    allowServerChanges: Boolean,
    onApiUrlChanged: (String) -> Unit = {},
) {
    var url by remember { mutableStateOf(initialApiUrl) }
    val client = remember { platformClient() }
    DisposableEffect(client) {
        onDispose { client.close() }
    }
    val api = remember(url) { ArticlesApi(client, url) }

    JournalTheme {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            key(api) {
                Workspace(api, url, allowServerChanges) { updated ->
                    onApiUrlChanged(updated)
                    url = updated
                }
            }
        }
    }
}

private sealed interface Screen {
    data class ArticlePage(val id: Long, val saved: Article? = null) : Screen
    data class Account(val openEditor: Boolean, val article: ArticlePage? = null) : Screen
    data class Edit(val draft: Draft, val previous: Screen?) : Screen
    data object Server : Screen
}

@OptIn(ExperimentalCalfUiApi::class)
@Composable
private fun Workspace(api: ArticlesApi, url: String, allowServerChanges: Boolean, changeServer: (String) -> Unit) {
    var tab by remember { mutableStateOf(Tab.Feed) }
    var screen by remember { mutableStateOf<Screen?>(null) }
    var credentials by remember { mutableStateOf<Credentials?>(null) }
    var feed by remember { mutableStateOf<Load<List<Article>>>(Load.Loading) }
    var topRated by remember { mutableStateOf<Load<List<RankedArticle>>>(Load.Loading) }
    var ratingRevision by remember { mutableIntStateOf(0) }
    var mine by remember { mutableStateOf<Load<List<Article>>>(Load.Loading) }
    var results by remember { mutableStateOf<Load<List<Article>>?>(null) }
    var catalog by remember { mutableStateOf<Load<Catalog>>(Load.Loading) }
    var filters by remember { mutableStateOf(Filters()) }
    var query by remember { mutableStateOf<Filters?>(null) }
    var searchAttempt by remember { mutableIntStateOf(0) }
    var catalogAttempt by remember { mutableIntStateOf(0) }
    var feedAttempt by remember { mutableIntStateOf(0) }
    var mineAttempt by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    val tabState = rememberSaveableStateHolder()

    LaunchedEffect(feedAttempt) {
        feed = load { api.articles() }
        refreshing = false
    }
    LaunchedEffect(feedAttempt, ratingRevision) {
        topRated = load { api.topRated() }
    }
    LaunchedEffect(catalogAttempt) {
        catalog = Load.Loading
        catalog = load { api.catalog() }
    }
    LaunchedEffect(query, searchAttempt) {
        query?.let {
            results = Load.Loading
            results = load { api.articles(it) }
        }
    }
    LaunchedEffect(credentials, mineAttempt) {
        credentials?.let {
            if (mine !is Load.Data) mine = Load.Loading
            mine = load { api.mine(it) }
        }
    }

    fun openArticle(article: Article) {
        screen = Screen.ArticlePage(article.id)
    }

    fun startWriting() {
        screen = if (credentials == null) Screen.Account(true) else Screen.Edit(Draft(), null)
    }

    val screenInsets = if (screen == null) WindowInsets(0) else WindowInsets.safeDrawing.union(WindowInsets.ime)
    Box(Modifier.fillMaxSize().windowInsetsPadding(screenInsets)) {
        when (val current = screen) {
            null -> AdaptiveScaffold(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                ),
                topBar = {
                    TabHeader(tab, ::startWriting, if (allowServerChanges) ({ screen = Screen.Server }) else null)
                },
                bottomBar = {
                    val density = LocalDensity.current
                    if (WindowInsets.ime.getBottom(density) <= WindowInsets.navigationBars.getBottom(density)) {
                        JournalTabs(tab) { tab = it }
                    }
                },
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
            ) { padding ->
                Crossfade(
                    targetState = tab,
                    modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
                    animationSpec = tween(150),
                    label = "Переход между вкладками",
                ) { visibleTab ->
                    tabState.SaveableStateProvider(visibleTab.name) {
                        val content = Modifier.fillMaxSize()
                        when (visibleTab) {
                            Tab.Feed -> Feed(feed, topRated, refreshing, {
                                refreshing = true
                                if (feed is Load.Failed) feed = Load.Loading
                                feedAttempt++
                            }, ::openArticle, content)
                            Tab.Search -> SearchPage(results, filters, catalog, { selection ->
                                filters = selection
                                query = selection
                                searchAttempt++
                            }, { if (catalog is Load.Failed) catalogAttempt++ }, ::openArticle, content)
                            Tab.Profile -> Profile(
                                credentials?.username, mine,
                                { screen = Screen.Account(false) },
                                ::startWriting,
                                { credentials = null; mine = Load.Loading },
                                { mineAttempt++ },
                                ::openArticle,
                                content,
                            )
                        }
                    }
                }
            }
            is Screen.ArticlePage -> key(current) {
                var detail by remember { mutableStateOf<Load<Article>>(current.saved?.let { Load.Data(it) } ?: Load.Loading) }
                var detailAttempt by remember { mutableIntStateOf(0) }
                LaunchedEffect(detailAttempt) {
                    if (detail !is Load.Data || detailAttempt > 0) {
                        detail = Load.Loading
                        detail = load { api.article(current.id) }
                    }
                }
                val back = { screen = null }
                PlatformBackHandler(true, back)
                Reader(
                    detail, credentials?.username, back, { detailAttempt++ },
                    onEdit = { article -> screen = Screen.Edit(Draft.from(article), current) },
                ) { article ->
                    ReaderFeedback(article.id, api, credentials, onRated = { ratingRevision++ }) {
                        screen = Screen.Account(openEditor = false, article = current.copy(saved = article))
                    }
                }
            }
            is Screen.Account -> {
                val back = { screen = current.article }
                PlatformBackHandler(true, back)
                AccountForm(api, back) { session, articles ->
                    mine = Load.Data(articles)
                    credentials = session
                    screen = when {
                        current.openEditor -> Screen.Edit(Draft(), null)
                        current.article != null -> current.article
                        else -> {
                            tab = Tab.Profile
                            null
                        }
                    }
                }
            }
            is Screen.Edit -> {
                val session = requireNotNull(credentials)
                Editor(current.draft, catalog, api, session, { catalogAttempt++ }, { screen = current.previous }) { article ->
                    feedAttempt++
                    mineAttempt++
                    if (query != null) searchAttempt++
                    screen = Screen.ArticlePage(article.id, article)
                }
            }
            Screen.Server -> {
                val back = { screen = null }
                PlatformBackHandler(true, back)
                ServerSettings(url, back) {
                    if (it == url) back() else changeServer(it)
                }
            }
        }
    }
}
