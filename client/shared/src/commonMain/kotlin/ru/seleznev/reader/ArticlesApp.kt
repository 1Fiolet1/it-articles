package ru.seleznev.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.mohamedrejeb.calf.ui.ExperimentalCalfUiApi
import com.mohamedrejeb.calf.ui.navigation.AdaptiveScaffold
import kotlinx.coroutines.launch
import ru.seleznev.reader.data.*
import ru.seleznev.reader.ui.*
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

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
    data object Settings : Screen
    data object Server : Screen
}

private data class HeaderReveal(val origin: Rect, val action: HeaderAction)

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
    var feedHeaderVisible by remember { mutableStateOf(true) }
    val scrollThreshold = with(LocalDensity.current) { 12.dp.toPx() }
    val feedScroll = remember(scrollThreshold) {
        object : NestedScrollConnection {
            private var travel = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || consumed.y == 0f && available.y <= 0f) {
                    return Offset.Zero
                }
                if (available.y > 0f) {
                    feedHeaderVisible = true
                    travel = 0f
                    return Offset.Zero
                }
                if (travel * consumed.y < 0f) travel = 0f
                travel += consumed.y
                if (abs(travel) >= scrollThreshold) {
                    feedHeaderVisible = travel > 0f
                    travel = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                travel = 0f
                return Velocity.Zero
            }
        }
    }
    val tabState = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    var headerReveal by remember { mutableStateOf<HeaderReveal?>(null) }
    val reveal = remember { Animatable(0f) }
    val revealOpacity = remember { Animatable(1f) }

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

    fun revealHeaderAction(origin: Rect, action: HeaderAction) {
        if (headerReveal != null || screen != null) return
        headerReveal = HeaderReveal(origin, action)
        scope.launch {
            reveal.animateTo(1f, tween(230))
            if (screen == null) {
                when (action) {
                    HeaderAction.Write -> startWriting()
                    HeaderAction.Settings -> screen = Screen.Settings
                }
            }
            revealOpacity.animateTo(0f, tween(140))
            headerReveal = null
            reveal.snapTo(0f)
            revealOpacity.snapTo(1f)
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = screen,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (initialState == null && headerReveal != null) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(160)) togetherWith fadeOut(tween(160))
                }
            },
            label = "Переход между экранами",
        ) { current ->
            val screenInsets = if (current == null) WindowInsets(0) else WindowInsets.safeDrawing.union(WindowInsets.ime)
            Box(Modifier.fillMaxSize().background(Paper).windowInsetsPadding(screenInsets)) {
                when (current) {
                    null -> AdaptiveScaffold(
                        modifier = Modifier.fillMaxSize().windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                        ),
                        topBar = {
                            AnimatedVisibility(
                                visible = tab != Tab.Feed || feedHeaderVisible,
                                enter = expandVertically(tween(160), expandFrom = Alignment.Top) + slideInVertically(tween(160)) { -it },
                                exit = shrinkVertically(tween(160), shrinkTowards = Alignment.Top) + slideOutVertically(tween(160)) { -it },
                            ) {
                                TabHeader(tab, showSettings = allowServerChanges, onAction = ::revealHeaderAction)
                            }
                        },
                        bottomBar = {
                            val density = LocalDensity.current
                            if (screen == null && headerReveal == null &&
                                WindowInsets.ime.getBottom(density) <= WindowInsets.navigationBars.getBottom(density)
                            ) {
                                JournalTabs(tab) { tab = it }
                            }
                        },
                        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
                    ) { padding ->
                        val direction = LocalLayoutDirection.current
                        val viewportPadding = PaddingValues(
                            start = padding.calculateStartPadding(direction),
                            top = padding.calculateTopPadding(),
                            end = padding.calculateEndPadding(direction),
                        )
                        val bottomPadding = padding.calculateBottomPadding()
                        Crossfade(
                            targetState = tab,
                            modifier = Modifier.fillMaxSize().padding(viewportPadding).consumeWindowInsets(padding).imePadding(),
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
                                    }, ::openArticle, content.nestedScroll(feedScroll), bottomPadding)
                                    Tab.Search -> SearchPage(results, filters, catalog, { selection ->
                                        filters = selection
                                        query = selection
                                        searchAttempt++
                                    }, { if (catalog is Load.Failed) catalogAttempt++ }, ::openArticle, content, bottomPadding)
                                    Tab.Profile -> Profile(
                                        credentials?.username, mine,
                                        { screen = Screen.Account(false) },
                                        ::startWriting,
                                        { credentials = null; mine = Load.Loading },
                                        { mineAttempt++ },
                                        ::openArticle,
                                        content,
                                        bottomPadding,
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
                        PlatformBackHandler(current == screen, back)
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
                        PlatformBackHandler(current == screen, back)
                        AccountForm(api, back) { session, articles ->
                            if (screen != current) return@AccountForm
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
                    Screen.Settings -> {
                        val back = { screen = null }
                        PlatformBackHandler(current == screen, back)
                        ProfileSettings(back) { screen = Screen.Server }
                    }
                    Screen.Server -> {
                        val back = { screen = Screen.Settings }
                        PlatformBackHandler(current == screen, back)
                        ServerSettings(url, back) {
                            if (it == url) back() else changeServer(it)
                        }
                    }
                }
            }
        }

        headerReveal?.let { (origin, action) ->
            Canvas(
                Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                },
            ) {
                val center = origin.center
                val startRadius = origin.width / 2f
                val endRadius = hypot(maxOf(center.x, size.width - center.x), maxOf(center.y, size.height - center.y))
                drawCircle(
                    color = action.fill,
                    center = center,
                    radius = startRadius + (endRadius - startRadius) * reveal.value,
                    alpha = revealOpacity.value,
                )
            }
            if (action == HeaderAction.Settings) {
                JournalGlyph(
                    glyph = action.glyph,
                    color = action.ink,
                    modifier = Modifier.absoluteOffset {
                        val halfIcon = 12.dp.toPx()
                        IntOffset((origin.center.x - halfIcon).roundToInt(), (origin.center.y - halfIcon).roundToInt())
                    }.graphicsLayer {
                        rotationZ = 75f * reveal.value
                        alpha = (1f - reveal.value) * revealOpacity.value
                    },
                )
            }
        }
    }
}
