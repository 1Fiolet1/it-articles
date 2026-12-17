package ru.seleznev.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Paper = Color(0xFFF7F5F0)
internal val Surface = Color(0xFFFFFDFA)
internal val Ink = Color(0xFF20252E)
internal val SecondaryInk = Color(0xFF545B68)
internal val Cobalt = Color(0xFF214BB8)
internal val SoftBlue = Color(0xFFEDF1FC)
internal val Rule = Color(0xFFDDDCD5)
internal val Danger = Color(0xFF9E3029)

private val journalType = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.Serif, fontSize = 42.sp, lineHeight = 46.sp, fontWeight = FontWeight.SemiBold),
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 34.sp, lineHeight = 39.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 28.sp, lineHeight = 33.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 23.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
)

@Composable
internal fun JournalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Cobalt, onPrimary = Color.White, surface = Surface, onSurface = Ink,
            background = Paper, onBackground = Ink, onSurfaceVariant = SecondaryInk, outline = Rule,
            primaryContainer = SoftBlue, onPrimaryContainer = Cobalt, error = Danger,
        ),
        typography = journalType,
        content = content,
    )
}

internal enum class Glyph { Feed, Search, Profile, Pen, Back, Sliders, Check, Chevron }

@Composable
internal fun JournalGlyph(glyph: Glyph, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        fun point(x: Float, y: Float) = Offset(size.width * x, size.height * y)
        val stroke = 1.8.dp.toPx()
        fun line(x: Float, y: Float, toX: Float, toY: Float) {
            drawLine(color, point(x, y), point(toX, toY), stroke, StrokeCap.Round)
        }
        fun circle(x: Float, y: Float, radius: Float) {
            drawCircle(color, size.width * radius, point(x, y), style = Stroke(stroke))
        }
        when (glyph) {
            Glyph.Feed -> {
                drawRoundRect(color, point(.19f, .14f), Size(size.width * .62f, size.height * .72f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = Stroke(stroke))
                line(.34f, .37f, .66f, .37f)
                line(.34f, .52f, .66f, .52f)
                line(.34f, .67f, .53f, .67f)
            }
            Glyph.Search -> {
                circle(.44f, .43f, .26f)
                line(.64f, .63f, .83f, .82f)
            }
            Glyph.Profile -> {
                circle(.50f, .34f, .17f)
                val path = Path().apply {
                    moveTo(size.width * .17f, size.height * .84f)
                    quadraticTo(size.width * .20f, size.height * .60f, size.width * .50f, size.height * .60f)
                    quadraticTo(size.width * .80f, size.height * .60f, size.width * .83f, size.height * .84f)
                }
                drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Glyph.Pen -> {
                line(.25f, .73f, .30f, .54f)
                line(.25f, .73f, .44f, .68f)
                line(.30f, .54f, .71f, .13f)
                line(.44f, .68f, .85f, .27f)
                line(.71f, .13f, .85f, .27f)
                line(.24f, .88f, .76f, .88f)
            }
            Glyph.Back -> {
                line(.67f, .18f, .35f, .5f)
                line(.35f, .5f, .67f, .82f)
            }
            Glyph.Sliders -> {
                line(.16f, .32f, .84f, .32f)
                line(.16f, .68f, .84f, .68f)
                drawCircle(color, size.width * .085f, point(.38f, .32f))
                drawCircle(color, size.width * .085f, point(.64f, .68f))
            }
            Glyph.Check -> {
                line(.22f, .52f, .42f, .72f)
                line(.42f, .72f, .79f, .33f)
            }
            Glyph.Chevron -> {
                line(.39f, .28f, .61f, .50f)
                line(.61f, .50f, .39f, .72f)
            }
        }
    }
}

internal enum class Tab(val title: String, val glyph: Glyph) {
    Feed("Лента", Glyph.Feed), Search("Поиск", Glyph.Search), Profile("Профиль", Glyph.Profile)
}

@Composable
internal fun JournalTabs(selected: Tab, onSelect: (Tab) -> Unit, onWrite: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface)) {
        HorizontalDivider(color = Rule)
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEach { tab ->
                val color = if (selected == tab) Cobalt else SecondaryInk
                Column(
                    Modifier.weight(1f)
                        .selectable(selected == tab, role = Role.Tab) { onSelect(tab) }
                        .heightIn(min = 52.dp).padding(vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    JournalGlyph(tab.glyph, color)
                    Text(tab.title, style = MaterialTheme.typography.labelMedium, color = color)
                }
            }
            TextButton(onClick = onWrite, modifier = Modifier.heightIn(min = 48.dp)) {
                JournalGlyph(Glyph.Pen, Cobalt, Modifier.padding(end = 4.dp))
                Text("Написать")
            }
        }
    }
}

@Composable
internal fun JournalHeader(title: String, onBack: () -> Unit, action: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = "Назад" }) {
            JournalGlyph(Glyph.Back, Cobalt)
        }
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        action()
    }
    HorizontalDivider(color = Rule)
}

@Composable
internal fun PageTitle(title: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall, color = Ink)
}

@Composable
internal fun JournalButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled,
        shape = RoundedCornerShape(14.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun JournalChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 44.dp)
            .selectable(selected, role = Role.Checkbox, onClick = onClick)
            .padding(vertical = 4.dp)
            .background(if (selected) SoftBlue else Surface, RoundedCornerShape(14.dp))
            .border(1.dp, if (selected) Cobalt else Rule, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Cobalt else SecondaryInk)
    }
}

@Composable
internal fun Mark() {
    Box(Modifier.size(34.dp).background(Cobalt, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
        JournalGlyph(Glyph.Feed, Paper, Modifier.size(21.dp))
    }
}

@Composable
internal fun Loading(label: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(vertical = 20.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SecondaryInk)
    }
}

@Composable
internal fun Feedback(title: String, explanation: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(explanation, style = MaterialTheme.typography.bodyMedium, color = SecondaryInk)
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}
