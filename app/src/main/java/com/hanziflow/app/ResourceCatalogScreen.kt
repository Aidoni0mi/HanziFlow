package com.hanziflow.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class EducationalResource(
    val id: String,
    val title: String,
    val version: String,
    val description: String,
    val access: String,
    val url: String,
    val action: String,
)

private data class ResourceSection(val title: String, val resources: List<EducationalResource>)

/** Metadata only, verified against provider pages on 2 December 2026. No resource files are bundled. */
private val resourceSections = listOf(
    ResourceSection("Актуальный HSK 3.0 · CTI", listOf(
        EducationalResource(
            "cti-launch", "Официальный старт HSK 3.0", "HSK 3.0 · 13.12.2026",
            "CTI объявил всемирный старт экзамена на 13 декабря 2026 года. Наличие нужного уровня и сроки регистрации уточняйте у выбранного экзаменационного центра.",
            "Публичное объявление CTI; ссылка на источник, не регистрация от имени пользователя.",
            "https://admin.chinesetest.cn/gonewcontent.do?id=51336724", "Открыть объявление",
        ),
        EducationalResource(
            "cti-syllabus", "Официальная программа экзамена", "HSK 3.0 · уровни 1–9",
            "В интерактивном каталоге CTI можно выбрать уровень и посмотреть темы, коммуникативные задачи, лексику, иероглифы и грамматические пункты.",
            "Публичный просмотр. Разрешение на переиздание содержимого не установлено.",
            "https://www.chinesetest.cn/syllabus", "Открыть программу CTI",
        ),
        EducationalResource(
            "cti-samples", "Официальные образцы и пробное прохождение", "HSK 3.0 · актуальная страница CTI",
            "В меню HSK3.0 находятся пакет образцов (样题包下载 / Sample Questions) и два входа в демонстрационный экзамен (体验考试 / Try HSK 3.0). Выберите нужный материал у CTI.",
            "Переход на страницу, а не автоматическая загрузка архива. Состав файлов и права на распространение не подтверждены.",
            "https://www.chinesetest.cn/hsk?lang=cn", "Открыть образцы и демо CTI",
        ),
    )),
    ResourceSection("Архив CTI · дополнительные материалы", listOf(
        EducationalResource(
            "cti-archive", "Пробники, ответы, аудио и HSKK", "Смешанный архив: прежний HSK 1–6/HSKK и HSK 7–9",
            "Есть ссылки на экзаменационные задания 1–6 с ответами и аудио, устные образцы HSKK, а также образец HSK 7–9 с отдельными звуковыми и переводческими файлами. Проверяйте версию каждого комплекта.",
            "Публичный каталог CTI. Старые комплекты не равны новому формату 3.0; право на копирование в приложение не подтверждено.",
            "https://admin.chinesetest.cn/godownload.do", "Открыть архив CTI",
        ),
        EducationalResource(
            "cti-audio", "Аудирование прежних экзаменов", "HSK 1–6 · архив 2018 года и старой программы",
            "На странице собраны записи для вариантов HSK 2018 года и материалы аудирования к прежней программе. Подходят для дополнительной практики, но не для определения структуры HSK 3.0.",
            "Публичная страница аудио. Записи не скопированы и не сохранены в HanziFlow.",
            "https://admin.chinesetest.cn/audio.do", "Открыть архив аудио",
        ),
    )),
    ResourceSection("Учебники HSK 3.0 · FLTRP", listOf(
        EducationalResource(
            "fltrp-new-course", "New HSK Course / 新HSK教程", "Издательство 外研社 (FLTRP) · каталог 2026 · HSK 1–9",
            "Издатель описывает серию из 23 книг с диалогами и учебными цифровыми ресурсами: звук, произношение, написание иероглифов. Уровни 1–6 интегрированы, 7–9 разделены по навыкам. Наличие каждого тома проверяйте у издателя.",
            "Коммерческая серия, издательские права. Каталог доступен для просмотра; покупка и материалы приобретаются отдельно.",
            "https://www.fltrp.com/c/2026-09-10/543035.shtml", "Открыть каталог новой серии",
        ),
        EducationalResource(
            "fltrp-hsk1-preview", "新HSK教程1 · официальный обзор и образцы", "FLTRP · HSK 3.0, уровень 1",
            "Страница издателя показывает содержание и образцы страниц, описывает 15 уроков, лексику и цифровые дополнения. Это знакомство с учебником, а не его полная бесплатная копия.",
            "Публичные образцы для просмотра. Полная книга и её цифровые дополнения имеют отдельные условия доступа.",
            "https://heep.fltrp.com/contents/475469828451340288?type=1", "Посмотреть образцы HSK 1",
        ),
    )),
    ResourceSection("Учебники и пробники прежнего HSK · BLCUP", listOf(
        EducationalResource(
            "blcup-standard", "HSK Standard Course / HSK标准教程", "BLCUP · прежняя система HSK 1–6",
            "Серия прежнего формата включает девять основных томов, для каждого — учебник, рабочую тетрадь и книгу преподавателя; издатель перечисляет 27 книг.",
            "Коммерческие учебники. Для HSK 3.0 используйте только как дополнительное языковое упражнение; не переносите старые требования на новый экзамен.",
            "https://www.blcup.com/SeriesBook/index/8", "Открыть каталог BLCUP",
        ),
        EducationalResource(
            "blcup-mock-series", "Сборник пробников, 2-е издание", "BLCUP · прежняя программа 2015 · HSK 1–6",
            "Серия по программе 2015 года: письменные тесты с объяснением формата, ответами, текстами и аудио для аудирования. Издатель перечисляет три позиции каталога; доступность томов уточняется там.",
            "Коммерческие материалы; право доступа к аудио зависит от условий книги.",
            "https://www.blcup.com/SeriesBook/index/1642", "Открыть серию пробников",
        ),
        EducationalResource(
            "blcup-hsk4-intensive", "Интенсивная подготовка HSK 4", "BLCUP · 2012 · прежний HSK 4 · ISBN 9787561932131",
            "Сборник из восьми пробных вариантов, материалов аудирования, ответов и рекомендаций по решению. На странице издателя доступны образцы оглавления.",
            "Коммерческое издание старого формата. Покупки не выполняются приложением.",
            "https://www.blcup.com/PInfo/index/907", "Открыть страницу интенсива HSK 4",
        ),
        EducationalResource(
            "blcup-hsk4-online", "Пробники HSK 4 с аудио: онлайн-чтение", "BLCUP · 2010 · прежний HSK 4 · ISBN 9787561928806",
            "Электронная версия сборника заданий прежнего экзамена. Издатель прямо ограничивает формат онлайн-чтением без скачивания.",
            "Не скачивать и не обходить ограничения доступа. Наличие оплаты или аккаунта проверяйте у издателя.",
            "https://www.blcup.com/PInfo/index/12800", "Открыть онлайн-издание HSK 4",
        ),
    )),
)

