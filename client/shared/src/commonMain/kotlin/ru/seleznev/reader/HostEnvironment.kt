package ru.seleznev.reader

import androidx.compose.runtime.Composable
import io.ktor.client.HttpClient

internal expect fun platformClient(): HttpClient

@Composable
internal expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
