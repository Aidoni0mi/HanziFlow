package com.hanziflow.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanziflow.core.*
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.random.Random

internal fun readListeningCourse(context:Context):List<ListeningPassage> =
    context.assets.open("listening_course.tsv").bufferedReader(Charsets.UTF_8).use{parseListeningCourse(it.readText())}

private enum class ListeningMode(val label:String){WORD("Слова"),SENTENCE("Фразы"),DIALOGUE("Диалоги")}

private fun pronunciationKey(pinyin:String):String = pinyinToneSyllables(pinyin).joinToString("'"){"${it.plain}${it.tone}"}

private fun wordDrill(words:List<SyllabusWord>,level:Int,round:Int):ListeningPassage? {
    if(words.size<4)return null
    val preferred=words.filter{it.band==level}.ifEmpty{words}
    val target=preferred[Math.floorMod(round,preferred.size)]
    val word=target.word
    val tones=pronunciationKey(word.pinyin)
    val distractors=words.asSequence().filter{it.word.simplified!=word.simplified&&pronunciationKey(it.word.pinyin)!=tones}
        .toList().shuffled(Random(round xor 21043)).distinctBy{pronunciationKey(it.word.pinyin)}.take(3)
    if(distractors.size!=3)return null
    val options=(distractors+target).shuffled(Random(round xor 9061)).map{it.word.simplified}
    val answer=LessonTriple(word.simplified,word.pinyin,word.russian)
    return ListeningPassage("word-${target.serial}",target.band,ListeningPassageKind.SENTENCE,"Слово · ${word.pos}",
        listOf(ListeningLine("",answer)),listOf(answer),null,listOf(ListeningQuestion(
            "choose","Какие иероглифы прозвучали?",options,options.indexOf(word.simplified),
            "Прослушайте слово ещё раз и сравните слоги и тоны.",answer)))
}

@Composable internal fun ListeningPractice(vm:HanziViewModel, delayedInitially:Boolean=false){
    var selectedMode by rememberSaveable(delayedInitially){mutableStateOf(if(delayedInitially)ListeningMode.DIALOGUE.name else ListeningMode.WORD.name)}
    var deferred by rememberSaveable(delayedInitially){mutableStateOf(delayedInitially)}
    var round by rememberSaveable(vm.level,selectedMode,deferred){mutableIntStateOf(0)}
    val mode=ListeningMode.valueOf(selectedMode)
    val level=vm.level
    val curriculum=vm.curriculum
    val wordPool=remember(curriculum,level){
        if(curriculum==null)emptyList() else {
            val glossed=curriculum.entries.asSequence().filter{it.band<=level&&it.word.russian.isNotBlank()}
                .map{it.word.simplified}.toSet()
            curriculum.entries.asSequence().filter{it.word.simplified in glossed}.groupBy{it.word.simplified}.values.mapNotNull { readings ->
                // An isolated TTS word must have one syllabus reading and a Russian gloss.
                val keys=readings.map{pronunciationKey(it.word.pinyin)}.toSet()
                if(keys.size!=1||keys.single().isBlank())null
                else readings.firstOrNull{it.band<=level&&it.word.russian.isNotBlank()&&
                    curriculum.byHanzi[it.word.simplified]?.readings?.contains(',')!=true}
            }.shuffled(Random(level*1013))
        }
    }
    val bank=vm.listeningCourse
    val passages=remember(bank,level,mode){
        val kind=if(mode==ListeningMode.DIALOGUE)ListeningPassageKind.DIALOGUE else ListeningPassageKind.SENTENCE
        bank.filter{it.kind==kind&&it.band==level}.ifEmpty{bank.filter{it.kind==kind&&it.band<=level}}
    }
    val drill=remember(mode,wordPool,passages,level,round){
        if(mode==ListeningMode.WORD)wordDrill(wordPool,level,round)
        else passages.takeIf{it.isNotEmpty()}?.let{it[Math.floorMod(round,it.size)]}
    }
    DisposableEffect(vm){onDispose{vm.speech.stop()}}
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("Аудирование",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            ListeningMode.entries.forEach{item->FilterChip(selected=mode==item,onClick={vm.speech.stop();selectedMode=item.name},
                label={Text(item.label)},modifier=Modifier.weight(1f))}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            FilterChip(selected=!deferred,onClick={vm.speech.stop();deferred=false},label={Text("Разбор сразу")},modifier=Modifier.weight(1f))
            FilterChip(selected=deferred,onClick={vm.speech.stop();deferred=true},label={Text("После блока")},modifier=Modifier.weight(1f))
        }
        if(drill==null){
            if(mode==ListeningMode.WORD&&curriculum==null)CurriculumLoading(vm)
            else if(mode!=ListeningMode.WORD&&vm.listeningError.isNotBlank()){
                Text(vm.listeningError,color=MaterialTheme.colorScheme.error)
                OutlinedButton(vm::loadListeningCourse){Text("Повторить загрузку")}
            }else if(mode!=ListeningMode.WORD&&bank.isEmpty()){
                LinearProgressIndicator(Modifier.fillMaxWidth());Text("Загрузка аудиоупражнений…")
            }else Text("Для этого уровня пока нет подходящих упражнений.")
            return@Column
        }
        key(mode,deferred,drill.id,round){
            ListeningDrill(vm,drill,mode,deferred,Modifier.weight(1f)){
                vm.speech.stop()
                round=if(round==Int.MAX_VALUE)0 else round+1
            }
        }
    }
}

