package ru.seleznev.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.ComposeUIViewController
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController
import ru.seleznev.reader.data.configureArticlesClient

fun MainViewController(defaultApiUrl: String, allowServerChanges: Boolean): UIViewController =
    ComposeUIViewController {
        val storage = NSUserDefaults.standardUserDefaults
        val key = "articles.serverURL"
        val initialUrl = if (allowServerChanges) storage.stringForKey(key) ?: defaultApiUrl else defaultApiUrl
        ArticlesApp(initialUrl, allowServerChanges) { storage.setObject(it, forKey = key) }
    }

internal actual fun platformClient(): HttpClient = HttpClient(Darwin) { configureArticlesClient() }

@Composable
internal actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit
