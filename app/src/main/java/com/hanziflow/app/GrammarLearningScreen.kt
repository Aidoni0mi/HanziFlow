package com.hanziflow.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanziflow.core.*
import java.time.LocalDate

private enum class GrammarFilter(val label: String) {
    ALL("Все"), WITH_LESSON("С уроками"), FAVORITES("Избранное"), REVIEW("На повторение"),
    READ("Прочитано"), PASSED("Тест пройден"), MISTAKES("С ошибками")
}
private val grammarTabs = listOf("Объяснение", "Формула", "Примеры", "Сравнение", "Ошибки", "Практика", "Тест", "Связанные темы")

private fun reviewLabel(status: GrammarReviewStatus): String = when (status) {
    GrammarReviewStatus.DRAFT -> "Авторский материал · языковая редактура требуется"
    GrammarReviewStatus.AI_REVIEWED -> "Проверено ИИ · редактура специалистом требуется"
    GrammarReviewStatus.EXPERT_REVIEWED -> "Проверено специалистом"
}

@Composable private fun GrammarPanel(title: String, body: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            body()
        }
    }
}

@Composable internal fun GrammarLearningScreen(vm: HanziViewModel, initialSerial: Int = 0, initialFilter: String = "") {
    var cumulative by rememberSaveable { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedSerial by rememberSaveable(initialSerial) { mutableIntStateOf(initialSerial) }
    var legacy by rememberSaveable { mutableStateOf(false) }
    var showCoverage by rememberSaveable { mutableStateOf(false) }
    var filterName by rememberSaveable(initialFilter) { mutableStateOf(if (initialFilter == "lessons") GrammarFilter.WITH_LESSON.name else GrammarFilter.ALL.name) }
    val filter = GrammarFilter.valueOf(filterName)
    val data = vm.curriculum
    val content = vm.grammarContent
    val topics = content?.topics.orEmpty()
    val progress = vm.grammarProgress.state
    val official = data?.grammar?.firstOrNull { it.serial == selectedSerial }

    if (legacy) {
        BackHandler { legacy = false }
        Column(Modifier.fillMaxSize()) {
            TextButton({ legacy = false }) { Text("‹ Грамматика HSK") }
            Box(Modifier.weight(1f)) { GrammarPracticeScreen(vm) }
        }
        return
    }
    if (official != null) {
        val close = { vm.stopAudio(); selectedSerial = 0 }
        BackHandler(onBack = close)
        key(official.serial) {
            val topic = topics[official.serial]
            if (topic == null) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(close) { Text("‹ Все темы") }
                    Text(official.title, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("${hskLabel(official.band)} · тема №${official.serial}")
                    Text(categoryLine(official))
                    if (content == null && vm.grammarContentError.isBlank()) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else if (vm.grammarContentError.isNotBlank()) {
                        Text(vm.grammarContentError, color = MaterialTheme.colorScheme.error)
                        OutlinedButton(vm::loadGrammarContent) { Text("Повторить загрузку") }
                    } else Text("Тема есть в официальном указателе. Развёрнутый авторский урок для неё пока отсутствует. Это не изученная тема.")
                    Text("Источник уровня: HSK 考试大纲 (2025).", style = MaterialTheme.typography.bodySmall)
                }
            } else GrammarTopicDetail(vm, official, topic, close) { serial -> vm.stopAudio(); selectedSerial = serial }
        }
        return
    }

    if (showCoverage) {
        BackHandler { showCoverage = false }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton({ showCoverage = false }) { Text("‹ Грамматика") }
            Text("Полнота грамматики", style = MaterialTheme.typography.headlineSmall)
            Text("Только новые темы каждого уровня. Авторский пакет не равен проверенной преподавателем программе.")
            content?.coverage?.bands?.forEach { band ->
                GrammarPanel(hskLabel(band.band)) {
                    Text("Авторских страниц: ${band.authored}/${band.required} · ещё нет: ${band.missing}")
                    Text("Проверка ИИ: ${band.aiReviewed} · специалист: ${band.expertReviewed}")
                    val read = topics.values.count { it.band == band.band && progress[it.serial]?.readExplanation == true }
                    val passed = topics.values.count { topic -> topic.band == band.band && topicPassed(topic, progress[topic.serial]) }
                    Text("Отмечено прочитанным: $read · мини-тест без ошибок: $passed")
                }
            }
            if (content == null) Text("Пакеты авторских уроков пока недоступны.")
        }
        return
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Грамматика HSK 3.0", style = MaterialTheme.typography.headlineSmall)
        LevelScope(vm, cumulative) { cumulative = it }
        if (data == null) { CurriculumLoading(vm); return@Column }
        if (content == null) {
            if (vm.grammarContentError.isBlank()) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Загрузка авторских уроков…") }
            else { Text(vm.grammarContentError, color = MaterialTheme.colorScheme.error); OutlinedButton(vm::loadGrammarContent) { Text("Повторить загрузку уроков") } }
        }
        OutlinedTextField(query, { query = it }, label = { Text("Конструкция, pinyin, русский, категория") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GrammarFilter.entries.forEach { option -> FilterChip(selected = option == filter, onClick = { filterName = option.name }, label = { Text(option.label) }) }
        }
        val scoped = remember(data, vm.level, cumulative) { data.grammar.filter { inScope(it.band, vm.level, cumulative) } }
        val today = LocalDate.now()
        val dueSerials = remember(vm.reviews, today) { vm.reviews.filterValues { !it.due.isAfter(today) }.keys }
        val text = query.trim()
        val normalized = searchKey(text)
        val shown = remember(scoped, topics, progress, dueSerials, filter, text, normalized) { scoped.filter { item ->
            val topic = topics[item.serial]
            val statusMatches = when (filter) {
                GrammarFilter.ALL -> true
                GrammarFilter.WITH_LESSON -> topic != null
                GrammarFilter.FAVORITES -> progress[item.serial]?.favorite == true
                GrammarFilter.REVIEW -> grammarReviewId(item.serial) in dueSerials && topic != null
                GrammarFilter.READ -> progress[item.serial]?.readExplanation == true
                GrammarFilter.PASSED -> topic != null && topicPassed(topic, progress[item.serial])
                GrammarFilter.MISTAKES -> topic != null && hasGrammarErrors(topic, progress[item.serial])
            }
            statusMatches && (text.isBlank() || listOf(item.title, item.type, item.category, item.detail, grammarCategoryRu(item.type), grammarCategoryRu(item.category), topic?.russianTitle.orEmpty(), topic?.pinyin.orEmpty(), topic?.rule.orEmpty()).any { it.contains(text, ignoreCase = true) } || (topic != null && normalized.isNotBlank() && searchKey(topic.pinyin).contains(normalized)))
        } }
        val authored = scoped.count { it.serial in topics }
        val passed = scoped.count { item -> topics[item.serial]?.let { topicPassed(it, progress[item.serial]) } == true }
        Text("${scoped.size} тем · найдено ${shown.size} · уроков $authored · тест без ошибок $passed", style = MaterialTheme.typography.labelMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ showCoverage = true }) { Text("Полнота по уровням") }
            TextButton({ legacy = true }) { Text("Старые 10 объяснений") }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shown, key = { it.serial }) { item ->
                val topic = topics[item.serial]
                val status = progress[item.serial]
                Card(onClick = { selectedSerial = item.serial }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(item.title, fontSize = 19.sp)
                        topic?.let { Text(it.russianTitle, fontWeight = FontWeight.Medium); Text(it.pinyin, color = MaterialTheme.colorScheme.primary) }
                        Text("${hskLabel(item.band)} · ${categoryLine(item)}", style = MaterialTheme.typography.bodySmall)
                        Text(when {
                            topic == null -> "Урок ещё не добавлен"
                            topicPassed(topic, status) -> "Мини-тест без ошибок${if (status?.favorite == true) " · ★" else ""}"
                            status?.readExplanation == true -> "Отмечено прочитанным${if (status.favorite) " · ★" else ""}"
                            else -> "Объяснение, практика, тест${if (status?.favorite == true) " · ★" else ""}"
                        }, color = if (topic == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (shown.isEmpty()) item { Text("Нет результатов для выбранного фильтра.") }
        }
    }
}

private fun categoryLine(item: SyllabusGrammar) = listOf(item.type, item.category, item.detail).filter { it.isNotBlank() }.joinToString(" / ") { grammarCategoryLabel(it) }

private fun topicPassed(topic: GrammarTopic, progress: GrammarStudyProgress?): Boolean {
    val testCount = topic.questions.count { it.kind == GrammarQuestionKind.TEST }
    return testCount > 0 && (progress?.bestTestCorrect ?: 0) >= testCount
}

private fun hasGrammarErrors(topic: GrammarTopic, progress: GrammarStudyProgress?): Boolean =
    progress != null && topic.questions.any { question ->
        val choice = progress.answers[question.id]
        choice != null && choice != question.correctIndex &&
            (question.kind == GrammarQuestionKind.PRACTICE || progress.submitted)
    }

@Composable internal fun GrammarTopicDetail(
    vm: HanziViewModel, official: SyllabusGrammar, topic: GrammarTopic, close: () -> Unit,
    backLabel: String = "‹ Все темы", openRelated: (Int) -> Unit,
) {
    var tab by rememberSaveable(topic.serial) { mutableIntStateOf(0) }
    val store = vm.grammarProgress
    val progress = store.get(topic.serial)
    fun save(next: GrammarStudyProgress, journal: List<QueuedObjectiveMistake> = emptyList()) {
        store.save(topic, next, journal)
        if (journal.isNotEmpty()) vm.deliverObjectiveMistakes()
    }
    val needsReview = hasGrammarErrors(topic, progress)
    val saved = grammarReviewId(topic.serial) in vm.reviews
    LaunchedEffect(topic.serial) {
        if (needsReview && !saved) vm.addGrammarReview(topic.serial, announce = false)
    }
    DisposableEffect(topic.serial) { onDispose { vm.stopAudio() } }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(close) { Text(backLabel) }
        Text(topic.russianTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(topic.chineseTitle, fontSize = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(topic.pinyin, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${hskLabel(topic.band)} · №${topic.serial} · ${categoryLine(official)}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton({ val current = store.get(topic.serial); save(current.copy(favorite = !current.favorite)) }, Modifier.weight(1f)) { Text(if (progress.favorite) "★ В избранном" else "☆ Избранное") }
            OutlinedButton({ vm.addGrammarReview(topic.serial) }, Modifier.weight(1f)) { Text(if (saved) "В SRS · сохранить" else "Добавить в SRS") }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            grammarTabs.forEachIndexed { index, title -> FilterChip(selected = tab == index, onClick = { vm.stopAudio(); tab = index }, label = { Text(title) }) }
        }
        key(tab) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (tab) {
                    0 -> {
                        GrammarPanel("Что означает конструкция") {
                            Text(topic.chineseTitle, fontWeight = FontWeight.Bold)
                            Text(topic.pinyin, color = MaterialTheme.colorScheme.primary)
                            Text(topic.explanation)
                            Text(reviewLabel(topic.reviewStatus), style = MaterialTheme.typography.labelMedium)
                        }
                        GrammarPanel("Когда использовать") { Text(topic.usage); Text("Источники: ${topic.sources}", style = MaterialTheme.typography.bodySmall) }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Checkbox(checked = progress.readExplanation, onCheckedChange = { save(store.get(topic.serial).copy(readExplanation = it)) })
                            Column(Modifier.padding(top = 8.dp)) { Text("Отметить объяснение прочитанным"); Text("Не означает усвоение правила.", style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                    1 -> {
                        GrammarPanel("Грамматическое правило") { Text(topic.rule) }
                        GrammarPanel("Формула") { Text(topic.formula, fontWeight = FontWeight.Bold); Text(topic.components) }
                        GrammarPanel("Условия и ограничения") { Text(topic.usage); Text(topic.limitations) }
                    }
                    2 -> topic.examples.forEach { example ->
                        GrammarPanel(exampleLabel(example.kind)) {
                            InteractiveLessonText(vm, example.hanzi)
                            Text(example.pinyin, color = MaterialTheme.colorScheme.primary)
                            Text(example.russian)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton({ vm.speak(example.hanzi) }, Modifier.weight(1f)) { Text("Слушать") }
                                OutlinedButton({ vm.speak(example.hanzi, .7f) }, Modifier.weight(1f)) { Text("0.7×") }
                            }
                        }
                    }
                    3 -> GrammarPanel("Похожие конструкции") { Text(topic.contrast) }
                    4 -> GrammarPanel("Типичные ошибки и исправления") { Text(topic.commonErrors); Text("Ограничения: ${topic.limitations}") }
                    5, 6 -> {
                        val kind = if (tab == 5) GrammarQuestionKind.PRACTICE else GrammarQuestionKind.TEST
                        val questions = topic.questions.filter { it.kind == kind }
                        val isTest = kind == GrammarQuestionKind.TEST
                        val score = grammarTopicScore(topic, progress.answers, kind)
                        val revealed = !isTest || progress.submitted
                        Text(if (isTest) "Мини-тест · правильные ответы после проверки" else "Практика · разбор после ответа")
                        Text("Ответов: ${score.answered}/${score.total}${if (revealed) " · верно ${score.correct}" else ""}")
                        questions.forEach { question ->
                            GrammarQuestionCard(question, progress.answers[question.id], revealed) { choice ->
                                val current = store.get(topic.serial)
                                if (isTest && current.submitted) return@GrammarQuestionCard
                                if (!isTest && question.id in current.answers) return@GrammarQuestionCard
                                val mistake = if (!isTest && choice != question.correctIndex) grammarMistake(topic, question, choice, "p-${current.practiceAttempt}") else null
                                val journal = mistake?.let { listOf(QueuedObjectiveMistake(it, LocalDate.now())) }.orEmpty()
                                save(current.copy(answers = current.answers + (question.id to choice)), journal)
                                if (mistake != null) {
                                    if (grammarReviewId(topic.serial) !in vm.reviews) vm.addGrammarReview(topic.serial, announce = false)
                                }
                            }
                        }
                        if (isTest && !progress.submitted) Button(onClick = {
                            val current = store.get(topic.serial)
                            val result = grammarTopicScore(topic, current.answers, kind)
                            if (result.complete && !current.submitted) {
                                val nextAttempt = current.attempts.coerceAtMost(Int.MAX_VALUE - 1) + 1
                                val day = LocalDate.now()
                                val mistakes = questions.mapNotNull { q -> current.answers[q.id]?.takeIf { it != q.correctIndex }?.let { QueuedObjectiveMistake(grammarMistake(topic, q, it, "t-$nextAttempt"), day) } }
                                save(current.copy(submitted = true, bestTestCorrect = maxOf(current.bestTestCorrect, result.correct), attempts = nextAttempt), mistakes)
                                if (mistakes.isNotEmpty() && grammarReviewId(topic.serial) !in vm.reviews) vm.addGrammarReview(topic.serial, announce = false)
                            }
                        }, enabled = score.complete, modifier = Modifier.fillMaxWidth()) { Text("Проверить мини-тест") }
                        if (isTest && progress.submitted) {
                            Text(if (score.passed) "Все ответы мини-теста верны." else if (saved) "Разберите ошибки. Конструкция доступна в повторении." else "Разберите ошибки. Конструкция сохраняется в повторение.")
                            Text("Лучший результат: ${progress.bestTestCorrect}/${score.total} · попыток: ${progress.attempts}")
                        }
                        OutlinedButton(onClick = {
                            val current = store.get(topic.serial)
                            val newAnswers = current.answers - questions.map { it.id }.toSet()
                            if (newAnswers.size != current.answers.size) {
                                val nextPractice = if (isTest) current.practiceAttempt else current.practiceAttempt.coerceAtMost(Long.MAX_VALUE - 1) + 1
                                save(current.copy(answers = newAnswers, submitted = if (isTest) false else current.submitted, practiceAttempt = nextPractice))
                            }
                        }, enabled = score.answered > 0, modifier = Modifier.fillMaxWidth()) { Text("Начать заново") }
                    }
                    7 -> {
                        Text("Связанные темы программы: приложения к этой конструкции и альтернативы.")
                        topic.relatedSerials.forEach { id ->
                            vm.curriculum?.grammar?.firstOrNull { it.serial == id }?.let { item ->
                                OutlinedButton({ openRelated(id) }, Modifier.fillMaxWidth()) {
                                    Text("${hskLabel(item.band)} · ${item.title}${if (vm.grammarContent?.topics?.containsKey(id) == true) " · урок" else " · указатель"}")
                                }
                            }
                        }
                        if (topic.relatedSerials.isEmpty()) Text("Связанные темы для этого урока пока не размечены.")
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ vm.stopAudio(); tab-- }, enabled = tab > 0, modifier = Modifier.weight(1f)) { Text("Назад") }
            Button({ vm.stopAudio(); if (tab == grammarTabs.lastIndex) close() else tab++ }, Modifier.weight(1f)) { Text(if (tab == grammarTabs.lastIndex) "К темам" else "Далее") }
        }
    }
}

private fun grammarMistake(topic: GrammarTopic, question: GrammarQuestion, choice: Int, attemptId: String) = ObjectiveMistake(
    source = if (question.kind == GrammarQuestionKind.TEST) ErrorJournalSource.GRAMMAR_TEST else ErrorJournalSource.GRAMMAR_PRACTICE,
    itemId = "${topic.serial}:${question.id}", attemptId = attemptId,
    context = listOf(topic.russianTitle, question.prompt.hanzi, question.prompt.russian).filter { it.isNotBlank() }.joinToString("\n"),
    selectedAnswer = question.options[choice], correctAnswer = question.options[question.correctIndex], explanation = question.explanation,
)

private fun exampleLabel(kind: GrammarExampleKind) = when (kind) {
    GrammarExampleKind.POSITIVE -> "Утверждение"
    GrammarExampleKind.NEGATIVE -> "Отрицание"
    GrammarExampleKind.QUESTION -> "Вопрос"
    GrammarExampleKind.SPOKEN -> "Разговорный пример"
    GrammarExampleKind.WRITTEN -> "Письменный пример"
}

@Composable private fun GrammarQuestionCard(question: GrammarQuestion, selected: Int?, revealAfterAnswer: Boolean, choose: (Int) -> Unit) {
    GrammarPanel(if (question.kind == GrammarQuestionKind.PRACTICE) "Упражнение" else "Вопрос мини-теста") {
        if (question.prompt.hanzi.isNotBlank()) { Text(question.prompt.hanzi, fontSize = 22.sp); Text(question.prompt.pinyin, color = MaterialTheme.colorScheme.primary) }
        Text(question.prompt.russian)
        val reveal = revealAfterAnswer && selected != null
        question.options.forEachIndexed { index, option ->
            OutlinedButton(onClick = { choose(index) }, enabled = !reveal, modifier = Modifier.fillMaxWidth()) {
                Text("${'A' + index}. $option${if (selected == index) " · выбрано" else ""}")
            }
        }
        if (reveal) {
            Text(if (selected == question.correctIndex) "Верно" else "Неверно", color = if (selected == question.correctIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            Text("Ваш ответ: ${question.options[requireNotNull(selected)]}")
            Text("Правильный ответ: ${question.options[question.correctIndex]}", fontWeight = FontWeight.Medium)
            Text(question.explanation)
        }
    }
}

@Composable internal fun GrammarReviewContent(vm: HanziViewModel) {
    var all by rememberSaveable { mutableStateOf(false) }
    if (vm.grammarContent == null) { Text("Уроки грамматики пока недоступны"); return }
    val saved = vm.grammarContent!!.topics.values.filter { grammarReviewId(it.serial) in vm.reviews }.sortedBy { it.serial }
    val due = saved.filter { topic -> vm.reviews[grammarReviewId(topic.serial)]?.due?.let { !it.isAfter(LocalDate.now()) } == true }
    val pool = if (all) saved else due
    var index by rememberSaveable(all) { mutableIntStateOf(0) }
    val topic = pool.getOrNull(if (all) index.coerceAtMost((pool.size - 1).coerceAtLeast(0)) else 0)
    Text("Грамматика: ${due.size} к повторению · ${saved.size} сохранено")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !all, onClick = { all = false }, label = { Text("На сегодня") })
        FilterChip(selected = all, onClick = { all = true }, label = { Text("Все сохранённые") })
    }
    if (topic == null) { Text("Добавьте конструкцию из урока или выполните упражнения с ошибкой."); return }
    key(topic.serial) {
        var revealed by rememberSaveable { mutableStateOf(false) }
        if (all) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ index = (index - 1).coerceAtLeast(0) }, enabled = index > 0 && !vm.reviewBusy) { Text("Назад") }
            Text("${index.coerceAtMost(pool.lastIndex) + 1}/${pool.size}", Modifier.padding(top = 12.dp))
            TextButton({ index = (index + 1).coerceAtMost(pool.lastIndex) }, enabled = index < pool.lastIndex && !vm.reviewBusy) { Text("Далее") }
        }
        GrammarPanel("Вспомните значение и правило") {
            Text(topic.chineseTitle, fontSize = 27.sp)
            Text(topic.pinyin)
            Text(hskLabel(topic.band))
            if (!revealed) Button({ revealed = true }, Modifier.fillMaxWidth()) { Text("Показать правило") }
            else {
                Text(topic.russianTitle, fontWeight = FontWeight.Bold)
                Text(topic.rule); Text(topic.formula)
                topic.examples.firstOrNull()?.let { Text(it.hanzi, fontSize = 21.sp); Text(it.pinyin); Text(it.russian); OutlinedButton({ vm.speak(it.hanzi) }) { Text("Слушать пример") } }
                Text("Оцените, насколько самостоятельно вспомнили правило.")
                listOf(listOf(Grade.AGAIN to "Не помню", Grade.HARD to "Сложно"), listOf(Grade.GOOD to "Помню", Grade.EASY to "Легко")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { (grade, label) -> OutlinedButton({ vm.rateGrammarReview(topic.serial, grade) }, Modifier.weight(1f), enabled = !vm.reviewBusy) { Text(label) } } }
                }
                vm.reviews[grammarReviewId(topic.serial)]?.let { Text("Следующее повторение: ${it.due} · ошибок: ${it.lapses}") }
            }
        }
    }
}
