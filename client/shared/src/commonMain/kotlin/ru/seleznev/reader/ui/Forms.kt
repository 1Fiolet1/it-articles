package ru.seleznev.reader.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ru.seleznev.reader.data.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LabelPicker(title: String, labels: List<Label>, selected: Set<Label>, onSelect: (Label) -> Unit) {
    Text(title, modifier = Modifier.padding(vertical = 5.dp), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        labels.forEach { label ->
            JournalChip(label.name, selected.any { it.id == label.id }) { onSelect(label) }
        }
    }
}

@Composable
internal fun Editor(
    initial: Draft,
    catalog: Load<Catalog>,
    api: ArticlesApi,
    credentials: Credentials,
    onReloadCatalog: () -> Unit,
    onCancel: () -> Unit,
    onSaved: (Article) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var draft by remember(initial) { mutableStateOf(initial) }
    var busy by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var conflict by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val problems = draft.problems()

    fun exit() {
        if (busy) return
        if (draft != initial) confirmExit = true else onCancel()
    }

    fun save() {
        if (busy || conflict) return
        attempted = true
        if (problems.hasErrors) return
        val snapshot = draft
        busy = true
        failure = null
        scope.launch {
            try {
                val article = if (snapshot.id == null) api.publish(credentials, snapshot.payload())
                else api.update(snapshot.id, credentials, snapshot.payload())
                onSaved(article)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                conflict = (error as? ApiFailure)?.status == 409
                failure = messageFor(error)
            } finally {
                busy = false
            }
        }
    }

    fun reloadVersion() {
        val id = draft.id ?: return
        if (busy) return
        busy = true
        scope.launch {
            when (val latest = load { api.article(id) }) {
                is Load.Data -> {
                    draft = draft.copy(version = latest.value.version)
                    conflict = false
                    failure = "Версия обновлена. Ваш текст сохранён в форме. Проверьте правки перед отправкой."
                }
                is Load.Failed -> failure = latest.message
                Load.Loading -> Unit
            }
            busy = false
        }
    }

    PlatformEditorBack { exit() }
    Column(Modifier.fillMaxSize()) {
        val title = if (initial.id == null) "Новая статья" else "Редактирование"
        JournalHeader(title, ::exit)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            JournalField("Заголовок", draft.title, { draft = draft.copy(title = it) },
                error = problems.title.takeIf { attempted }, supporting = "${draft.title.length}/200", singleLine = true,
                enabled = !busy)
            JournalField("Текст статьи", draft.content, { draft = draft.copy(content = it) },
                error = problems.content.takeIf { attempted }, singleLine = false, minLines = 6, enabled = !busy)
            when (catalog) {
                Load.Loading -> Loading("Загружаем категории и теги")
                is Load.Failed -> Feedback("Каталог недоступен", catalog.message, "Повторить", onReloadCatalog)
                is Load.Data -> {
                    Column {
                        LabelPicker("Категория", catalog.value.categories, setOfNotNull(draft.category)) {
                            if (!busy) draft = draft.copy(category = it)
                        }
                        if (attempted) problems.category?.let { InlineError(it) }
                    }
                    Column {
                        LabelPicker("Теги", catalog.value.tags, draft.tags) {
                            if (!busy) {
                                val current = draft.tags.firstOrNull { selected -> selected.id == it.id }
                                if (current != null) draft = draft.copy(tags = draft.tags - current)
                                else if (draft.tags.size < 20) draft = draft.copy(tags = draft.tags + it)
                            }
                        }
                        if (attempted) problems.tags?.let { InlineError(it) }
                    }
                }
            }
        }
        HorizontalDivider(color = Rule)
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 9.dp)) {
            failure?.let { InlineError(it) }
            if (conflict) TextButton(onClick = ::reloadVersion, enabled = !busy) { Text("Загрузить актуальную версию") }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 6.dp))
            JournalButton(
                if (busy) "Сохраняем…" else if (initial.id == null) "Опубликовать" else "Сохранить",
                ::save,
                Modifier.fillMaxWidth(),
                enabled = !busy && !conflict,
            )
        }
    }

    if (confirmExit) {
        Dialog(onDismissRequest = { confirmExit = false }) {
            Card(
                modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Surface),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Выйти из редактора?", Modifier.padding(top = 22.dp, start = 16.dp, end = 16.dp),
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Text("Несохранённые изменения будут потеряны.",
                        Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        color = SecondaryInk, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    HorizontalDivider(color = Rule)
                    TextButton(onClick = { confirmExit = false }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Продолжить писать")
                    }
                    HorizontalDivider(color = Rule)
                    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Выйти без сохранения", color = Danger)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformEditorBack(onBack: () -> Unit) {
    ru.seleznev.reader.PlatformBackHandler(true, onBack)
}

@Composable
internal fun AccountForm(api: ArticlesApi, onBack: () -> Unit, onSuccess: (Credentials, List<Article>) -> Unit) {
    val scope = rememberCoroutineScope()
    var register by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var usernameIssue by remember { mutableStateOf<String?>(null) }
    var passwordIssue by remember { mutableStateOf<String?>(null) }
    var serverIssue by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf(false) }
    var registered by remember { mutableStateOf(false) }

    fun submit() {
        if (pending) return
        usernameIssue = if (!username.trim().matches(Regex("[A-Za-z0-9_.-]{3,50}"))) {
            "От 3 до 50 латинских букв, цифр, точек, дефисов или подчёркиваний."
        } else null
        passwordIssue = if (password.length < 8 || password.encodeToByteArray().size > 72) {
            "От 8 символов и до 72 байт."
        } else null
        if (usernameIssue != null || passwordIssue != null) return
        val credentials = Credentials(username.trim(), password)
        pending = true
        serverIssue = null
        scope.launch {
            try {
                if (register) {
                    api.register(credentials)
                    register = false
                    registered = true
                }
                onSuccess(credentials, api.mine(credentials))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                serverIssue = messageFor(error, registering = register)
            } finally {
                pending = false
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        JournalHeader(if (register) "Регистрация" else "Вход", onBack)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PageTitle(if (register) "Создать аккаунт" else "Войти")
            JournalField("Логин", username, { username = it; usernameIssue = null }, error = usernameIssue, enabled = !pending)
            OutlinedTextField(
                password, { password = it; passwordIssue = null }, Modifier.fillMaxWidth(), enabled = !pending,
                label = { Text("Пароль") }, singleLine = true, isError = passwordIssue != null,
                shape = RoundedCornerShape(14.dp),
                supportingText = passwordIssue?.let { { InlineError(it) } },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            if (registered) Text("Аккаунт создан. Вход можно повторить с теми же данными.", style = MaterialTheme.typography.bodyMedium)
            serverIssue?.let { InlineError(it) }
            if (pending) LinearProgressIndicator(Modifier.fillMaxWidth())
            JournalButton(if (pending) "Подождите…" else if (register) "Зарегистрироваться" else "Войти",
                ::submit, Modifier.fillMaxWidth(), enabled = !pending)
            TextButton(onClick = {
                register = !register
                registered = false
                serverIssue = null
            }, enabled = !pending) {
                Text(if (register) "У меня есть аккаунт" else "Создать аккаунт")
            }
        }
    }
}

@Composable
internal fun ProfileSettings(onBack: () -> Unit, onServerSettings: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        JournalHeader("Настройки", onBack)
        OutlinedCard(
            onClick = onServerSettings,
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = Surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, Rule),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Подключение к серверу",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                JournalGlyph(Glyph.Chevron, Cobalt)
            }
        }
    }
}

