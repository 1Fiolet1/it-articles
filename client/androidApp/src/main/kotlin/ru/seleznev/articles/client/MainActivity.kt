package ru.seleznev.articles.client

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.seleznev.reader.ArticlesApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0, 0),
            navigationBarStyle = SystemBarStyle.light(0, 0),
        )
        val debuggable = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        val settings = getSharedPreferences("articles", MODE_PRIVATE)
        val defaultUrl = if (debuggable) "http://10.0.2.2:8080" else ""
        val configuredUrl = if (debuggable) settings.getString("serverURL", null) ?: defaultUrl else defaultUrl
        setContent {
            ArticlesApp(configuredUrl, debuggable) { updated ->
                settings.edit().putString("serverURL", updated).apply()
            }
        }
    }
}
