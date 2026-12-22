package com.hanziflow.app

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hanziflow.core.*
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private class ListeningHistory(context: Context) {
    private val prefs = context.getSharedPreferences("listening_practice_v1", Context.MODE_PRIVATE)
    val boot = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(-1)
    fun remaining(clock: PracticeClock) = clock.remainingMs(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot)
    fun active() = prefs.getString("active", null)
    fun save(test: TimedListening) = prefs.edit().putString("active", test.encode()).apply()
    fun finish(test: TimedListening, expired: Boolean): String {
        val id = "result." + UUID.randomUUID()
        val score = test.score()
        val summary = listOf(test.clock.startWallMs, test.current.band, score.correct, score.total, expired).joinToString(" ")
        prefs.edit().remove("active").putString(id, test.encode()).putString("summary.$id", summary).apply()
        return id
    }
    fun load(id: String, bank: List<ListeningPassage>) = TimedListening.restore(prefs.getString(id, "").orEmpty(), bank)
    fun summaries(): List<Pair<String, String>> = prefs.all.mapNotNull { (key, value) ->
        if (key.startsWith("summary.") && value is String) key.removePrefix("summary.") to value else null
    }.sortedByDescending { it.second.substringBefore(' ').toLongOrNull() }
}

@Composable internal fun TimedListeningScreen(vm: HanziViewModel, close: () -> Unit) {
    val context = LocalContext.current
    val history = remember(context) { ListeningHistory(context) }
    val bank = vm.listeningCourse
    if (bank.isEmpty()) {
        Column {
            TextButton(close) { Text("‹ Экзамены") }
            Text(vm.listeningError.ifBlank { "Загрузка аудирования…" })
            if (vm.listeningError.isNotBlank()) Button(vm::loadListeningCourse) { Text("Повторить загрузку") }
        }
        return
    }
    val saved = remember(bank) { history.active() }
    var test by remember(bank) { mutableStateOf(saved?.let { TimedListening.restore(it, bank) }) }
    var resultId by rememberSaveable { mutableStateOf("") }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var invalidated by remember { mutableStateOf(saved != null && test == null) }
    val session = test
    DisposableEffect(vm) { onDispose { vm.speech.stop() } }
    if (session != null) {
        BackHandler(onBack = close)
        fun submit(expired: Boolean) {
            val current = test ?: return
            vm.speech.stop()
            resultId = history.finish(current, expired)
            reviewing = true
            test = null
        }
        ActiveListening(vm, session, history, close, { transition ->
            val active = test
            if (active != null && active.current.id == session.current.id) {
                val remaining = history.remaining(active.clock)
                if (remaining == 0L) submit(true)
                else {
                    val next = transition(active, remaining)
                    history.save(next)
                    test = next
                }
            }
        }, ::submit)
        return
    }
    if (reviewing) {
        val result = remember(resultId, bank) { history.load(resultId, bank) }
        val done = { vm.speech.stop(); reviewing = false }
        BackHandler(onBack = done)
        if (result == null) {
            Column {
                TextButton(done) { Text("‹ К результатам") }
                Text("Материал изменился. Баллы сохранены в истории, подробный разбор этой версии недоступен.")
            }
        } else key(resultId) { ListeningReview(vm, result, done) }
        return
    }

    BackHandler(onBack = close)
    val pool = remember(vm.level, bank) { bank.filter { it.band == vm.level } }
    val count = pool.sumOf { it.questions.size }
    val historyRows = remember(resultId, history) { history.summaries() }
    val formatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault()) }
    var minutes by rememberSaveable(vm.level) { mutableIntStateOf(count) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TextButton(close) { Text("‹ Экзамены") }
            Text("Аудирование на время", style = MaterialTheme.typography.headlineSmall)
            Text("${hskLabel(vm.level)} · ${pool.size} аудиотекстов · вопросов: $count")
            Text("Авторская тренировка HanziFlow. Слушайте каждый текст до конца. Ответы можно менять до сдачи. Таймер продолжает идти после выхода.")
            if (invalidated) Text("Состав заданий изменился. Предыдущую незавершённую попытку восстановить не удалось.")
        }
        item {
            Text("Продолжительность · $minutes мин")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf((count + 1) / 2, count, count * 2).distinct().forEach { n ->
                    FilterChip(minutes == n, { minutes = n }, { Text("$n мин") })
                }
            }
            Button({
                if (!vm.speech.available) {
                    vm.message("Для тренировки нужен установленный офлайн-голос Mandarin. Проверьте настройки синтеза речи Android.")
                } else if (test == null) {
                    val clock = PracticeClock(System.currentTimeMillis(), SystemClock.elapsedRealtime(), minutes * 60_000L, history.boot)
                    val next = TimedListening(clock, pool.shuffled())
                    history.save(next)
                    invalidated = false
                    test = next
                }
            }, Modifier.fillMaxWidth(), enabled = count > 0) { Text("Начать тренировку") }
        }
        if (historyRows.isNotEmpty()) item { Text("История попыток", style = MaterialTheme.typography.titleLarge) }
        items(historyRows, key = { it.first }) { (id, summary) ->
            val parts = summary.split(' ')
            val date = parts.firstOrNull()?.toLongOrNull() ?: return@items
            val band = parts.getOrNull(1)?.toIntOrNull() ?: return@items
            if (parts.size == 5) {
                OutlinedButton({ resultId = id; reviewing = true }, Modifier.fillMaxWidth()) {
                    Text("${formatter.format(Instant.ofEpochMilli(date))} · ${hskLabel(band)} · ${parts[2]}/${parts[3]}" +
                        if (parts[4] == "true") " · Время вышло" else " · Разбор")
                }
            }
        }
    }
}

