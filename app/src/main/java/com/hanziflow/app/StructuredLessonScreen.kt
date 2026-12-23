package com.hanziflow.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanziflow.core.*
import java.time.LocalDate

private val stages = listOf("Введение", "Лексика", "Грамматика", "Чтение", "Аудирование", "Закрепление", "Речь и письмо", "Итоги")

/** Small versioned local record; never stores audio or the student's free text. */
private class LessonProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("structured_lessons_v1", Context.MODE_PRIVATE)
    private fun key(lesson: StructuredLesson, suffix: String) = "${lesson.id}.$suffix"
    private fun listeningPassageIds(lesson: StructuredLesson): Set<String> = lesson.questions
        .filter { it.kind == LessonQuestionKind.LISTENING }.mapNotNull { it.passageId }.toSet()
    fun read(lesson: StructuredLesson): LessonProgress {
        val answers = lesson.questions.mapNotNull { question ->
            val value = runCatching { prefs.getInt(key(lesson, "answer.${question.id}"), -1) }.getOrDefault(-1)
            if (value in question.options.indices) question.id to value else null
        }.toMap()
        return LessonProgress(
            answers,
            runCatching { prefs.getBoolean(key(lesson, "speaking"), false) }.getOrDefault(false),
            runCatching { prefs.getBoolean(key(lesson, "writing"), false) }.getOrDefault(false),
            listeningPassageIds(lesson).filter { id ->
                runCatching { prefs.getBoolean(key(lesson, "assisted.$id"), false) }.getOrDefault(false)
            }.toSet(),
        )
    }
    fun save(
        lesson: StructuredLesson, progress: LessonProgress, nextAttempt: Long? = null,
        journal: List<QueuedObjectiveMistake> = emptyList(), listeningAnswer: Pair<String, LocalDate>? = null,
    ) {
        val editor = prefs.edit()
        lesson.questions.forEach { question ->
            val value = progress.answers[question.id]
            if (value != null && value in question.options.indices) editor.putInt(key(lesson, "answer.${question.id}"), value)
            else editor.remove(key(lesson, "answer.${question.id}"))
        }
        listeningPassageIds(lesson).forEach { id ->
            if (id in progress.assistedListeningPassageIds) editor.putBoolean(key(lesson, "assisted.$id"), true)
            else editor.remove(key(lesson, "assisted.$id"))
        }
        if (nextAttempt != null) {
            editor.putLong(key(lesson, "journalAttempt"), nextAttempt)
            lesson.questions.forEach { q -> editor.remove(key(lesson, "listeningDay.${q.id}")) }
        }
        listeningAnswer?.let { (questionId, day) -> editor.putString(key(lesson, "listeningDay.$questionId"), day.toString()) }
        stageObjectiveMistakes(editor, journal)
        editor.putBoolean(key(lesson, "speaking"), progress.speakingDone)
            .putBoolean(key(lesson, "writing"), progress.writingDone).apply()
    }
    fun attempt(lesson: StructuredLesson): Long =
        runCatching { prefs.getLong(key(lesson, "journalAttempt"), 0L) }.getOrDefault(0L).coerceAtLeast(0L)
    fun listeningDay(lesson: StructuredLesson, questionId: String): LocalDate? =
        runCatching { prefs.getString(key(lesson, "listeningDay.$questionId"), null)?.let(LocalDate::parse) }.getOrNull()
    fun stage(lesson: StructuredLesson): Int =
        runCatching { prefs.getInt(key(lesson, "stage"), 0) }.getOrDefault(0).coerceIn(stages.indices)
    fun stage(lesson: StructuredLesson, value: Int) {
        prefs.edit().putInt(key(lesson, "stage"), value.coerceIn(stages.indices)).apply()
    }
}

@Composable private fun LessonPanel(title: String, body: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            body()
        }
    }
}

@Composable private fun LessonTripleView(vm: HanziViewModel, triple: LessonTriple, interactive: Boolean = false) {
    if (triple.hanzi.isNotBlank()) {
        if (interactive) InteractiveLessonText(vm, triple.hanzi)
        else Text(triple.hanzi, fontSize = 23.sp, lineHeight = 32.sp)
        if (triple.pinyin.isNotBlank()) Text(triple.pinyin, color = MaterialTheme.colorScheme.primary)
    }
    Text(triple.russian)
}

