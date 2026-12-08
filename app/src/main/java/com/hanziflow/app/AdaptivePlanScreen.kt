package com.hanziflow.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hanziflow.core.DailyPlanActivity
import com.hanziflow.core.DailyPlanInput
import com.hanziflow.core.buildDailyPlan

@Composable
internal fun AdaptivePlanScreen(input: DailyPlanInput, onOpen: (DailyPlanActivity) -> Unit) {
    val plan = remember(input) { buildDailyPlan(input) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("План на сегодня", style = MaterialTheme.typography.headlineSmall)
        Text("${hskLabel(plan.hskBand)} · ${plan.scheduledMinutes} из ${plan.budgetMinutes} мин")
        plan.daysUntilExam?.let { days ->
            Text(if (days == 0L) "Экзамен сегодня" else "До экзамена · $days дн.")
            if (days <= 14) {
                Text(
                    "Перед экзаменом при равном числе ошибок выше приоритет аудирования, грамматики и чтения.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (plan.tasks.isEmpty()) {
            Text("В текущих данных пока нет доступных заданий.")
        } else {
            Text(
                "План обновляется по карточкам к повторению и недавним ошибкам в упражнениях. Время указано примерно.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        plan.tasks.forEach { task ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${task.activity.title()} · ${task.minutes} мин", style = MaterialTheme.typography.titleMedium)
                    if (task.dueCards > 0) {
                        Text("Ориентир — ${task.suggestedCards} из ${task.dueCards} карточек к повторению.")
                    } else {
                        Text(task.activity.instructions())
                    }
                    if (task.recentUnresolvedErrors > 0) {
                        Text("Недавние ошибки для разбора · ${task.recentUnresolvedErrors}")
                    }
                    Button({ onOpen(task.activity) }, Modifier.fillMaxWidth()) { Text(task.activity.action()) }
                }
            }
        }
        if (plan.remainingDueCards > 0) {
            Text(
                "Оценка остатка очереди — ${plan.remainingDueCards} карточек после запланированного подхода.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun DailyPlanActivity.title(): String = when (this) {
    DailyPlanActivity.WORD_REVIEW -> "Повторение слов"
    DailyPlanActivity.HANZI_REVIEW -> "Повторение иероглифов"
    DailyPlanActivity.GRAMMAR_REVIEW -> "Повторение конструкций"
    DailyPlanActivity.GRAMMAR_PRACTICE -> "Грамматическая практика"
    DailyPlanActivity.STRUCTURED_LESSON -> "Урок HSK"
    DailyPlanActivity.LISTENING -> "Аудирование"
    DailyPlanActivity.SPEAKING -> "Речевая практика"
    DailyPlanActivity.READING -> "Чтение"
    DailyPlanActivity.WRITING -> "Письменная практика"
}

private fun DailyPlanActivity.action(): String = when (this) {
    DailyPlanActivity.WORD_REVIEW, DailyPlanActivity.HANZI_REVIEW, DailyPlanActivity.GRAMMAR_REVIEW -> "Повторить карточки"
    DailyPlanActivity.STRUCTURED_LESSON -> "Открыть уроки"
    DailyPlanActivity.GRAMMAR_PRACTICE -> "Открыть грамматику"
    else -> "Открыть практику"
}

private fun DailyPlanActivity.instructions(): String = when (this) {
    DailyPlanActivity.GRAMMAR_PRACTICE -> "Разберите правило и выполните упражнения по конструкции."
    DailyPlanActivity.STRUCTURED_LESSON -> "Пройдите следующий этап урока."
    DailyPlanActivity.LISTENING -> "Послушайте китайскую речь и ответьте на вопросы."
    DailyPlanActivity.SPEAKING -> "Прослушайте образец, произнесите фразу и сравните свой ответ."
    DailyPlanActivity.READING -> "Прочитайте текст и проверьте смысл незнакомых фраз."
    DailyPlanActivity.WRITING -> "Выполните письменное задание и сверьтесь с критериями."
    else -> ""
}
