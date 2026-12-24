package com.hanziflow.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanziflow.core.Grade
import java.time.LocalDate

internal fun hanziReviewId(hanzi: String): String = "hanzi25-${hanzi.codePointAt(0).toString(16)}"

@Composable internal fun HanziReviewContent(vm: HanziViewModel) {
    var all by rememberSaveable { mutableStateOf(false) }
    var reverse by rememberSaveable { mutableStateOf(false) }
    var index by rememberSaveable(all) { mutableIntStateOf(0) }
    val curriculum = vm.curriculum
    if (curriculum == null) {
        Text("Иероглифы загружаются…")
        return
    }
    val saved = remember(curriculum, vm.reviews) { curriculum.hanzi.filter { hanziReviewId(it.hanzi) in vm.reviews } }
    val today = LocalDate.now()
    val due = saved.filter { entry -> vm.reviews[hanziReviewId(entry.hanzi)]?.due?.let { !it.isAfter(today) } == true }
    val pool = if (all) saved else due
    val item = if (pool.isEmpty()) null else pool[if (all) index.coerceIn(pool.indices) else 0]
    Text("Иероглифы: ${due.size} к повторению · ${saved.size} сохранено", fontWeight = FontWeight.Medium)
    Text("Карточки доступны для всех ${curriculum.hanzi.size} иероглифов списка чтения.", style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !all, onClick = { all = false }, label = { Text("На сегодня") })
        FilterChip(selected = all, onClick = { all = true }, label = { Text("Все сохранённые") })
    }
    OutlinedButton(vm::addDailyHanzi, Modifier.fillMaxWidth()) { Text("Добавить 10 новых · ${hskLabel(vm.level)}") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !reverse, onClick = { reverse = false }, label = { Text("Иероглиф → чтение") }, modifier = Modifier.weight(1f))
        FilterChip(selected = reverse, onClick = { reverse = true }, label = { Text("Чтение → иероглиф") }, modifier = Modifier.weight(1f))
    }
    if (item == null) {
        Text("Нет карточек в этом разделе. Добавьте иероглиф из списка или выберите новые выше.")
        return
    }
    val cardIndex = index.coerceIn(pool.indices)
    if (all) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton({ index = cardIndex - 1 }, enabled = cardIndex > 0 && !vm.reviewBusy) { Text("Назад") }
        Text("${cardIndex + 1}/${pool.size}", Modifier.padding(top = 12.dp))
        TextButton({ index = cardIndex + 1 }, enabled = cardIndex < pool.lastIndex && !vm.reviewBusy) { Text("Далее") }
    }
    key(item.hanzi, reverse) {
        var revealed by rememberSaveable { mutableStateOf(false) }
        val words = remember(item, curriculum) { curriculum.entries.asSequence().filter { item.hanzi in it.word.simplified }.take(3).toList() }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hskLabel(item.band), style = MaterialTheme.typography.labelMedium)
                if (reverse) {
                    Text(item.readings, fontSize = 24.sp)
                    Text("Вспомните один возможный иероглиф. У такого чтения могут быть другие варианты.")
                } else {
                    Text(item.hanzi, fontSize = 46.sp)
                    Text("Вспомните известное вам чтение и слово с этим иероглифом.")
                }
                if (!revealed) Button({ revealed = true }, Modifier.fillMaxWidth()) { Text("Показать ответ") }
                else {
                    if (reverse) Text(item.hanzi, fontSize = 46.sp) else Text(item.readings, fontSize = 24.sp)
                    Text("Чтение зависит от слова. Примеры из программы:", style = MaterialTheme.typography.bodySmall)
                    words.forEach { word ->
                        Text("${word.word.simplified} · ${word.word.pinyin}${word.word.russian.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}")
                        TextButton({ vm.speak(word.word.simplified) }) { Text("Озвучить ${word.word.simplified}") }
                    }
                    Text("Как хорошо вы вспомнили именно эту карточку?")
                    listOf(listOf(Grade.AGAIN to "Не помню", Grade.HARD to "Сложно"), listOf(Grade.GOOD to "Помню", Grade.EASY to "Легко")).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (grade, label) ->
                                OutlinedButton({ vm.rateHanziReview(item.hanzi, grade) }, Modifier.weight(1f), enabled = !vm.reviewBusy) { Text(label) }
                            }
                        }
                    }
                    vm.reviews[hanziReviewId(item.hanzi)]?.let { Text("Следующее повторение: ${it.due}") }
                }
            }
        }
    }
}