@Composable private fun LessonAudio(vm: HanziViewModel, text: String, onPlayed: (() -> Unit)? = null) {
    val available = !vm.recording && !vm.playing && !vm.speechCheck.busy
    val finish: ((Boolean) -> Unit)? = onPlayed?.let { played -> { success -> if (success) played() } }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { vm.speak(text, 1f, finish) },
            enabled = available, modifier = Modifier.weight(1f),
        ) { Text("Слушать") }
        OutlinedButton(
            onClick = { vm.speak(text, .7f, finish) },
            enabled = available, modifier = Modifier.weight(1f),
        ) { Text("0.7×") }
    }
}

@Composable fun StructuredLessonScreen(vm: HanziViewModel, initialId: String = "") {
    val context = LocalContext.current
    val store = remember(context) { LessonProgressStore(context) }
    var selectedId by rememberSaveable(initialId) { mutableStateOf(initialId) }
    var lessonBand by rememberSaveable { mutableIntStateOf(0) }
    val lessons = vm.structuredLessons
    val curriculum = vm.curriculum
    val selected = lessons.firstOrNull { it.id == selectedId }
    if (lessons.isEmpty() || curriculum == null) {
        Column(Modifier.fillMaxSize().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Учебная программа", style = MaterialTheme.typography.headlineSmall)
            val error = vm.structuredLessonError.ifBlank { vm.curriculumError }
            if (error.isBlank()) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Загрузка уроков и словаря…")
            } else {
                Text(error, color = MaterialTheme.colorScheme.error)
                OutlinedButton({ vm.loadStructuredLessons(); vm.loadCurriculum() }) { Text("Повторить") }
            }
        }
        return
    }
    // A restored selection is subject to the same validation as a lesson opened from the list.
    val lesson = remember(selected, curriculum) {
        selected?.takeIf { invalidLessonReferences(it, curriculum).isEmpty() }
    }
    if (lesson == null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Учебная программа", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            val bands = lessons.map { it.band }.distinct().sorted()
            val filter = lessonBand.takeIf { it in bands } ?: 0
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf(0) + bands).forEach { band ->
                    FilterChip(
                        selected = filter == band,
                        onClick = { lessonBand = band },
                        label = { Text(if (band == 0) "Все" else hskLabel(band)) }
                    )
                }
            }
            val visible = lessons.filter { filter == 0 || it.band == filter }.sortedBy { it.band }
            Text("Показано уроков: ${visible.size} из ${lessons.size}")
            visible.forEach { item ->
                val errors = remember(item, curriculum) { invalidLessonReferences(item, curriculum) }
                val progress = store.read(item)
                val (correct, total) = lessonScore(item, progress)
                LessonPanel("${hskLabel(item.band)} · ${item.minutes} мин") {
                    Text(item.title.hanzi, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(item.title.pinyin, color = MaterialTheme.colorScheme.primary)
                    Text(item.title.russian, style = MaterialTheme.typography.titleMedium)
                    Text(item.goal)
                    Text("${item.vocabulary.size} слов · ${item.grammar.size} темы · ${item.questions.size} проверяемых заданий")
                    val assisted = if (progress.assistedListeningPassageIds.isNotEmpty()) " · использована текстовая подсказка" else ""
                    Text(if (lessonComplete(item, progress)) "Этапы выполнены · $correct/$total$assisted" else "Ответов: ${progress.answers.size}/$total$assisted")
                    if (errors.isNotEmpty()) Text("Ошибка связи с программой: ${errors.joinToString()}", color = MaterialTheme.colorScheme.error)
                    Button(
                        onClick = { selectedId = item.id },
                        enabled = errors.isEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (progress.answers.isEmpty() && store.stage(item) == 0) "Начать урок" else "Продолжить урок") }
                }
            }
            Text("Материалы оригинальные; языковая редакторская проверка специалистом ещё требуется.", style = MaterialTheme.typography.bodySmall)
        }
        return
    }

    BackHandler { vm.erase(); selectedId = "" }
    key(lesson.id) {
        GuidedStructuredLesson(vm, lesson, store) { vm.erase(); selectedId = "" }
    }
}

