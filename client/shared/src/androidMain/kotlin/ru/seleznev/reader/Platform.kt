package ru.seleznev.reader

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import ru.seleznev.reader.data.configureArticlesClient

internal actual fun platformClient(): HttpClient = HttpClient(OkHttp) { configureArticlesClient() }

@Composable
internal actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled, onBack)
}