@Composable private fun ListeningDrill(
    vm:HanziViewModel,drill:ListeningPassage,mode:ListeningMode,deferred:Boolean,modifier:Modifier,onNext:()->Unit,
){
    val questions=drill.questions
    val optionCounts=remember(drill){questions.associate{it.id to it.options.size}}
    val policy=if(deferred)ListeningFeedbackPolicy.AFTER_PASSAGE else ListeningFeedbackPolicy.IMMEDIATE
    var selections by rememberSaveable { mutableStateOf(IntArray(questions.size){-1}) }
    var heard by remember{mutableStateOf(false)}
    var assisted by rememberSaveable{mutableStateOf(false)}
    var readingLine by rememberSaveable{mutableIntStateOf(-1)}
    var playbackRequest by remember{mutableStateOf<String?>(null)}
    var playbackStatus by remember{mutableStateOf("")}
    val fullText=remember(drill){drill.lines.joinToString(" "){it.text.hanzi}}
    fun snapshot()=ListeningAttempt(questions.mapIndexedNotNull{index,q->
        selections.getOrNull(index)?.takeIf{it in q.options.indices}?.let{q.id to it}
    }.toMap(),heard,assisted)
    val attempt=snapshot()
    val feedback=attempt.visibleAnswers(optionCounts,policy)
    val complete=attempt.answers.size==questions.size
    val transcriptVisible=attempt.revealTranscript(optionCounts,policy)
    DisposableEffect(Unit){onDispose{playbackRequest=null;vm.speech.stop()}}
    LaunchedEffect(playbackRequest){
        val ticket=playbackRequest ?: return@LaunchedEffect
        delay(60_000)
        if(playbackRequest==ticket){
            playbackRequest=null
            vm.speech.stop()
            playbackStatus="Озвучивание не завершилось. Попробуйте снова."
        }
    }

    fun play(speed:Float){
        val ticket=UUID.randomUUID().toString()
        playbackRequest=ticket
        playbackStatus="Идёт озвучивание…"
        val accepted=vm.speak(fullText,speed){success->
            if(playbackRequest==ticket){
                playbackRequest=null
                if(success){heard=snapshot().confirmPlayback().playbackConfirmed;playbackStatus="Озвучивание завершено"}
                else playbackStatus="Озвучивание прервано. Можно прослушать ещё раз."
            }
        }
        if(!accepted){playbackRequest=null;playbackStatus="Голос Mandarin недоступен. Проверьте офлайн-голоса в настройках Android."}
    }

    val selectedLine=drill.lines.getOrNull(readingLine)
    if(transcriptVisible&&selectedLine!=null){
        val text=selectedLine.text
        Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())){
            key(readingLine){
                LifeReadingPractice(vm,LifeLine(readingLine+1,selectedLine.speaker,text.hanzi,text.pinyin,text.russian)){
                    readingLine=-1
                }
            }
        }
        return
    }

    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
        Text("${hskLabel(drill.band)} · ${mode.label}",style=MaterialTheme.typography.labelLarge)
        Text(if(deferred)"Разбор после ответов на весь блок." else "Прослушайте и выберите ответ.")
        Text("Озвучивание выполняет системный голос Android.",style=MaterialTheme.typography.bodySmall)
        val firstPlay=when(mode){ListeningMode.WORD->"Слушать слово";ListeningMode.SENTENCE->"Слушать фразу";ListeningMode.DIALOGUE->"Слушать диалог"}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button({play(1f)},Modifier.weight(1f)){Text(if(heard||complete)"Повторить аудио" else firstPlay)}
            OutlinedButton({play(.7f)},Modifier.weight(1f)){Text("Медленно · 0,7×")}
        }
        if(playbackStatus.isNotBlank())Text(playbackStatus,style=MaterialTheme.typography.bodySmall)
        if(!deferred&&!assisted&&!transcriptVisible){
            TextButton({assisted=snapshot().enterReadAlongFallback(policy).assisted}){Text("Перейти к заданию с текстом")}
        }
        if(assisted)Text("Чтение с подсказкой",color=MaterialTheme.colorScheme.tertiary)
        if(!deferred&&!assisted&&transcriptVisible&&!complete){
            Text("Разбор открыт. На остальные вопросы можно отвечать с текстом.",style=MaterialTheme.typography.bodySmall)
        }
        val openReading:(Int)->Unit={index->
            playbackRequest=null
            playbackStatus=""
            vm.speech.stop()
            readingLine=index
        }
        if(transcriptVisible&&feedback.isEmpty())ListeningTranscript(vm,drill,true,openReading)
        questions.forEachIndexed{index,q->
            val selected=attempt.answers[q.id]
            Card(Modifier.fillMaxWidth()){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(q.prompt,style=MaterialTheme.typography.titleMedium)
                    q.options.forEachIndexed{choice,label->
                        OutlinedButton(onClick={
                            val current=snapshot()
                            val next=current.answer(q.id,choice,q.options.size)
                            if(next!==current){
                                selections=selections.copyOf().also{it[index]=next.answers.getValue(q.id)}
                            }
                        },enabled=selected==null&&attempt.canAnswer,modifier=Modifier.fillMaxWidth()){
                            Text(if(selected==choice)"Ваш выбор: $label" else label)
                        }
                    }
                    feedback[q.id]?.let{answer->
                        ListeningAnswerReview(vm, q, answer)
                    }
                }
            }
        }
        if(transcriptVisible&&feedback.isNotEmpty())ListeningTranscript(vm,drill,false,openReading)
        if(complete){
            Text("Варианты: ${questions.count{attempt.answers[it.id]==it.correctIndex}} из ${questions.size}",style=MaterialTheme.typography.titleMedium)
        }
        OutlinedButton(onNext,Modifier.fillMaxWidth()){Text(if(complete)"Следующее задание" else "Пропустить задание")}
        Spacer(Modifier.height(8.dp))
    }
}