@Composable private fun GuidedStructuredLesson(vm: HanziViewModel, lesson: StructuredLesson, store: LessonProgressStore, close: () -> Unit) {
    var progress by remember(lesson.id) { mutableStateOf(store.read(lesson)) }
    var journalAttempt by remember(lesson.id) { mutableLongStateOf(store.attempt(lesson)) }
    var stage by remember(lesson.id) { mutableIntStateOf(store.stage(lesson)) }
    var confirmReset by remember { mutableStateOf(false) }
    var writingText by remember { mutableStateOf("") }
    var readingPractice by remember(lesson.id) { mutableStateOf<LessonTriple?>(null) }
    var grammarSerial by rememberSaveable(lesson.id) { mutableIntStateOf(0) }
    var showReadingPinyin by rememberSaveable(lesson.id) { mutableStateOf(true) }
    var showReadingRussian by rememberSaveable(lesson.id) { mutableStateOf(true) }
    val (correct, total) = lessonScore(lesson, progress)
    val complete = lessonComplete(lesson, progress)
    val missedSerials = remember(lesson, progress.answers) {
        lesson.questions.filter { q -> progress.answers[q.id]?.let { it != q.correctIndex } == true }
            .mapNotNull { it.reviewSerial }.distinct().sorted()
    }
    // Reconcile saved mistakes on re-entry; insertion is idempotent and never grades existing cards.
    LaunchedEffect(lesson.id, missedSerials) {
        val pending = missedSerials.filterNot { vm.reviews.containsKey("hsk25-$it") }
        if (pending.isNotEmpty()) vm.addLessonWords(pending, announce = false)
    }
    DisposableEffect(lesson.id) {
        onDispose { vm.erase() }
    }
    fun changeStage(next: Int) {
        vm.erase()
        stage = next.coerceIn(stages.indices)
        store.stage(lesson, stage)
    }
    fun update(next: LessonProgress) {
        progress = next
        store.save(lesson, next)
    }
    fun answer(question: LessonQuestion, option: Int) {
        if (option !in question.options.indices || progress.answers.containsKey(question.id)) return
        val next = progress.copy(answers = progress.answers + (question.id to option))
        val today = LocalDate.now()
        val listening = question.kind == LessonQuestionKind.LISTENING
        val pending = if (listening) {
            val passage = lesson.questions.filter { it.kind == LessonQuestionKind.LISTENING && it.passageId == question.passageId }
            if (passage.all { it.id in next.answers }) {
                val assisted = question.passageId?.let { it in next.assistedListeningPassageIds } == true
                passage.mapNotNull { q ->
                    val date = if (q.id == question.id) today else store.listeningDay(lesson, q.id)
                    val answer = next.answers[q.id]?.takeIf { it != q.correctIndex }
                    if (date != null && answer != null) QueuedObjectiveMistake(lessonMistake(lesson, q, answer, journalAttempt, assisted), date) else null
                }
            } else emptyList()
        } else if (option != question.correctIndex) {
            listOf(QueuedObjectiveMistake(lessonMistake(lesson, question, option, journalAttempt), today))
        } else emptyList()
        progress = next
        store.save(lesson, next, journal = pending, listeningAnswer = if (listening) question.id to today else null)
        if (pending.isNotEmpty()) vm.deliverObjectiveMistakes()
    }
    if (grammarSerial != 0) {
        val topic = vm.grammarContent?.topics?.get(grammarSerial)
        val official = vm.curriculum?.grammar?.firstOrNull { it.serial == grammarSerial }
        val back = { vm.stopAudio(); grammarSerial = 0 }
        BackHandler(onBack = back)
        if (topic != null && official != null) {
            key(grammarSerial) {
                GrammarTopicDetail(vm, official, topic, back, "‹ К уроку") { serial ->
                    if (vm.grammarContent?.topics?.containsKey(serial) == true) grammarSerial = serial
                    else vm.message("Для темы №$serial пока доступна только запись в указателе.")
                }
            }
        } else {
            TextButton(back) { Text("‹ К уроку") }
        }
        return
    }
    readingPractice?.let { triple ->
        val done = { vm.erase(); readingPractice = null }
        BackHandler(onBack = done)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(done) { Text("‹ К уроку") }
            Text(lesson.title.russian, style = MaterialTheme.typography.titleLarge)
            LifeReadingPractice(vm, LifeLine(1, "", triple.hanzi, triple.pinyin, triple.russian), done)
        }
        return
    }
    val initialDone = progress.answers.size + (if (progress.speakingDone) 1 else 0) + (if (progress.writingDone) 1 else 0)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(close) { Text("‹ Все уроки") }
        Text(lesson.title.russian, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("${hskLabel(lesson.band)} · Этап ${stage + 1} из ${stages.size}: ${stages[stage]}", style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(progress = { initialDone.toFloat() / (total + 2) }, modifier = Modifier.fillMaxWidth())
        Text("Ответов ${progress.answers.size}/$total · самооценка ${(if (progress.speakingDone) 1 else 0) + (if (progress.writingDone) 1 else 0)}/2", style = MaterialTheme.typography.bodySmall)
        key(stage) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (stage) {
                    0 -> {
                        LessonPanel("Цель и разминка") {
                            LessonTripleView(vm, lesson.title)
                            Text("Цель: ${lesson.goal}")
                            Text("Что нужно знать: ${lesson.prerequisites}")
                            Text("Рекомендуемое время: ${lesson.minutes} минут")
                            HorizontalDivider()
                            LessonTripleView(vm, lesson.warmup, interactive = true)
                            LessonAudio(vm, lesson.warmup.hanzi)
                            Text("Попробуйте ответить вслух самостоятельно; правильного единственного ответа здесь нет.", style = MaterialTheme.typography.bodySmall)
                        }
                        LessonPanel("Маршрут урока") {
                            stages.forEachIndexed { index, title -> Text("${index + 1}. $title") }
                        }
                    }
                    1 -> {
                        Text("Лексика в контексте · HSK 2025. Разбор иероглифов — учебная подсказка, не историческая этимология.")
                        lesson.vocabulary.forEach { word ->
                            LessonPanel("№${word.serial} · ${word.expression.hanzi}") {
                                LessonTripleView(vm, word.expression)
                                Text("EN: ${word.english}")
                                vm.curriculum?.byId?.get("hsk25-${word.serial}")?.let { Text(it.word.pos, style = MaterialTheme.typography.labelMedium) }
                                Text("Употребление: ${word.context}")
                                Text("Компоненты: ${word.components}")
                                LessonAudio(vm, word.expression.hanzi)
                                Text("Пример", fontWeight = FontWeight.SemiBold)
                                LessonTripleView(vm, word.example, interactive = true)
                                LessonAudio(vm, word.example.hanzi)
                                OutlinedButton(onClick = { vm.addLessonWords(listOf(word.serial)) }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (vm.reviews.containsKey("hsk25-${word.serial}")) "В повторении · сохранить" else "Добавить в повторение")
                                }
                            }
                        }
                        Button({ vm.addLessonWords(lesson.vocabulary.map { it.serial }) }, Modifier.fillMaxWidth()) { Text("Добавить всю лексику в SRS") }
                    }
                    2 -> lesson.grammar.forEach { grammar ->
                        LessonPanel("Грамматика · №${grammar.serial}") {
                            LessonTripleView(vm, grammar.pattern)
                            Text("Формула: ${grammar.formula}", fontWeight = FontWeight.Bold)
                            Text(grammar.explanation)
                            Text("Сравнение: ${grammar.contrast}")
                            Text("Типичная ошибка: ${grammar.mistake}")
                            if (vm.grammarContent?.topics?.containsKey(grammar.serial) == true) {
                                OutlinedButton({ vm.stopAudio(); grammarSerial = grammar.serial }) {
                                    Text("Открыть подробный разбор и мини-тест")
                                }
                            }
                            grammar.examples.forEach { example ->
                                HorizontalDivider()
                                LessonTripleView(vm, example, interactive = true)
                                LessonAudio(vm, example.hanzi)
                            }
                        }
                    }
                    3 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = showReadingPinyin, onClick = { showReadingPinyin = !showReadingPinyin }, label = { Text("Pinyin") })
                            FilterChip(selected = showReadingRussian, onClick = { showReadingRussian = !showReadingRussian }, label = { Text("Перевод") })
                        }
                        Text("Нажмите на китайский фрагмент, чтобы открыть словарную статью. Сегментация слов пока основана на словаре, а не контекстной модели.", style = MaterialTheme.typography.bodySmall)
                        val listeningIds = lesson.questions.filter { it.kind == LessonQuestionKind.LISTENING }.mapNotNull { it.passageId }.toSet()
                        // Listening passages are never displayed here, even when they are dialogues.
                        lesson.passages.filterNot { it.id in listeningIds }.forEach { passage ->
                            LessonPanel(passage.title) {
                                LessonAudio(vm, passage.lines.joinToString(" ") { it.text.hanzi })
                                passage.lines.forEach { line ->
                                    Text(line.speaker, style = MaterialTheme.typography.labelMedium)
                                    InteractiveLessonText(vm, line.text.hanzi)
                                    if (showReadingPinyin) Text(line.text.pinyin, color = MaterialTheme.colorScheme.primary)
                                    if (showReadingRussian) Text(line.text.russian)
                                    LessonAudio(vm, line.text.hanzi)
                                    TextButton({ vm.erase(); readingPractice = line.text }) { Text("Читать вслух и тренировать тоны") }
                                }
                            }
                            lesson.questions.filter { it.kind == LessonQuestionKind.READING && it.passageId == passage.id }.forEach {
                                LessonQuestionCard(vm, it, progress.answers[it.id], true) { choice -> answer(it, choice) }
                            }
                        }
                    }
                    4 -> {
                        Text("Сначала слушайте, затем отвечайте. Используется установленный локальный синтетический Mandarin TTS, не запись носителя.")
                        val listening = lesson.questions.filter { it.kind == LessonQuestionKind.LISTENING }
                        listening.groupBy { it.passageId }.forEach { (passageId, questions) ->
                            val passage = lesson.passages.first { it.id == passageId }
                            var played by remember(passage.id) { mutableStateOf(false) }
                            val showHint = passage.id in progress.assistedListeningPassageIds
                            val allAnswered = questions.all { progress.answers.containsKey(it.id) }
                            LessonPanel("Аудирование · ${passage.title}") {
                                LessonAudio(vm, passage.lines.joinToString(" ") { it.text.hanzi }) { played = true }
                                if (!allAnswered && !showHint) {
                                    if (!played) Text("Прослушайте аудио до конца перед ответом.")
                                    TextButton({ update(progress.copy(assistedListeningPassageIds = progress.assistedListeningPassageIds + passage.id)) }) {
                                        Text("Нет звука? Открыть текст как подсказку")
                                    }
                                }
                                if (showHint || allAnswered) {
                                    Text(if (showHint) "Текстовая подсказка: все ответы к этому тексту отмечаются как самопроверка чтения, не проверка слуха." else "Текст после ответов", fontWeight = FontWeight.SemiBold)
                                    passage.lines.forEach { line ->
                                        LessonTripleView(vm, line.text, interactive = true)
                                        TextButton({ vm.erase(); readingPractice = line.text }) { Text("Читать вслух и тренировать тоны") }
                                    }
                                } else Text("Текст скрыт до ответа на вопросы.", style = MaterialTheme.typography.bodySmall)
                            }
                            questions.forEach { question ->
                                LessonQuestionCard(vm, question, progress.answers[question.id], played || showHint || allAnswered,
                                    reveal = allAnswered || showHint) { answer(question, it) }
                            }
                        }
                    }
                    5 -> {
                        lesson.questions.filter { it.kind in setOf(LessonQuestionKind.VOCABULARY, LessonQuestionKind.GRAMMAR) }.forEach { question ->
                            LessonQuestionCard(vm, question, progress.answers[question.id], true) { answer(question, it) }
                        }
                        Text("Ошибочные ответы в заданиях на конкретные слова добавляют соответствующие карточки в SRS; оценки уже изученных карточек не изменяются.", style = MaterialTheme.typography.bodySmall)
                    }
                    6 -> {
                        lesson.tasks.forEach { task ->
                            LessonPanel(if (task.kind == LessonTaskKind.SPEAKING) "Устная практика" else "Письменная практика") {
                                var showSample by rememberSaveable(task.kind.name) { mutableStateOf(false) }
                                LessonTripleView(vm, task.prompt)
                                Text("Критерии самопроверки: ${task.criteria}")
                                if (task.kind == LessonTaskKind.SPEAKING) {
                                    LessonAudio(vm, task.prompt.hanzi)
                                    LessonSpeakingRecorder(vm)
                                } else {
                                    OutlinedTextField(
                                        value = writingText, onValueChange = { writingText = it.take(1000) },
                                        label = { Text("Ваш ответ · до 1000 символов") },
                                        minLines = 4, modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text("Черновик не записывается в базу и не передаётся наружу.", style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedButton({ showSample = !showSample }, Modifier.fillMaxWidth()) { Text(if (showSample) "Скрыть пример" else "Показать пример для сверки") }
                                if (showSample) {
                                    LessonTripleView(vm, task.sample, interactive = true)
                                    LessonAudio(vm, task.sample.hanzi)
                                }
                                val checked = if (task.kind == LessonTaskKind.SPEAKING) progress.speakingDone else progress.writingDone
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = checked, onCheckedChange = { flag ->
                                        update(if (task.kind == LessonTaskKind.SPEAKING) progress.copy(speakingDone = flag) else progress.copy(writingDone = flag))
                                    })
                                    Text("Выполнил(а) и сверил(а) по критериям")
                                }
                                Text("Самооценка, не автоматическая проверка произношения или письма.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    else -> {
                        LessonPanel("Результат урока") {
                            Text("$correct из $total верных ответов", style = MaterialTheme.typography.headlineSmall)
                            if (progress.assistedListeningPassageIds.isNotEmpty()) {
                                Text("Общий результат включает ответы с текстовой подсказкой.", style = MaterialTheme.typography.bodySmall)
                            }
                            LessonQuestionKind.entries.forEach { kind ->
                                if (kind == LessonQuestionKind.LISTENING) {
                                    val score = lessonListeningScore(lesson, progress)
                                    Text("Аудирование: отвечено ${score.answeredWithoutText + score.answeredWithText}/${score.total}")
                                    if (score.answeredWithoutText > 0) {
                                        Text("Без текстовой подсказки: ${score.correctWithoutText}/${score.answeredWithoutText} верно")
                                    }
                                    if (score.answeredWithText > 0) {
                                        Text("С текстовой подсказкой (понимание текста): ${score.correctWithText}/${score.answeredWithText} верно")
                                    }
                                } else {
                                    val qs = lesson.questions.filter { it.kind == kind }
                                    val answered = qs.count { progress.answers.containsKey(it.id) }
                                    val right = qs.count { progress.answers[it.id] == it.correctIndex }
                                    Text("${questionLabel(kind)}: $right/${qs.size} · отвечено $answered")
                                }
                            }
                            Text(if (complete) "Все объективные задания и обе самопроверки выполнены." else "Урок ещё не завершён: ответьте на все вопросы и отметьте обе самопроверки.")
                            Text("Это результат учебного задания, не официальный балл HSK или HSKK. Прослушивание с подсказкой не измеряет навык слуха.")
                            if (missedSerials.isNotEmpty()) {
                                Text("Слова для повторения: ${lesson.vocabulary.filter { it.serial in missedSerials }.joinToString { it.expression.hanzi }}.")
                            }
                            OutlinedButton({ vm.addLessonWords(lesson.vocabulary.map { it.serial }) }, Modifier.fillMaxWidth()) { Text("Сохранить лексику в SRS") }
                            OutlinedButton({ confirmReset = true }, Modifier.fillMaxWidth()) { Text("Пройти урок заново") }
                        }
                        LessonPanel("Домашняя практика") {
                            Text("Повторите слова в SRS, перескажите диалог без pinyin и составьте новый письменный ответ на тему урока.")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ changeStage(stage - 1) }, enabled = stage > 0, modifier = Modifier.weight(1f)) { Text("Назад") }
            Button(
                onClick = { if (stage == stages.lastIndex) close() else changeStage(stage + 1) },
                modifier = Modifier.weight(1f),
            ) { Text(if (stage == stages.lastIndex) "К урокам" else "Далее") }
        }
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Пройти заново?") },
        text = { Text("Будут сброшены только ответы и самопроверки этого урока. Карточки SRS и остальной прогресс сохранятся.") },
        confirmButton = { TextButton({
            journalAttempt = journalAttempt.coerceAtMost(Long.MAX_VALUE - 1) + 1
            progress = LessonProgress()
            store.save(lesson, progress, nextAttempt = journalAttempt)
            writingText = ""; changeStage(0); confirmReset = false
        }) { Text("Сбросить") } },
        dismissButton = { TextButton({ confirmReset = false }) { Text("Отмена") } },
    )
}

private fun lessonMistake(lesson: StructuredLesson, question: LessonQuestion, choice: Int, attempt: Long, assisted: Boolean = false): ObjectiveMistake {
    val source = when (question.kind) {
        LessonQuestionKind.VOCABULARY -> ErrorJournalSource.LESSON_VOCABULARY
        LessonQuestionKind.GRAMMAR -> ErrorJournalSource.LESSON_GRAMMAR
        LessonQuestionKind.READING -> ErrorJournalSource.LESSON_READING
        LessonQuestionKind.LISTENING -> if (assisted) ErrorJournalSource.LESSON_LISTENING_ASSISTED else ErrorJournalSource.LESSON_LISTENING
    }
    return ObjectiveMistake(
        source = source, itemId = "${lesson.id}:${question.id}", attemptId = "l-$attempt",
        context = listOf(lesson.title.russian, question.prompt.hanzi, question.prompt.russian).filter { it.isNotBlank() }.joinToString("\n"),
        selectedAnswer = question.options[choice], correctAnswer = question.options[question.correctIndex], explanation = question.explanation,
    )
}

private fun questionLabel(kind: LessonQuestionKind): String = when (kind) {
    LessonQuestionKind.VOCABULARY -> "Лексика"
    LessonQuestionKind.GRAMMAR -> "Грамматика"
    LessonQuestionKind.READING -> "Чтение"
    LessonQuestionKind.LISTENING -> "Аудирование"
}

@Composable private fun LessonQuestionCard(vm: HanziViewModel, question: LessonQuestion, selected: Int?, enabled: Boolean, reveal: Boolean = true, answer: (Int) -> Unit) {
    LessonPanel(questionLabel(question.kind)) {
        LessonTripleView(vm, question.prompt)
        question.options.forEachIndexed { index, option ->
            OutlinedButton(
                onClick = { answer(index) }, enabled = enabled && selected == null, modifier = Modifier.fillMaxWidth(),
            ) { Text("${'A' + index}. $option" + if (index == selected) " · выбрано" else "") }
        }
        if (selected != null && reveal) {
            Text(
                if (selected == question.correctIndex) "Верно" else "Неверно",
                fontWeight = FontWeight.Bold,
                color = if (selected == question.correctIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Text("Ваш ответ: ${question.options[selected]}")
            Text("Правильный ответ: ${question.options[question.correctIndex]}", fontWeight = FontWeight.Medium)
            Text(question.explanation)
        }
    }
}

@Composable private fun LessonSpeakingRecorder(vm: HanziViewModel) {
    val context = LocalContext.current
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && !vm.recording && !vm.playing) vm.record(15)
        else if (!granted) vm.message("Микрофон недоступен")
    }
    DisposableEffect(Unit) { onDispose { vm.erase() } }
    Text("Запишите до 15 секунд и прослушайте себя. Длинный ответ можно потренировать по частям; записи только в памяти.")
    Button(
        onClick = {
            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.record(15)
            else mic.launch(Manifest.permission.RECORD_AUDIO)
        },
        enabled = !vm.recording && !vm.playing && !vm.speechCheck.busy, modifier = Modifier.fillMaxWidth(),
    ) { Text(if (vm.recording) "Запись…" else "Записать фрагмент") }
    if (vm.recording) OutlinedButton(vm::stopAudio, Modifier.fillMaxWidth()) { Text("Отменить запись") }
    if (vm.samples != null && !vm.recording) {
        OutlinedButton(vm::play, Modifier.fillMaxWidth(), enabled = !vm.playing) { Text(if (vm.playing) "Воспроизведение…" else "Прослушать себя") }
        TextButton(vm::erase) { Text("Удалить запись") }
    }
}