@Composable
internal fun ServerSettings(currentUrl: String, onBack: () -> Unit, onSave: (String) -> Unit) {
    var address by remember(currentUrl) { mutableStateOf(currentUrl) }
    var invalid by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        JournalHeader("Подключение", onBack)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            JournalField("Адрес REST API", address, { address = it; invalid = false },
                error = if (invalid) "Введите адрес сервера, например http://macbook.local:8080." else null)
            Text("Для локального запуска подключите телефон и Mac к одной сети.", style = MaterialTheme.typography.bodyMedium)
            JournalButton("Применить", onClick = {
                val base = address.trim().trimEnd('/')
                val url = runCatching { Url(base) }.getOrNull()
                invalid = !(base.startsWith("http://") || base.startsWith("https://")) ||
                    url == null || url.host.isBlank() || url.encodedPath !in setOf("", "/") ||
                    !url.parameters.isEmpty() || url.fragment.isNotEmpty() || url.user != null || url.password != null
                if (!invalid) onSave(base)
            }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun JournalField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    error: String? = null,
    supporting: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
) {
    val helper = error ?: supporting
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), enabled = enabled, label = { Text(label) },
        isError = error != null, singleLine = singleLine, minLines = minLines, shape = RoundedCornerShape(14.dp),
        supportingText = helper?.let { { Text(it) } },
    )
}

@Composable
private fun InlineError(message: String) {
    Text(message, color = Danger, style = MaterialTheme.typography.bodySmall)
}
