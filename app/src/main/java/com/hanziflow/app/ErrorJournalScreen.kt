package com.hanziflow.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanziflow.core.ErrorJournalEntry
import com.hanziflow.core.ErrorJournalSource

@Composable
internal fun ErrorJournalScreen(
    entries: List<ErrorJournalEntry>,
    onResolve: (ErrorJournalEntry) -> Unit,
    onOpenGrammar: (Int) -> Unit,
    onOpenLesson: (String) -> Unit,
) {
    var showResolved by rememberSaveable { mutableStateOf(false) }
    val visible = entries.filter { it.resolved == showResolved }
    val openCount = entries.count { !it.resolved }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Журнал ошибок", style = MaterialTheme.typography.headlineSmall)
        Text("Здесь сохраняются неверные ответы в заданиях с проверяемым ответом.")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = !showResolved, onClick = { showResolved = false }, label = { Text("На разбор · $openCount") })
            FilterChip(selected = showResolved, onClick = { showResolved = true }, label = { Text("Разобранные · ${entries.size - openCount}") })
        }
        if (visible.isEmpty()) {
            Text(if (showResolved) "Пока нет разобранных ошибок." else "Сейчас нет заданий на разбор.")
            return
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visible, key = { "${it.source.name}:${it.itemId}" }) { entry ->
                ErrorJournalCard(entry, onResolve, onOpenGrammar, onOpenLesson)
            }
        }
    }
}

@Composable
private fun ErrorJournalCard(
    entry: ErrorJournalEntry,
    onResolve: (ErrorJournalEntry) -> Unit,
    onOpenGrammar: (Int) -> Unit,
    onOpenLesson: (String) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(journalSourceLabel(entry.source), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Text(entry.context, fontWeight = FontWeight.SemiBold)
            Text("Ваш ответ · ${entry.selectedAnswer}")
            Text("Правильный ответ · ${entry.correctAnswer}")
            Text(entry.explanation)
            Text("Попаданий в журнал: ${entry.occurrences} · последнее ${entry.lastSeen}", style = MaterialTheme.typography.bodySmall)
            entry.grammarSerial?.let { serial ->
                OutlinedButton({ onOpenGrammar(serial) }, Modifier.fillMaxWidth()) { Text("Открыть грамматическую тему") }
            }
            entry.lessonId?.let { id ->
                OutlinedButton({ onOpenLesson(id) }, Modifier.fillMaxWidth()) { Text("Открыть урок") }
            }
            if (!entry.resolved) {
                TextButton({ onResolve(entry) }, Modifier.fillMaxWidth()) { Text("Отметить разобранной") }
            }
        }
    }
}

private fun journalSourceLabel(source: ErrorJournalSource): String = when (source) {
    ErrorJournalSource.GRAMMAR_PRACTICE -> "Грамматика · практика"
    ErrorJournalSource.GRAMMAR_TEST -> "Грамматика · мини-тест"
    ErrorJournalSource.LESSON_VOCABULARY -> "Урок · лексика"
    ErrorJournalSource.LESSON_GRAMMAR -> "Урок · грамматика"
    ErrorJournalSource.LESSON_READING -> "Урок · чтение"
    ErrorJournalSource.LESSON_LISTENING -> "Урок · аудирование"
    ErrorJournalSource.LESSON_LISTENING_ASSISTED -> "Урок · аудирование с текстовой подсказкой"
}
