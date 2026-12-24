package com.hanziflow.app

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanziflow.core.*
import kotlinx.coroutines.delay

private val samples = listOf("level1/H10901","level2/H20901","level3/H31001","level4/H41001",
    "level5/H51001","level6/H61001","level7-9/HSK7-9")

@Composable
private fun MistakeDrill(vm: HanziViewModel, items: List<SampleItem>, resetScroll: suspend () -> Unit, finish: () -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var answers by rememberSaveable { mutableStateOf(IntArray(items.size) { -1 }) }
    LaunchedEffect(index) { resetScroll() }
    Text("Повторение без таймера",style=MaterialTheme.typography.titleLarge)
    Text("Результат пробника сохранён. Повторение его не изменит.",style=MaterialTheme.typography.bodySmall)
    if (index >= items.size) {
        val correct = items.indices.count { answers[it] == items[it].answer }
        Text("Верно при повторении · $correct из ${items.size}",style=MaterialTheme.typography.titleMedium)
        Button(finish,Modifier.fillMaxWidth()) { Text("К результату пробника") }
        return
    }
    val q = items[index]
    val pick = answers[index]
    Text("Задание ${index+1} из ${items.size} · ${if (q.listening) "На слух" else "Чтение"}")
    if (q.listening) {
        OutlinedButton({vm.speak(q.text)},Modifier.fillMaxWidth()){ Text("Слушать") }
    }
    if (!q.listening || pick >= 0) Text(q.text,fontSize=22.sp,lineHeight=32.sp)
    Text(q.question)
    q.choices.forEachIndexed { i, label ->
        OutlinedButton({
            if (answers[index] == -1) {
                vm.stopAudio()
                answers = answers.copyOf().also { it[index] = i }
            }
        },Modifier.fillMaxWidth(), enabled=pick < 0) {
            Text(if (i==pick) "Ваш ответ · $label" else label)
        }
    }
    if (pick >= 0) {
        Text(if(pick==q.answer)"Верно" else "Правильный ответ · ${q.choices[q.answer]}",
            color=if(pick==q.answer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        Text(q.explanation)
        Button({vm.stopAudio();index++},Modifier.fillMaxWidth()){
            Text(if(index==items.lastIndex)"Итог повторения" else "Следующее задание")
        }
    }
}

@Composable
internal fun SampleExamScreen(vm: HanziViewModel, close: () -> Unit) {
    val ctx = LocalContext.current
    var form by rememberSaveable { mutableStateOf(SampleForm.A) }
    val bank = remember(form) {
        runCatching { ctx.assets.open(form.asset).bufferedReader().use { parseSampleBank(it.readText()) } }.getOrNull()
    }
    val prefs = remember { ctx.getSharedPreferences("sample_v1", Context.MODE_PRIVATE) }
    var band by rememberSaveable { mutableIntStateOf(hskBand(vm.level)) }
    var viewing by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var retry by rememberSaveable { mutableStateOf(false) }
    val boot = remember { runCatching { Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(-1) }
    fun remaining(c: PracticeClock) = c.remainingMs(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot)
    fun back() {
        vm.stopAudio()
        when {
            retry -> retry = false
            viewing -> viewing = false
            else -> close()
        }
    }
    BackHandler { back() }
    DisposableEffect(Unit) { onDispose { vm.stopAudio() } }
    if (bank == null) {
        TextButton(close) { Text("Ошибка банка заданий · вернуться") }
        return
    }
    val items = bank.getValue(band)
    val storage = form.storageKey(band)
    var attempt by remember(storage) { mutableStateOf(SampleAttempt.restore(prefs.getString(storage,null),bank)?.takeIf { it.level == band }) }
    val session = attempt
    fun save(next: SampleAttempt) {
        prefs.edit().putString(storage,next.encode()).apply()
        attempt = next
    }
    fun submit() {
        val active = attempt ?: return
        if (active.submitted) return
        vm.stopAudio()
        val done = active.copy(submitted = true)
        save(done)
        vm.saveQuiz(done.score(items),items.size)
        confirm = false
    }
    val clock = session?.clock
    var left by remember(clock) { mutableLongStateOf(clock?.let { remaining(it) } ?: 0L) }
    LaunchedEffect(storage,clock,session?.submitted) {
        if (clock != null && session?.submitted == false) {
            while (true) {
                left = remaining(clock)
                if (left == 0L) { submit(); break }
                delay(300)
            }
        }
    }
    if(confirm && session?.submitted == false) AlertDialog(
        onDismissRequest={confirm=false},
        title={Text("Сдать работу?")},
        text={Text("Осталось без ответа ${items.size-session.choices.size}. После сдачи изменить ответы нельзя.")},
        confirmButton={TextButton({submit()}){Text("Сдать")}},
        dismissButton={TextButton({confirm=false}){Text("Вернуться")}}
    )
    val scroll = rememberScrollState()
    LaunchedEffect(viewing,retry,session?.index,session?.submitted) { scroll.scrollTo(0) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement=Arrangement.spacedBy(8.dp)) {
        TextButton({back()}) { Text(if(retry)"‹ К результату" else if(viewing)"‹ К выбору уровня" else "‹ Экзамены") }
        Text("Мини-пробник · ${hskLabel(band)}",style=MaterialTheme.typography.headlineSmall)
        if (!viewing || session == null) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                (1..7).forEach { n ->
                    FilterChip(band==n,{band=n},label={Text(hskLabel(n))})
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                SampleForm.entries.forEach { option ->
                    FilterChip(form==option,{form=option},label={Text(option.label)})
                }
            }
            Text("2 задания на слух и 6 на чтение · 8 минут. У каждого варианта свой результат. Таймер идёт и после выхода.")
            Text("Авторская тренировка по типам заданий из архива CTI. Число вопросов и время учебные. Баллы HSK не прогнозируются.",style=MaterialTheme.typography.bodySmall)
            if (session != null) {
                Text(if(session.submitted)"Последний результат · ${session.score(items)} из ${items.size}"
                    else "Ответов ${session.choices.size} из ${items.size} · осталось ${(left+999)/1000} с")
                Button({viewing=true},Modifier.fillMaxWidth()) { Text(if(session.submitted)"Разобрать ответы" else "Продолжить") }
            }
            if (session == null || session.submitted) {
                Button({
                    save(SampleAttempt(band,PracticeClock(System.currentTimeMillis(),SystemClock.elapsedRealtime(),480_000L,boot)))
                    viewing=true
                },Modifier.fillMaxWidth()){Text(if(session==null)"Начать пробник" else "Пройти этот вариант заново")}
            }
            HorizontalDivider()
            Text("Материалы организатора · в браузере")
            OutlinedButton({openHskLink(ctx,vm,"https://admin.chinesetest.cn/userfiles/file/HSK/${samples[band-1]}.pdf")},Modifier.fillMaxWidth()){
                Text("Архивный вариант ${hskLabel(band)} · PDF")
            }
            OutlinedButton({openHskLink(ctx,vm,"https://www.chinesetest.cn/hsk?lang=cn")},Modifier.fillMaxWidth()){
                Text("HSK 3.0 · образцы и демо CTI")
            }
            Text("Для аудирования нужен китайский голос Android. Аудио к архивным вариантам доступно на сайте.")
            TextButton({openHskLink(ctx,vm,"https://admin.chinesetest.cn/godownload.do")}){Text("Архив заданий и аудио")}
        } else if (session.submitted) {
            val missed = session.reviewItems(items)
            if (retry && missed.isNotEmpty()) {
                MistakeDrill(vm, missed, { scroll.scrollTo(0) }) { retry=false }
                return@Column
            }
            Text("${form.label} · ${session.score(items)} из ${items.size}",style=MaterialTheme.typography.headlineMedium)
            Text("Ошибок ${session.choices.size-session.score(items)} · пропущено ${items.size-session.choices.size}")
            for (audio in listOf(true,false)) {
                val part = items.filter { it.listening==audio }
                Text((if(audio)"На слух" else "Чтение")+" · ${session.score(part)} из ${part.size}")
            }
            if (missed.isNotEmpty()) {
                Button({vm.stopAudio();retry=true},Modifier.fillMaxWidth()){
                    Text("Повторить ошибки и пропуски · ${missed.size}")
                }
            }
            items.forEachIndexed { i,q ->
                val picked = session.choices[q.id]
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        Text("${i+1}. ${if(picked==null)"Пропуск" else if(picked==q.answer)"Верно" else "Ошибка"}")
                        Text(q.text,fontSize=20.sp)
                        Text(q.question)
                        if(q.listening) {
                            TextButton({vm.speak(q.text,.8f)}){Text("Прослушать медленно")}
                            OutlinedButton({vm.practice(q.text)}){Text("Повторить вслух и проверить текст")}
                        }
                        Text("Ваш ответ · "+(picked?.let{q.choices[it]}?:"—"))
                        Text("Ключ · "+q.choices[q.answer],color=MaterialTheme.colorScheme.primary)
                        Text(q.explanation)
                    }
                }
            }
        } else {
            val q = items[session.index]
            val seconds = (left+999)/1000
            Text("${form.label} · ${session.index+1} / ${items.size} · ${if(q.listening)"Аудирование" else "Чтение"} · ${seconds/60}:${(seconds%60).toString().padStart(2,'0')}")
            LinearProgressIndicator(progress={ (left.toFloat()/session.clock.durationMs).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth())
            if(q.listening) {
                Button({vm.speak(q.text)},Modifier.fillMaxWidth()){Text("Прослушать задание")}
            } else Text(q.text,fontSize=22.sp,lineHeight=32.sp)
            Text(q.question,style=MaterialTheme.typography.titleMedium)
            q.choices.forEachIndexed { j,value ->
                OutlinedButton({
                    val rest=remaining(session.clock)
                    if(rest<=0)submit() else save(session.choose(q,j,rest))
                },Modifier.fillMaxWidth()) {
                    RadioButton(selected=session.choices[q.id]==j,onClick=null)
                    Spacer(Modifier.width(8.dp))
                    Text(value,Modifier.weight(1f),fontSize=18.sp)
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton({vm.stopAudio();save(session.copy(index=session.index-1))},enabled=session.index>0){Text("Назад")}
                if(session.index<items.lastIndex) Button({vm.stopAudio();save(session.copy(index=session.index+1))}){Text("Дальше")}
            }
            if (session.index == items.lastIndex && session.choices.size < items.size) {
                val skipped = items.indexOfFirst { it.id !in session.choices }
                if (skipped != session.index) OutlinedButton({
                    vm.stopAudio()
                    save(session.copy(index=skipped))
                },Modifier.fillMaxWidth()){Text("К пропущенному вопросу №${skipped+1}")}
            }
            TextButton({confirm=true}){Text("Сдать работу · выбрано ${session.choices.size} из ${items.size}")}
        }
    }
}