@Composable internal fun ListeningAnswerReview(vm: HanziViewModel, question: ListeningQuestion, selected: Int?) {
    val correct = selected == question.correctIndex
    val verdict = when {
        selected == null -> "Пропущено"
        correct -> "Верно"
        else -> "Неверно"
    }
    Text(verdict, fontWeight = FontWeight.Bold,
        color = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
    if (selected != null) Text("Ваш ответ: ${question.options[selected]}")
    Text("正确答案 · Правильный ответ", fontWeight = FontWeight.Medium)
    val answer = question.answer
    if (answer != null) {
        InteractiveLessonText(vm, answer.hanzi)
        Text(answer.pinyin, color = MaterialTheme.colorScheme.primary)
        Text(answer.russian)
        Row {
            TextButton({ vm.speak(answer.hanzi) }) { Text("Слушать ответ") }
            TextButton({ vm.speak(answer.hanzi, .7f) }) { Text("Медленно") }
        }
    } else Text(question.options[question.correctIndex])
    Text(question.explanation)
}

@Composable internal fun ListeningTranscript(vm:HanziViewModel,drill:ListeningPassage,readingAid:Boolean,onRead:(Int)->Unit){
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text(if(readingAid)"Китайский текст для чтения" else "Текст аудиозаписи",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Text(drill.title,style=MaterialTheme.typography.labelLarge)
            drill.lines.forEachIndexed{lineIndex,line->
                if(line.speaker.isNotBlank())Text(line.speaker,style=MaterialTheme.typography.labelMedium)
                InteractiveLessonText(vm,line.text.hanzi)
                Text(line.text.pinyin,color=MaterialTheme.colorScheme.primary)
                Text(line.text.russian)
                val phrases=remember(line){line.text.hanzi.split(Regex("(?<=[。！？!?])")).map(String::trim).filter(String::isNotBlank)}
                phrases.forEachIndexed{index,phrase->
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        TextButton({vm.speak(phrase)},Modifier.weight(1f)){
                            Text(if(phrases.size==1)"Слушать отдельно" else "Слушать предложение ${index+1}")
                        }
                        TextButton({vm.speak(phrase,.7f)}){Text("Медленно")}
                    }
                }
                TextButton({onRead(lineIndex)}){Text("Читать вслух")}
            }
            HorizontalDivider()
            Text("Разбор слов",style=MaterialTheme.typography.titleMedium)
            drill.words.forEach{word->
                Text("${word.hanzi} · ${word.pinyin}",fontSize=18.sp,fontWeight=FontWeight.Medium)
                Text(word.russian)
                val curriculum=vm.curriculum
                val candidate=remember(word,curriculum){curriculum?.entries?.firstOrNull{
                    it.word.simplified==word.hanzi && pronunciationKey(it.word.pinyin)==pronunciationKey(word.pinyin)
                }}
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    TextButton({vm.speak(word.hanzi)}){Text("Слушать слово")}
                    TextButton({vm.speak(word.hanzi,.7f)}){Text("Медленно")}
                }
                if(candidate!=null)TextButton({vm.add(candidate.word)}){Text("В повторение")}
            }
            drill.grammar?.let{note->
                HorizontalDivider();Text("Грамматика",style=MaterialTheme.typography.titleMedium);Text(note)
            }
        }
    }
}