@Composable private fun ActiveListening(
    vm: HanziViewModel, session: TimedListening, history: ListeningHistory,
    close: () -> Unit, save: ((TimedListening, Long) -> TimedListening) -> Unit, finish: (Boolean) -> Unit,
) {
    val clock = session.clock
    var remaining by remember(clock) { mutableLongStateOf(history.remaining(clock)) }
    val latestFinish by rememberUpdatedState(finish)
    var confirming by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(clock) {
        while (remaining > 0L) {
            delay((remaining - 1) % 1000 + 1)
            remaining = history.remaining(clock)
        }
        latestFinish(true)
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("Завершить тренировку?") },
        text = { Text("Ответов: ${session.choices.size} из ${session.total}. Пропуски останутся без баллов.") },
        confirmButton = { TextButton({ finish(history.remaining(clock) == 0L) }) { Text("Сдать") } },
        dismissButton = { TextButton({ confirming = false }) { Text("Продолжить") } },
    )
    val seconds = (remaining + 999) / 1000
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(close) { Text("Выйти") }
            Text("%02d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60), style = MaterialTheme.typography.headlineMedium)
            TextButton({ confirming = true }) { Text("Завершить") }
        }
        Text("${hskLabel(session.current.band)} · Текст ${session.index + 1} из ${session.passages.size} · Ответов ${session.choices.size}/${session.total}")
        key(session.current.id) {
            val passage = session.current
            var heard by remember { mutableStateOf(false) }
            var playing by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf(false) }
            DisposableEffect(Unit) { onDispose { vm.speech.stop() } }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    playing = true
                    error = false
                    if (!vm.speak(passage.lines.joinToString(" ") { it.text.hanzi }, 1f) { success ->
                        playing = false
                        if (success) heard = true else error = true
                    }) { playing = false; error = true }
                }, Modifier.fillMaxWidth(), enabled = !playing) {
                    Text(if (playing) "Идёт озвучивание…" else if (heard) "Прослушать ещё раз" else "Слушать")
                }
                if (error) Text("Озвучивание прервано. Повторите воспроизведение.", color = MaterialTheme.colorScheme.error)
                for (question in passage.questions) {
                    Text(question.prompt, style = MaterialTheme.typography.titleMedium)
                    val choice = session.choices[passage.keyOf(question)]
                    for (index in session.optionOrder(question)) {
                        OutlinedButton({
                            save { current, time -> current.choose(passage.id, question.id, index, heard, time) }
                        }, Modifier.fillMaxWidth(), enabled = heard) {
                            Text((if (choice == index) "✓ " else "") + question.options[index])
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ save { current, _ -> current.copy(index = current.index - 1) } }, Modifier.weight(1f), enabled = session.index > 0) { Text("Назад") }
                    Button({
                        if (session.index == session.passages.lastIndex) confirming = true
                        else save { current, _ -> current.copy(index = current.index + 1) }
                    }, Modifier.weight(1f)) { Text(if (session.index == session.passages.lastIndex) "Сдать" else "Далее") }
                }
            }
        }
    }
}

@Composable private fun ListeningReview(vm: HanziViewModel, session: TimedListening, done: () -> Unit) {
    var reading by remember { mutableStateOf<LessonTriple?>(null) }
    val line = reading
    if (line != null) {
        BackHandler { reading = null }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            LifeReadingPractice(vm, LifeLine(1, "", line.hanzi, line.pinyin, line.russian)) { reading = null }
        }
        return
    }
    val score = session.score()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TextButton(done) { Text("‹ К результатам") }
            Text("${hskLabel(session.current.band)} · Тренировочная оценка ${score.correct}/${score.total}", style = MaterialTheme.typography.headlineSmall)
            Text("Ошибок: ${score.wrong} · Пропущено: ${score.skipped}")
            for (kind in ListeningPassageKind.entries) {
                val part = session.score(kind)
                val label = if (kind == ListeningPassageKind.SENTENCE) "Фразы" else "Диалоги"
                Text("$label · ${part.correct}/${part.total}")
            }
            val weak = session.passages.filter { p -> p.questions.any { session.choices[p.keyOf(it)] != it.correctIndex } }
            if (weak.isNotEmpty()) Text("Повторите темы: " + weak.joinToString { it.title })
        }
        items(session.passages, key = { it.id }) { passage ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider()
                Text(passage.title, style = MaterialTheme.typography.titleLarge)
                val text = passage.lines.joinToString(" ") { it.text.hanzi }
                Row {
                    TextButton({ vm.speak(text) }) { Text("Слушать целиком") }
                    TextButton({ vm.speak(text, .7f) }) { Text("Медленно") }
                }
                for (question in passage.questions) {
                    Text(question.prompt, style = MaterialTheme.typography.titleMedium)
                    ListeningAnswerReview(vm, question, session.choices[passage.keyOf(question)])
                }
                ListeningTranscript(vm, passage, false) { vm.speech.stop(); reading = passage.lines[it].text }
            }
        }
    }
}
