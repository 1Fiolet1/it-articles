package ru.seleznev.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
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
        val insets = WindowInsets.safeDrawing.union(WindowInsets.ime)
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(insets)) {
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

@Composable
private fun Workspace(api: ArticlesApi, url: String, allowServerChanges: Boolean, changeServer: (String) -> Unit) {
    var tab by remember { mutableStateOf(Tab.Feed) }
    var screen by remember { mutableStateOf<Screen?>(null) }
    var credentials by remember { mutableStateOf<Credentials?>(null) }
    var feed by remember { mutableStateOf<Load<List<Article>>>(Load.Loading) }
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

    LaunchedEffect(feedAttempt) {
        feed = load { api.articles() }
        refreshing = false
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

    when (val current = screen) {
        null -> Column(Modifier.fillMaxSize()) {
            val content = Modifier.weight(1f).fillMaxWidth()
            when (tab) {
                Tab.Feed -> Feed(feed, refreshing, {
                    refreshing = true
                    if (feed is Load.Failed) feed = Load.Loading
                    feedAttempt++
                }, ::openArticle, content)
                Tab.Search -> SearchPage(results, filters, catalog, { selection ->
                    filters = selection
                    query = selection
                    searchAttempt++
                }, { if (catalog is Load.Failed) catalogAttempt++ }, ::openArticle, content)
                Tab.Profile -> Profile(credentials?.username, mine,
                    { screen = Screen.Account(false) },
                    ::startWriting,
                    { credentials = null; mine = Load.Loading },
                    { mineAttempt++ },
                    ::openArticle,
                    if (allowServerChanges) ({ screen = Screen.Server }) else null,
                    content,
                )
            }
            JournalTabs(tab, { tab = it }, ::startWriting)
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
                ReaderFeedback(article.id, api, credentials) {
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