private val resourceHosts = setOf("admin.chinesetest.cn", "www.chinesetest.cn", "www.fltrp.com", "heep.fltrp.com", "www.blcup.com")

private fun openEducationalResource(context: Context, vm: HanziViewModel, resource: EducationalResource) {
    // The URL comes only from the local, reviewed catalogue. No user input or study data is sent.
    openHskLink(context,vm,resource.url)
}

internal fun openHskLink(context: Context, vm: HanziViewModel, url: String) {
    val uri = Uri.parse(url)
    if (uri.scheme != "https" || uri.host !in resourceHosts || uri.userInfo != null || uri.port !in listOf(-1, 443)) {
        vm.message("Адрес источника не прошёл проверку")
        return
    }
    val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
    try {
        // Directly launch a handler rather than querying installed applications, which can fail
        // under Android package visibility restrictions even when a suitable browser is present.
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        vm.message("Не найдено приложение для открытия веб-страницы")
    } catch (_: SecurityException) {
        vm.message("Открытие внешней страницы недоступно")
    }
}

@Composable
internal fun ResourceCatalogScreen(vm: HanziViewModel) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("catalog-intro") {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Официальные материалы", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Каталог проверенных ссылок · 2 декабря 2026", style = MaterialTheme.typography.bodyMedium)
                Text("HanziFlow работает офлайн. Нажатие на ссылку открывает внешний сайт в браузере; сайт может требовать интернет, аккаунт или оплату. Учебники, официальные пробники и оригинальные записи из этого каталога не включены в приложение. Автоматических загрузок и покупок нет.")
                Text("Версия экзамена важна: HSK 3.0 и старые HSK/HSKK указаны отдельно. Публичный просмотр не даёт разрешения на распространение материалов.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        resourceSections.forEachIndexed { sectionIndex, section ->
            item("resource-section-$sectionIndex") {
                Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp).semantics { heading() })
            }
            items(section.resources, key = { it.id }) { resource ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(resource.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(resource.version, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        Text(resource.description)
                        Text(resource.access, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { openEducationalResource(context, vm, resource) }, modifier = Modifier.fillMaxWidth()) {
                            Text(resource.action)
                        }
                    }
                }
            }
        }
        item("catalog-bottom") {
            Text("Доступ и состав сайтов могут меняться. Проверяйте актуальные условия у правообладателя.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 12.dp))
        }
    }
}
