package com.pva.aiassistant

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.pva.aiassistant.data.ChatStore
import com.pva.aiassistant.data.GgufModelManager
import com.pva.aiassistant.data.NativeInferenceEngine
import com.pva.aiassistant.runtime.ModelResourcePolicy
import com.pva.aiassistant.data.InferenceEngine
import kotlinx.coroutines.flow.first
import com.pva.aiassistant.data.KnowledgeStore
import com.pva.aiassistant.data.MemoryPolicy
import com.pva.aiassistant.data.KnowledgeRetriever
import com.pva.aiassistant.data.LanguageAssistant
import com.pva.aiassistant.data.ReasoningEngine
import com.pva.aiassistant.data.WebResearcher
import com.pva.aiassistant.developer.TaskJournal
import com.pva.aiassistant.files.FileContentReader
import com.pva.aiassistant.files.OfficeDocumentReader
import com.pva.aiassistant.documents.PdfDocumentReader
import com.pva.aiassistant.documents.PdfOcrReader
import com.pva.aiassistant.documents.ImageOcrReader
import com.pva.aiassistant.files.FileVault
import com.pva.aiassistant.files.ZipArchiveInspector
import com.pva.aiassistant.files.FileIndexStore
import com.pva.aiassistant.voice.VoiceController
import com.pva.aiassistant.voice.VoiceProfile
import com.pva.aiassistant.voice.VoiceProfileStore
import com.pva.aiassistant.play.VoiceGameEngine
import com.pva.aiassistant.play.StoryStudio
import com.pva.aiassistant.play.PlayCommandParser
import com.pva.aiassistant.play.GameStatsStore
import com.pva.aiassistant.play.StoryStore
import com.pva.aiassistant.project.ProjectRoadmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Bg = Color(0xFF070B1B)
private val Panel = Color(0xFF121A32)
private val Purple = Color(0xFF9B6BFF)
private val Cyan = Color(0xFF37D7F5)
private val Muted = Color(0xFFAAB8D5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { PvaTheme { PvaHome() } } }
}

private data class PvaInitialData(
    val vaultFiles: List<com.pva.aiassistant.files.FileVault.StoredFile>,
    val vaultUsage: com.pva.aiassistant.files.FileVault.Usage,
    val indexedFiles: List<com.pva.aiassistant.files.FileIndexStore.Entry>,
    val modelInfo: com.pva.aiassistant.data.GgufModelManager.ModelInfo?,
    val messages: List<com.pva.aiassistant.data.ChatStore.Message>,
    val entries: List<com.pva.aiassistant.data.KnowledgeStore.Entry>,
    val tasks: List<com.pva.aiassistant.developer.TaskJournal.Task>,
    val gameResults: List<com.pva.aiassistant.play.GameStatsStore.Stat>,
    val storySession: com.pva.aiassistant.play.StoryStudio.StorySession?
)

@Composable private fun PvaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, secondary = Purple, background = Bg, surface = Panel), content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun PvaHome() {
    val context = LocalContext.current
    val appPreferences = remember { context.getSharedPreferences("pva_settings", Context.MODE_PRIVATE) }
    var autoMemoryEnabled by remember { mutableStateOf(appPreferences.getBoolean("automatic_memory", true)) }
    var webSearchEnabled by remember { mutableStateOf(appPreferences.getBoolean("web_search", true)) }
    var autoSpeakResponses by remember { mutableStateOf(appPreferences.getBoolean("speak_ai_replies", false)) }
    val store = remember { ChatStore(context) }
    val knowledge = remember { KnowledgeStore(context) }
    val journal = remember { TaskJournal(context) }
    val modelManager = remember { GgufModelManager(context) }
    val inferenceEngine = remember { NativeInferenceEngine() }
    val fileVault = remember { FileVault(java.io.File(context.filesDir, "pva_vault")) }
    val fileIndex = remember { FileIndexStore(context) }
    var vaultFiles by remember { mutableStateOf<List<com.pva.aiassistant.files.FileVault.StoredFile>>(emptyList()) }
    var vaultUsage by remember { mutableStateOf(com.pva.aiassistant.files.FileVault.Usage(0L, com.pva.aiassistant.files.FileVault.DEFAULT_QUOTA_BYTES, 0L)) }
    var indexedFiles by remember { mutableStateOf<List<com.pva.aiassistant.files.FileIndexStore.Entry>>(emptyList()) }
    var modelInfo by remember { mutableStateOf<com.pva.aiassistant.data.GgufModelManager.ModelInfo?>(null) }
    var importingModel by remember { mutableStateOf(false) }
    var messages by remember { mutableStateOf<List<com.pva.aiassistant.data.ChatStore.Message>>(emptyList()) }
    var entries by remember { mutableStateOf<List<com.pva.aiassistant.data.KnowledgeStore.Entry>>(emptyList()) }
    var tasks by remember { mutableStateOf<List<com.pva.aiassistant.developer.TaskJournal.Task>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var editingMemoryId by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var voiceState by remember { mutableStateOf("Голосовой ввод готов") }
    var selected by remember { mutableStateOf("Главный чат") }
    val gameEngine = remember { VoiceGameEngine() }
    val gameStats = remember { GameStatsStore(context) }
    val storyStore = remember { StoryStore(context) }
    val voiceProfileStore = remember { VoiceProfileStore(context) }
    var voiceRate by remember { mutableStateOf(voiceProfileStore.load().speechRate) }
    var voicePitch by remember { mutableStateOf(voiceProfileStore.load().pitch) }
    var preferFemaleVoice by remember { mutableStateOf(voiceProfileStore.load().preferFemaleVoice) }
    var gameResults by remember { mutableStateOf<List<com.pva.aiassistant.play.GameStatsStore.Stat>>(emptyList()) }
    var gameInput by remember { mutableStateOf("") }
    var gameLog by remember { mutableStateOf(listOf("PVA: Здесь можно играть голосом или текстом. Графика и дополнительные модели не нужны.")) }
    var storyTitle by remember { mutableStateOf("Моё приключение") }
    var characterName by remember { mutableStateOf("Арина") }
    var characterRole by remember { mutableStateOf("Путешественница") }
    var characterPersonality by remember { mutableStateOf("Любознательная и смелая") }
    var characterGoal by remember { mutableStateOf("Найти древний город") }
    var storySession by remember { mutableStateOf<com.pva.aiassistant.play.StoryStudio.StorySession?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmClearAutoMemory by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    var importedName by remember { mutableStateOf("") }
    var importedText by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var translationInput by remember { mutableStateOf("") }
    var translationOutput by remember { mutableStateOf("") }
    var translating by remember { mutableStateOf(false) }
    var sourceQuery by remember { mutableStateOf("") }
    var sourceSearching by remember { mutableStateOf(false) }
    var sourceResult by remember { mutableStateOf<WebResearcher.Result?>(null) }
    var sourceLanguage by remember { mutableStateOf("ru") }
    var targetLanguage by remember { mutableStateOf("en") }
    val voice = remember { VoiceController(context, { recognized -> if (selected == "Игры и истории") gameInput = recognized else input = recognized }, { voiceState = it }, voiceProfileStore.load()) }
    DisposableEffect(Unit) { onDispose { voice.close(); inferenceEngine.unload(); store.close(); knowledge.close(); journal.close(); fileIndex.close(); gameStats.close(); storyStore.close() } }
    LaunchedEffect(Unit) {
        val initial = withContext(Dispatchers.IO) {
            LanguageAssistant.seedKnowledge(knowledge)
            PvaInitialData(
                vaultFiles = fileVault.listFiles(),
                vaultUsage = fileVault.usage(),
                indexedFiles = fileIndex.all(),
                modelInfo = modelManager.current(),
                messages = store.all(),
                entries = knowledge.all(),
                tasks = journal.all(),
                gameResults = gameStats.recent(),
                storySession = storyStore.latest()
            )
        }
        vaultFiles = initial.vaultFiles
        vaultUsage = initial.vaultUsage
        indexedFiles = initial.indexedFiles
        modelInfo = initial.modelInfo
        messages = initial.messages
        entries = initial.entries
        tasks = initial.tasks
        gameResults = initial.gameResults
        storySession = initial.storySession
    }
    LaunchedEffect(modelInfo?.sha256) {
        val path = modelInfo?.path
        if (!path.isNullOrBlank()) {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)
            val freeStorageMb = StatFs(context.filesDir.absolutePath).availableBytes / (1024L * 1024L)
            val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                (context.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus
            } else null
            val decision = ModelResourcePolicy.evaluate(
                ModelResourcePolicy.DeviceSnapshot(memoryInfo.availMem / (1024L * 1024L), freeStorageMb, thermalStatus),
                Runtime.getRuntime().availableProcessors()
            )
            if (!decision.allowLoad) {
                inferenceEngine.unload()
                notice = "Загрузка модели отложена: ${decision.reason}"
                return@LaunchedEffect
            }
            val loaded = inferenceEngine.loadModel(path, decision.maxContextTokens, decision.recommendedThreads)
            notice = loaded.fold(
                { "Локальная модель llama.cpp загружена. Контекст: ${decision.maxContextTokens} токенов; потоки CPU: ${decision.recommendedThreads}." },
                { "Ошибка запуска модели: ${it.message}" }
            )
        }
    }
        val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            importingModel = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { modelManager.import(uri) } }
                result.onSuccess { modelInfo = it; notice = "GGUF проверен и сохранён. Подготавливаю локальный движок llama.cpp…" }
                    .onFailure { notice = "Импорт модели не выполнен: ${it.message ?: "ошибка"}" }
                importingModel = false
            }
        }
    }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            importing = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val displayName = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: "imported-document.txt"
                        val extension = displayName.substringAfterLast('.', "txt").take(10).filter { it.isLetterOrDigit() }.ifBlank { "tmp" }
                        val temp = java.io.File.createTempFile("pva-import-", ".$extension", context.cacheDir)
                        try {
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                temp.outputStream().buffered().use { output ->
                                    val buffer = ByteArray(8192)
                                    var total = 0L
                                    while (true) {
                                        val n = input.read(buffer)
                                        if (n < 0) break
                                        total += n
                                        require(total <= 32L * 1024L * 1024L) { "Файл превышает лимит импорта 32 МиБ" }
                                        output.write(buffer, 0, n)
                                    }
                                }
                            } ?: throw IllegalStateException("Не удалось открыть файл")
                            val header = ByteArray(16)
                            val headerSize = temp.inputStream().use { it.read(header) }.coerceAtLeast(0)
                            val kind = com.pva.aiassistant.files.FileTypeDetector.detect(displayName, header.copyOf(headerSize)).kind
                            require(kind in setOf(
                                com.pva.aiassistant.files.FileTypeDetector.Kind.TEXT,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.CSV,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.RTF,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.PDF,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.PNG,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.JPEG,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.DOCX,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.XLSX,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.PPTX,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.ZIP
                            )) { "Этот тип пока не поддерживается для извлечения текста" }
                            val extractedText = when (kind) {
                                com.pva.aiassistant.files.FileTypeDetector.Kind.PDF -> {
                                    val pdf = PdfDocumentReader(context).read(Uri.fromFile(temp))
                                    if (pdf.likelyScanned) {
                                        val ocr = PdfOcrReader(context).read(Uri.fromFile(temp))
                                        "PDF: ${pdf.pages} стр. Распознано OCR (латиница), страниц: ${ocr.pagesProcessed}.\n\n${ocr.text}"
                                    } else pdf.text
                                }
                                com.pva.aiassistant.files.FileTypeDetector.Kind.PNG,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.JPEG -> ImageOcrReader(context).read(Uri.fromFile(temp))
                                com.pva.aiassistant.files.FileTypeDetector.Kind.DOCX,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.XLSX,
                                com.pva.aiassistant.files.FileTypeDetector.Kind.PPTX -> OfficeDocumentReader.read(temp).text
                                com.pva.aiassistant.files.FileTypeDetector.Kind.ZIP -> {
                                    val report = ZipArchiveInspector.inspect(temp)
                                    require(report.status != ZipArchiveInspector.Status.INVALID && report.status != ZipArchiveInspector.Status.REJECTED) {
                                        report.warnings.joinToString(" ").ifBlank { "Архив не прошёл проверку безопасности" }
                                    }
                                    "Проверка ZIP: ${report.status}\nЭлементов: ${report.entries.size}\nРаспакованный размер по каталогу: ${report.expandedBytes} байт\n" +
                                        report.entries.joinToString("\n") { "• ${it.name} — ${it.expandedBytes} байт${if (it.encrypted) " · зашифрован" else ""}" } +
                                        if (report.warnings.isEmpty()) "\nАрхив прошёл предварительную проверку. Извлечение пока не включено." else "\n" + report.warnings.joinToString("\n")
                                }
                                else -> FileContentReader.readPlainText(temp).text
                            }
                            val stored = fileVault.importFile(temp, displayName)
                            fileIndex.upsert(stored)
                            extractedText
                        } finally { temp.delete() }
                    }
                }
                result.onSuccess { text ->
                    importedName = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "Импортированный документ"
                    importedText = text
                    vaultFiles = fileVault.listFiles()
                    vaultUsage = fileVault.usage()
                    indexedFiles = fileIndex.all()
                    notice = "Документ импортирован и текст извлечён"
                }.onFailure { error -> notice = "Ошибка импорта: ${error.message ?: "неизвестная ошибка"}" }
                importing = false
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voice.listen() else voiceState = "Нет разрешения на микрофон"
    }
    val menu = listOf("Главный чат", "Игры и истории", "История чатов", "Память и знания", "Журнал разработчика", "Интернет и источники", "Создание программ / APK", "Изображения", "Перевод и OCR", "Документы", "Модель и ресурсы", "Настройки")
    ModalNavigationDrawer(drawerState = drawerState, drawerContent = {
        ModalDrawerSheet(drawerContainerColor = Color(0xFF0D1228), modifier = Modifier.fillMaxHeight().widthIn(max = 330.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { PvaLogo(); Spacer(Modifier.width(10.dp)); Column { Text("PVA AI Assistant", fontWeight = FontWeight.Bold); Text("Проект 3 · ARM64", color = Muted, fontSize = 12.sp) } }
                HorizontalDivider(color = Color(0xFF283451), modifier = Modifier.padding(vertical = 6.dp))
                menu.forEach { item -> NavigationDrawerItem(label = { Text(item) }, selected = selected == item, onClick = { selected = item; scope.launch { drawerState.close() } }, icon = { Icon(menuIcon(item), null) }, colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = Color(0xFF27204F), selectedTextColor = Color.White, selectedIconColor = Cyan, unselectedTextColor = Color(0xFFE2E8F7), unselectedIconColor = Muted)) }
                Spacer(Modifier.weight(1f)); Text("История хранится локально. Удаление — только вручную.", color = Muted, fontSize = 11.sp)
            }
        }
    }) {
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Bg, Color(0xFF0B1630), Color(0xFF10132B)))).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                PvaLogo(); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("PVA AI Assistant", fontSize = 18.sp, fontWeight = FontWeight.Bold); Text(voiceState, color = Muted, fontSize = 11.sp) }
                IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Default.Menu, "Инструменты", tint = Cyan) }
            }
            HorizontalDivider(color = Color(0xFF25304D))
            when (selected) {
                "Главный чат" -> {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (messages.isEmpty()) item { WelcomeCard() }
                        items(messages, key = { it.id }) { msg ->
                            val user = msg.role == "user"
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (user) Arrangement.End else Arrangement.Start) {
                                Surface(color = if (user) Color(0xFF172D62) else Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 330.dp)) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(if (user) "Вы" else "PVA", color = if (user) Cyan else Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(4.dp))
                                        Text(msg.body, color = Color(0xFFF0F4FF), fontSize = 15.sp)
                                        if (!user) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                TextButton(onClick = { voice.speak(msg.body) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) { Icon(Icons.Default.VolumeUp, null, modifier = Modifier.size(16.dp)); Text("Озвучить", fontSize = 11.sp) }
                                                TextButton(onClick = { voice.stopSpeaking() }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) { Icon(Icons.Default.Stop, null, modifier = Modifier.size(16.dp)); Text("Стоп", fontSize = 11.sp) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Surface(color = Color(0xEE0B1025), shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(if (thinking) "PVA обрабатывает запрос…" else if (inferenceEngine.state() == InferenceEngine.State.Ready) "Локальная модель llama.cpp · ARM64" else "Локальный движок недоступен · используется проверочный режим без генерации ИИ.", color = Muted, fontSize = 11.sp)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("Написать сообщение…", color = Muted) }, maxLines = 4, shape = RoundedCornerShape(20.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF39466B), focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                                IconButton(onClick = { if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) voice.listen() else permission.launch(Manifest.permission.RECORD_AUDIO) }, modifier = Modifier.size(46.dp).background(Color(0xFF272052), CircleShape)) { Icon(Icons.Default.Mic, "Голосовой ввод", tint = Cyan) }
                                IconButton(onClick = {
                                    val question = input.trim()
                                    if (question.isNotEmpty() && !thinking) {
                                        voice.stopSpeaking()
                                        input = ""; thinking = true
                                        scope.launch {
                                            try {
                                                messages = withContext(Dispatchers.IO) { store.add("user", question); store.all() }
                                                val memoryCandidate = if (autoMemoryEnabled) MemoryPolicy.candidate(question) else null
                                                if (memoryCandidate != null) withContext(Dispatchers.IO) {
                                                    val memoryTitle = "Автопамять: предпочтение или правило"
                                                    val duplicate = knowledge.findAutoMemoryDuplicate(memoryCandidate)
                                                    if (duplicate == null) {
                                                        val key = MemoryPolicy.conflictKey(memoryCandidate)
                                                        val previous = key?.let { conflictKey ->
                                                            knowledge.all().firstOrNull {
                                                                it.source == "memory:auto" &&
                                                                    MemoryPolicy.conflictKey(it.content) == conflictKey
                                                            }
                                                        }
                                                        if (previous != null) knowledge.update(previous.id, memoryTitle, memoryCandidate)
                                                        else knowledge.save(memoryTitle, memoryCandidate, "memory:auto")
                                                    }
                                                }
                                                if (memoryCandidate != null) entries = withContext(Dispatchers.IO) { knowledge.all() }
                                                val priorHistory = messages.filter { it.role == "user" || it.role == "assistant" }.dropLast(1)
                                                val contextualQuestion = ReasoningEngine.contextualize(question, priorHistory)
                                                val plan = ReasoningEngine.plan(contextualQuestion)
                                                val web = if (plan.needsWeb && webSearchEnabled) withContext(Dispatchers.IO) {
                                                    runCatching { WebResearcher.search(contextualQuestion) }.getOrNull()
                                                } else null
                                                if (inferenceEngine.state() == InferenceEngine.State.Ready) {
                                                    val durableMemory = withContext(Dispatchers.IO) {
                                                        if (autoMemoryEnabled) knowledge.all().filter { it.source == "memory:auto" }.take(12).asReversed() else emptyList()
                                                    }
                                                    val memoryContext = durableMemory.joinToString("\n") { "- ${it.content}" }
                                                    val retrievedKnowledge = withContext(Dispatchers.IO) {
                                                        KnowledgeRetriever.search(
                                                            question,
                                                            knowledge.all().map { KnowledgeRetriever.Candidate(it.title, it.content, it.source) },
                                                            limit = 4
                                                        )
                                                    }
                                                    val knowledgeContext = retrievedKnowledge.joinToString("\n\n") {
                                                        "Запись: ${it.item.title}\nТип источника: ${it.item.source}\nСодержание: ${it.item.content.take(1400)}"
                                                    }
                                                    val researchContext = web?.items.orEmpty().filter { it.pageText.length >= 180 }.take(4)
                                                        .joinToString("\n\n") { "Источник: ${it.title} (${it.domain})\nURL: ${it.url}\nМетка: ${it.trustLabel ?: "не проверен каталогом"}\nМатериал: ${it.pageText.take(1100)}" }
                                                    val promptParts = mutableListOf<String>()
                                                    if (memoryContext.isNotBlank()) promptParts += "Устойчивые предпочтения пользователя:\n$memoryContext"
                                                    if (knowledgeContext.isNotBlank()) promptParts += "Релевантные локальные знания и документы. Это сохранённые данные, а не автоматически проверенные факты:\n$knowledgeContext"
                                                    if (researchContext.isNotBlank()) promptParts += "Материалы веб-поиска (проверь даты, авторство, первоисточники и противоречия; это не гарантированная истина):\n$researchContext"
if (plan.needsWeb && researchContext.isBlank()) promptParts += if (!webSearchEnabled) "Веб-поиск отключён пользователем в настройках. Не выдавай знания модели за актуально проверенные факты." else "Пользователь запросил актуальную информацию, но прочитанные веб-источники недоступны. Честно сообщи об этом и не выдумывай свежие факты."
                                                    promptParts += "Текущий запрос и контекст диалога:\n$contextualQuestion"
                                                    val modelPrompt = promptParts.joinToString("\n\n")
                                                    val generated = inferenceEngine.generate(InferenceEngine.Request(modelPrompt, maxTokens = 512)).first()
                                                    withContext(Dispatchers.IO) { store.add("assistant", generated) }
                                                    if (autoSpeakResponses) voice.speak(generated)
                                                    withContext(Dispatchers.IO) { journal.record("Локальная генерация llama.cpp", question.take(300), "succeeded") }
                                                } else {
                                                val local = withContext(Dispatchers.IO) { knowledge.all() }
                                                val assessment = ReasoningEngine.assess(contextualQuestion, local, web)
                                                val answer = buildString {
                                                    append("План: ${plan.intent}.\n")
                                                    append("Метод: ${assessment.method}.\n")
                                                    append("Уверенность: ${assessment.confidence}.\n\n")
                                                    append(assessment.answer)
                                                    if (web != null && web.items.isNotEmpty()) {
                                                        append("\n\nИсточники для проверки:\n")
                                                        web.items.take(5).forEach { item -> append("• ${item.title} [${item.trustLabel ?: "не из каталога"}] — ${item.url}\n") }
                                                        append("\nПроверка: ${web.verification}")
                                                    }
                                                    if (plan.needsWeb && web == null) append(if (!webSearchEnabled) "\n\nВеб-поиск отключён в настройках." else "\n\nИнтернет-поиск не завершился успешно. Проверьте подключение и повторите запрос.")
                                                    append("\n\nПримечание: нейросетевая языковая модель пока не подключена; это прозрачный поисково-аналитический режим.")
                                                }
                                                withContext(Dispatchers.IO) { store.add("assistant", answer) }
                                                if (autoSpeakResponses) voice.speak(answer)
                                                withContext(Dispatchers.IO) { journal.record("Анализ и ответ", question.take(300), if (plan.needsWeb && web == null) "partial" else "succeeded") }
                                                }
                                            } catch (e: Exception) {
                                                val safeMessage = e.message?.take(180) ?: "неизвестная ошибка"
                                                val errorReply = "Не удалось обработать запрос: $safeMessage. Попробуйте ещё раз."
                                                withContext(Dispatchers.IO) { store.add("assistant", errorReply) }
                                                if (autoSpeakResponses) voice.speak(errorReply)
                                                withContext(Dispatchers.IO) { journal.record("Ошибка обработки диалога", safeMessage, "failed") }
                                            } finally {
                                                val refreshed = withContext(Dispatchers.IO) { store.all() to journal.all() }
                                                messages = refreshed.first; tasks = refreshed.second; thinking = false
                                            }
                                        }
                                    }
                                }, enabled = !thinking, modifier = Modifier.size(46.dp).background(Brush.linearGradient(listOf(Purple, Color(0xFF2656C8))), CircleShape)) { Icon(Icons.Default.ArrowUpward, "Отправить вопрос", tint = Color.White) }
                            }
                        }
                    }
                }
                "История чатов" -> {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text("История · ${messages.size}", fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); TextButton(onClick = { confirmClear = true }) { Text("Удалить всё", color = Color(0xFFFF8A8A)) } }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(messages, key = { it.id }) { m -> Surface(color = Panel, shape = RoundedCornerShape(12.dp)) { Column(Modifier.fillMaxWidth().padding(12.dp)) { Text(if (m.role == "user") "Вы" else "PVA", color = Cyan, fontSize = 11.sp); Text(m.body, color = Color.White) } } } }
                    }
                }
                "Память и знания" -> {
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Локальная база знаний", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Название") })
                        OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth(), label = { Text("Проверенное знание") }, minLines = 3)
                        Button(onClick = {
                            if (title.isNotBlank() && body.isNotBlank()) {
                                val id = editingMemoryId
                                val newTitle = title
                                val newBody = body
                                scope.launch {
                                    val updated = withContext(Dispatchers.IO) {
                                        if (id == null) knowledge.save(newTitle, newBody)
                                        else knowledge.update(id, newTitle, newBody)
                                        knowledge.all()
                                    }
                                    entries = updated
                                    title = ""; body = ""; editingMemoryId = null
                                    notice = if (id == null) "Знание сохранено локально" else "Запись памяти обновлена"
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (editingMemoryId == null) "Сохранить знание" else "Сохранить изменения")
                        }
                        if (editingMemoryId != null) {
                            TextButton(onClick = { editingMemoryId = null; title = ""; body = "" }) { Text("Отменить изменение") }
                        }
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Поиск по знаниям") }, singleLine = true)
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(entries.filter { query.isBlank() || (it.title + " " + it.content + " " + it.source).contains(query, true) }, key = { it.id }) { e ->
                                Surface(color = Panel, shape = RoundedCornerShape(12.dp)) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(e.title, color = Cyan, fontWeight = FontWeight.Bold)
                                        Text(e.content, color = Color.White)
                                        Text(if (e.source == "memory:auto") "Причина сохранения: распознано устойчивое предпочтение или явное правило." else "Источник: ${e.source}", color = Muted, fontSize = 11.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = { editingMemoryId = e.id; title = e.title; body = e.content }) { Text("Изменить") }
                                            TextButton(onClick = {
                                                scope.launch {
                                                    entries = withContext(Dispatchers.IO) {
                                                        knowledge.delete(e.id)
                                                        knowledge.all()
                                                    }
                                                    if (editingMemoryId == e.id) { editingMemoryId = null; title = ""; body = "" }
                                                    notice = "Запись памяти удалена"
                                                }
                                            }) { Text("Удалить", color = Color(0xFFFF8A8A)) }
                                        }
                                    }
                                }
                            }
                        }
                        Text("Автопамять сохраняет только устойчивые безопасные предпочтения и явные правила. Секреты, чувствительные данные и разовые запросы не сохраняются.", color = Muted, fontSize = 11.sp)
                        TextButton(onClick = { confirmClearAutoMemory = true }) { Text("Очистить автоматическую память", color = Color(0xFFFF8A8A)) }
                    }
                }
                "Журнал разработчика" -> {
                    Column(Modifier.fillMaxSize().padding(16.dp)) { Text("Журнал задач", fontSize = 21.sp, fontWeight = FontWeight.Bold); Text("Записи аудита; команды и файлы автоматически не запускаются.", color = Muted, fontSize = 12.sp); Spacer(Modifier.height(10.dp)); LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(tasks, key = { it.id }) { t -> Surface(color = Panel, shape = RoundedCornerShape(12.dp)) { Column(Modifier.fillMaxWidth().padding(12.dp)) { Text(t.title, color = Cyan, fontWeight = FontWeight.Bold); Text(t.details, color = Color.White); Text("Состояние: ${t.state}", color = Muted, fontSize = 11.sp) } } } } }
                }
                "Перевод и OCR" -> {
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Офлайн-переводчик", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Встроенный словарь фраз: русский, казахский, английский, немецкий, французский, испанский и турецкий. Это начальный словарь, а не полный машинный перевод.", color = Muted, fontSize = 12.sp)
                        Text("С какого языка", color = Cyan)
                        LanguageAssistant.languages.forEach { lang ->
                            if (lang.code == sourceLanguage) Text("● ${lang.name}", color = Color.White) else TextButton(onClick = { sourceLanguage = lang.code }) { Text(lang.name) }
                        }
                        Text("На какой язык", color = Cyan)
                        LanguageAssistant.languages.filter { it.code != sourceLanguage }.forEach { lang ->
                            FilterChip(selected = targetLanguage == lang.code, onClick = { targetLanguage = lang.code }, label = { Text(lang.name) })
                        }
                        OutlinedTextField(translationInput, { translationInput = it }, Modifier.fillMaxWidth(), label = { Text("Текст или фраза") }, minLines = 3)
                        Button(onClick = {
                            val sourceName = LanguageAssistant.languages.firstOrNull { it.code == sourceLanguage }?.name ?: sourceLanguage
                            val targetName = LanguageAssistant.languages.firstOrNull { it.code == targetLanguage }?.name ?: targetLanguage
                            if (translationInput.isNotBlank() && !translating) {
                                translating = true
                                scope.launch {
                                    val modelTranslation = if (inferenceEngine.state() == InferenceEngine.State.Ready) {
                                        runCatching {
                                            inferenceEngine.generate(InferenceEngine.Request(
                                                "Переведи текст с языка «$sourceName» на язык «$targetName». Сохрани смысл, имена, числа и форматирование. Верни только перевод без пояснений.\n\nТекст:\n$translationInput",
                                                maxTokens = 512,
                                                temperature = 0.2f
                                            )).first()
                                        }
                                    } else null
                                    translationOutput = modelTranslation?.getOrElse {
                                        "Ошибка нейросетевого перевода: ${it.message ?: "неизвестная ошибка"}"
                                    } ?: LanguageAssistant.translate(translationInput, sourceLanguage, targetLanguage)
                                    translating = false
                                }
                            }
                        }, enabled = translationInput.isNotBlank() && !translating, modifier = Modifier.fillMaxWidth()) {
                            Text(if (translating) "Перевод…" else if (inferenceEngine.state() == InferenceEngine.State.Ready) "Перевести локальной моделью" else "Перевести по офлайн-словарю")
                        }
                        if (translationOutput.isNotBlank()) Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) { Text(translationOutput, color = Color.White, modifier = Modifier.padding(14.dp)) }
                        Text(if (inferenceEngine.state() == InferenceEngine.State.Ready) "Используется локальная языковая модель. Проверяйте важные переводы." else "Без загруженной модели доступен только словарь знакомых фраз. Полноценный перевод документов ещё не подключён.", color = Muted, fontSize = 11.sp)
                    }
                }
                "Модель и ресурсы" -> {
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Локальная языковая модель", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Импорт GGUF и локальная генерация через llama.cpp (ARM64). Модель хранится в закрытой папке приложения.", color = Muted, fontSize = 12.sp)
                        Button(onClick = { modelPicker.launch(arrayOf("application/octet-stream", "application/x-gguf", "*/*")) }, enabled = !importingModel, modifier = Modifier.fillMaxWidth()) {
                            Text(if (importingModel) "Проверка и копирование…" else "Выбрать GGUF-модель")
                        }
                        if (modelInfo != null) {
                            val model = modelInfo!!
                            Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Файл проверен", color = Cyan, fontWeight = FontWeight.Bold)
                                    Text(model.name, color = Color.White)
                                    Text("Формат GGUF · версия ${model.version}", color = Muted, fontSize = 12.sp)
                                    Text("Размер: ${formatBytes(model.sizeBytes)}", color = Muted, fontSize = 12.sp)
                                    Text("SHA-256: ${model.sha256}", color = Muted, fontSize = 10.sp)
                                    Text("Состояние: ${if (inferenceEngine.state() == InferenceEngine.State.Ready) "загружена в llama.cpp" else "сохранена в памяти приложения"}", color = Cyan, fontSize = 12.sp)
                                }
                            }
                        } else {
                            Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Text("Модель пока не выбрана. Импорт проверяет сигнатуру GGUF, версию, свободное место и контрольную сумму.", color = Muted, modifier = Modifier.padding(14.dp))
                            }
                        }
                        Text("Состояние движка: ${when (val state = inferenceEngine.state()) { InferenceEngine.State.NotInstalled -> "не загружен"; InferenceEngine.State.Loading -> "загрузка модели…"; InferenceEngine.State.Ready -> "готов"; is InferenceEngine.State.Failed -> "ошибка: ${state.reason}" }}. Для запуска нужна совместимая GGUF-модель и достаточный объём оперативной памяти.", color = Muted, fontSize = 12.sp)
                    }
                }
                "Интернет и источники" -> {
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Каталог проверенных источников", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("PVA автоматически подбирает тематические домены при поиске. Официальный статус издателя не гарантирует истинность каждой отдельной публикации.", color = Muted, fontSize = 12.sp)
                        OutlinedTextField(sourceQuery, { sourceQuery = it }, Modifier.fillMaxWidth(), label = { Text("Что нужно найти") }, singleLine = true)
                        Button(onClick = {
                            val q = sourceQuery.trim()
                            if (q.isNotBlank() && !sourceSearching) {
                                sourceSearching = true
                                scope.launch {
                                    sourceResult = withContext(Dispatchers.IO) { runCatching { WebResearcher.search(q) }.getOrNull() }
                                    sourceSearching = false
                                    notice = if (sourceResult == null) "Поиск не выполнен. Проверьте интернет." else "Поиск по тематическим источникам завершён"
                                }
                            }
                        }, enabled = sourceQuery.isNotBlank() && !sourceSearching, modifier = Modifier.fillMaxWidth()) { Text(if (sourceSearching) "Ищу…" else "Искать в базе источников") }
                        sourceResult?.let { result ->
                            Text("Прочитано доменов: ${result.independentDomains} · из каталога: ${result.trustedDomains}", color = Cyan, fontSize = 12.sp)
                            Text(result.verification, color = Muted, fontSize = 11.sp)
                            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(result.items, key = { it.url }) { item ->
                                    Surface(color = Panel, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(item.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                                            Text(item.domain + (item.trustLabel?.let { " · $it" } ?: " · вне каталога"), color = Cyan, fontSize = 11.sp)
                                            Text(item.snippet, color = Muted, fontSize = 11.sp)
                                            TextButton(onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(item.url))) } }) { Text("Открыть источник") }
                                        }
                                    }
                                }
                            }
                        }
                        Text("Источники в каталоге", color = Cyan, fontWeight = FontWeight.Bold)
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(com.pva.aiassistant.data.SourceCatalog.all, key = { it.id }) { source ->
                                Surface(color = Panel, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(source.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                        Text("${source.category} · ${source.trust}", color = Cyan, fontSize = 11.sp)
                                        Text(source.useFor, color = Muted, fontSize = 11.sp)
                                        Text(source.note, color = Muted, fontSize = 10.sp)
                                        TextButton(onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(source.url))) } }) { Text(source.url) }
                                    }
                                }
                            }
                        }
                    }
                }
                "Игры и истории" -> {
                    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Голосовые игры и истории", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Простые игры прямо в диалоге. Выбери игру, говори в микрофон или вводи ответы текстом.", color = Muted, fontSize = 12.sp)
                        Text("Женский голос (если установлен на устройстве)", color = Cyan, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Предпочитать женский голос", color = Color.White, modifier = Modifier.weight(1f))
                            Switch(checked = preferFemaleVoice, onCheckedChange = { value ->
                                preferFemaleVoice = value
                                val profile = VoiceProfile(speechRate = voiceRate, pitch = voicePitch, preferFemaleVoice = value)
                                voiceProfileStore.save(profile); voice.updateProfile(profile)
                            })
                        }
                        Text("Скорость речи: ${"%.2f".format(voiceRate)}", color = Muted, fontSize = 11.sp)
                        Slider(value = voiceRate, onValueChange = { voiceRate = it }, valueRange = 0.75f..1.25f, onValueChangeFinished = {
                            val profile = VoiceProfile(speechRate = voiceRate, pitch = voicePitch, preferFemaleVoice = preferFemaleVoice)
                            voiceProfileStore.save(profile); voice.updateProfile(profile)
                        })
                        Text("Высота голоса: ${"%.2f".format(voicePitch)}", color = Muted, fontSize = 11.sp)
                        Slider(value = voicePitch, onValueChange = { voicePitch = it }, valueRange = 0.85f..1.35f, onValueChangeFinished = {
                            val profile = VoiceProfile(speechRate = voiceRate, pitch = voicePitch, preferFemaleVoice = preferFemaleVoice)
                            voiceProfileStore.save(profile); voice.updateProfile(profile)
                        })
                        val gameChoices = listOf(
                            "Города" to VoiceGameEngine.Mode.CITIES,
                            "Слова" to VoiceGameEngine.Mode.WORDS,
                            "Загадки" to VoiceGameEngine.Mode.RIDDLES,
                            "Угадай предмет" to VoiceGameEngine.Mode.YES_NO,
                            "Ассоциации" to VoiceGameEngine.Mode.ASSOCIATIONS,
                            "Викторина" to VoiceGameEngine.Mode.QUIZ,
                            "Правда или ложь" to VoiceGameEngine.Mode.TRUE_FALSE
                        )
                        gameChoices.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                pair.forEach { (label, mode) ->
                                    Button(onClick = { val reply = gameEngine.start(mode); gameLog = gameLog + "PVA: ${reply.text}"; voice.speak(reply.text) }, modifier = Modifier.weight(1f)) { Text(label) }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                val mode = gameEngine.currentMode()?.name
                                val reply = gameEngine.stop()
                                if (mode != null) scope.launch { gameResults = withContext(Dispatchers.IO) { gameStats.record(mode, reply.score ?: 0); gameStats.recent() } }
                                gameLog = gameLog + "PVA: ${reply.text}"; voice.speak(reply.text)
                            }) { Text("Стоп игра") }
                            Text("Очки: ${gameEngine.score()}", color = Cyan, modifier = Modifier.align(Alignment.CenterVertically))
                        }
                        Text("Сохранённых результатов: ${gameResults.size}", color = Muted, fontSize = 10.sp)
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(gameLog.takeLast(30)) { line -> Surface(color = Panel, shape = RoundedCornerShape(12.dp)) { Text(line, color = Color.White, modifier = Modifier.fillMaxWidth().padding(10.dp)) } }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(gameInput, { gameInput = it }, Modifier.weight(1f), placeholder = { Text("Ответ или команда…") }, maxLines = 2)
                            IconButton(onClick = { if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) voice.listen() else permission.launch(Manifest.permission.RECORD_AUDIO) }) { Icon(Icons.Default.Mic, "Говорить", tint = Cyan) }
                            IconButton(onClick = {
                                val value = gameInput.trim()
                                if (value.isNotEmpty()) {
                                    gameLog = gameLog + "Вы: $value"
                                    val activeModeBefore = gameEngine.currentMode()?.name
                                    val command = PlayCommandParser.parse(value)
                                    val reply = when (command.action) {
                                        PlayCommandParser.Action.START -> gameEngine.start(command.mode!!)
                                        PlayCommandParser.Action.STOP -> {
                                            val mode = gameEngine.currentMode()?.name
                                            val stopped = gameEngine.stop()
                                            if (mode != null) scope.launch { gameResults = withContext(Dispatchers.IO) { gameStats.record(mode, stopped.score ?: 0); gameStats.recent() } }
                                            stopped
                                        }
                                        PlayCommandParser.Action.NONE -> {
                                            if (gameEngine.currentMode() == null && storySession?.isActive == true) {
                                                val currentStory = storySession!!
                                                val continuationPrompt = StoryStudio.buildContinuationPrompt(currentStory, value)
                                                storySession = StoryStudio.appendTurn(currentStory, "Пользователь", value)
                                                scope.launch { withContext(Dispatchers.IO) { storyStore.save(storySession!!) } }
                                                if (inferenceEngine.state() == InferenceEngine.State.Ready) {
                                                    scope.launch {
                                                        val generated = runCatching {
                                                            inferenceEngine.generate(InferenceEngine.Request(continuationPrompt, maxTokens = 420)).first()
                                                        }
                                                        generated.onSuccess { scene ->
                                                            val updatedStory = storySession
                                                            if (updatedStory != null && updatedStory.id == currentStory.id && updatedStory.isActive) {
                                                                storySession = StoryStudio.appendTurn(updatedStory, "PVA", scene)
                                                                withContext(Dispatchers.IO) { storyStore.save(storySession!!) }
                                                            }
                                                            gameLog = gameLog + "PVA: $scene"
                                                            voice.speak(scene)
                                                        }.onFailure {
                                                            val message = "Не удалось продолжить историю локальной моделью: ${it.message ?: "ошибка генерации"}"
                                                            gameLog = gameLog + "PVA: $message"
                                                            voice.speak(message)
                                                        }
                                                    }
                                                    VoiceGameEngine.Reply("Выбор добавлен. PVA готовит продолжение истории локальной моделью…")
                                                } else VoiceGameEngine.Reply("Выбор сохранён в истории. Для автоматического продолжения загрузите совместимую GGUF-модель в разделе «Модель и ресурсы».")
                                            } else gameEngine.accept(value)
                                        }
                                    }
                                    if (reply.finished && command.action == PlayCommandParser.Action.NONE) {
                                        scope.launch { gameResults = withContext(Dispatchers.IO) { gameStats.record(activeModeBefore ?: "Игра", reply.score ?: gameEngine.score()); gameStats.recent() } }
                                    }
                                    gameLog = gameLog + "PVA: ${reply.text}"
                                    voice.speak(reply.text)
                                    gameInput = ""
                                }
                            }) { Icon(Icons.Default.Send, "Ответить", tint = Cyan) }
                        }
                        HorizontalDivider(color = Color(0xFF283451))
                        Text("Создание истории", color = Cyan, fontWeight = FontWeight.Bold)
                        OutlinedTextField(storyTitle, { storyTitle = it }, Modifier.fillMaxWidth(), label = { Text("Название истории") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(characterName, { characterName = it }, Modifier.weight(1f), label = { Text("Персонаж") }, singleLine = true)
                            OutlinedTextField(characterRole, { characterRole = it }, Modifier.weight(1f), label = { Text("Роль") }, singleLine = true)
                        }
                        OutlinedTextField(characterPersonality, { characterPersonality = it }, Modifier.fillMaxWidth(), label = { Text("Характер") }, singleLine = true)
                        OutlinedTextField(characterGoal, { characterGoal = it }, Modifier.fillMaxWidth(), label = { Text("Цель персонажа") }, singleLine = true)
                        Button(onClick = {
                            runCatching {
                                val character = StoryStudio.createCharacter(characterName, characterRole, characterPersonality, "Создан пользователем", characterGoal)
                                storySession = StoryStudio.createStory(storyTitle, StoryStudio.Genre.ADVENTURE, listOf(character))
                                val createdStory = storySession!!
                                scope.launch { withContext(Dispatchers.IO) { storyStore.save(createdStory) } }
                                val welcome = if (inferenceEngine.state() == InferenceEngine.State.Ready) "История «$storyTitle» создана. Можно выбирать действия — локальная модель будет продолжать сюжет." else "История «$storyTitle» создана и сохраняется. Для автоматического продолжения загрузите совместимую GGUF-модель."
                                gameLog = gameLog + "PVA: $welcome"; voice.speak(welcome)
                            }.onFailure { notice = it.message ?: "Не удалось создать историю" }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Создать историю и персонажа") }
                        storySession?.let { session ->
                            Text("Создано: ${session.title} · ${session.genre} · ${session.characters.size} персонаж(а)", color = Cyan, fontSize = 12.sp)
                            if (session.turns.isNotEmpty()) {
                                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 180.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    items(session.turns.takeLast(12), key = { it.turn }) { turn ->
                                        Text("${turn.speaker}: ${turn.text}", color = if (turn.speaker == "PVA") Cyan else Color.White, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                "Настройки" -> {
                    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Настройки PVA", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Автоматическая память", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text("Сохранять и использовать только явные устойчивые предпочтения и правила. Чувствительные данные блокируются.", color = Muted, fontSize = 11.sp)
                                }
                                Switch(checked = autoMemoryEnabled, onCheckedChange = { value ->
                                    autoMemoryEnabled = value
                                    appPreferences.edit().putBoolean("automatic_memory", value).apply()
                                })
                            }
                        }
                        Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Автоматический интернет-поиск", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text("Разрешать поиск актуальных сведений в интернете, когда запрос этого требует.", color = Muted, fontSize = 11.sp)
                                }
                                Switch(checked = webSearchEnabled, onCheckedChange = { value ->
                                    webSearchEnabled = value
                                    appPreferences.edit().putBoolean("web_search", value).apply()
                                })
                            }
                        }
                        Text("Модель: ${if (inferenceEngine.state() == InferenceEngine.State.Ready) "локальная модель загружена" else "локальная модель не готова"}", color = Cyan)
                        Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Озвучивать ответы ИИ", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text("Автоматически читать вслух новые ответы в чате. Можно повторить ответ или остановить воспроизведение.", color = Muted, fontSize = 11.sp)
                                }
                                Switch(checked = autoSpeakResponses, onCheckedChange = { enabled ->
                                    autoSpeakResponses = enabled
                                    appPreferences.edit().putBoolean("speak_ai_replies", enabled).apply()
                                    if (!enabled) voice.stopSpeaking()
                                })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { voice.speak("Проверка озвучивания ответов PVA.") }) { Text("Проверить голос") }
                            OutlinedButton(onClick = { voice.stopSpeaking() }) { Text("Остановить озвучивание") }
                        }
                        Text("История чатов, база знаний и импортированные файлы хранятся локально в приложении. Очистка автоматической памяти не удаляет ручные знания.", color = Muted, fontSize = 12.sp)
                    }
                }
                "Документы" -> {
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Импорт документов", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("TXT, MD, CSV, JSON, XML, DOCX, XLSX, PPTX и PDF (до 32 МиБ). Для PNG/JPEG и сканированных PDF (до 20 страниц) доступно OCR латинского текста. Кириллица пока не поддерживается; ZIP проходит только предварительную проверку без распаковки.", color = Muted, fontSize = 12.sp)
                        Text("Хранилище: ${vaultFiles.size} файлов · ${(vaultUsage.usedBytes / (1024 * 1024))} МиБ из ${(vaultUsage.quotaBytes / (1024 * 1024 * 1024))} ГиБ", color = Cyan, fontSize = 12.sp)
                        Text("Индекс SQLite: ${indexedFiles.size} записей", color = Muted, fontSize = 11.sp)
                        Button(onClick = { documentPicker.launch(arrayOf("*/*")) }, enabled = !importing, modifier = Modifier.fillMaxWidth()) { Text(if (importing) "Импорт…" else "Выбрать документ") }
                        if (importedText.isNotBlank()) {
                            Text(importedName, color = Cyan, fontWeight = FontWeight.Bold)
                            Button(onClick = { scope.launch { entries = withContext(Dispatchers.IO) { knowledge.save(importedName, importedText, "document:$importedName"); knowledge.all() }; notice = "Документ сохранён в базу знаний" } }, modifier = Modifier.fillMaxWidth()) { Text("Сохранить текст в базу знаний") }
                            Surface(color = Panel, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { LazyColumn(Modifier.padding(12.dp)) { item { Text(importedText, color = Color.White) } } }
                        } else {
                            Surface(color = Panel, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().weight(1f)) { Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) { Text("Выберите документ. Импортированный текст можно отдельно сохранить в знания.", color = Muted) } }
                        }
                    }
                }
                else -> FeatureStatus(selected)
            }
            if (notice.isNotBlank()) { Text(notice, color = Cyan, modifier = Modifier.padding(8.dp)); LaunchedEffect(notice) { kotlinx.coroutines.delay(2200); notice = "" } }
        }
    }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false }, title = { Text("Удалить всю историю?") }, text = { Text("Будут удалены все сохранённые сообщения. База знаний останется отдельно и не будет затронута.") }, confirmButton = { TextButton(onClick = { scope.launch { withContext(Dispatchers.IO) { store.clearAll() }; messages = emptyList(); confirmClear = false } }) { Text("Удалить", color = Color(0xFFFF8A8A)) } }, dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Отмена") } })
    if (confirmClearAutoMemory) AlertDialog(
        onDismissRequest = { confirmClearAutoMemory = false },
        title = { Text("Очистить автоматическую память?") },
        text = { Text("Будут удалены только автоматически сохранённые предпочтения и правила. Ручные знания и импортированные документы останутся.") },
        confirmButton = {
            TextButton(onClick = {
                val ids = entries.filter { it.source == "memory:auto" }.map { it.id }
                scope.launch {
                    entries = withContext(Dispatchers.IO) {
                        ids.forEach { knowledge.delete(it) }
                        knowledge.all()
                    }
                    val currentEditingId = editingMemoryId
                    if (currentEditingId != null && currentEditingId in ids) { editingMemoryId = null; title = ""; body = "" }
                    confirmClearAutoMemory = false
                }
                notice = "Автоматическая память очищена"
            }) { Text("Очистить", color = Color(0xFFFF8A8A)) }
        },
        dismissButton = { TextButton(onClick = { confirmClearAutoMemory = false }) { Text("Отмена") } }
    )
}

@Composable private fun FeatureStatus(name: String) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        val detail = when (name) {
            "Интернет и источники" -> "Каталог официальных, научных и справочных ресурсов подключён. Поиск автоматически ограничивает выдачу тематически подходящими доменами; найденные страницы всё равно требуют проверки."
            "Создание программ / APK" -> "Журнал задач работает. Безопасное редактирование файлов, запуск Gradle и сборка APK ещё не подключены."
            "Изображения" -> "Генерация изображений требует отдельного движка или сетевого сервиса; пока ничего не генерируется."
            "Перевод и OCR" -> "Доступен начальный офлайн-словарь фраз на 7 языках и OCR для PNG/JPEG на латинице. Полноценный нейросетевой перевод и OCR кириллицы ещё не подключены."
            "Документы" -> "Импорт поддерживает TXT, MD, CSV, RTF, DOCX, XLSX, PPTX и PDF. Для PNG/JPEG и сканированных PDF до 20 страниц подключено OCR латинского текста; кириллица пока не поддерживается. ZIP проходит предварительную проверку без распаковки."
            "Модель и ресурсы" -> "Статус: языковая модель не установлена. Следующий этап — выбрать совместимый GGUF и движок ARM64."
            else -> "Настройки будут активированы после подключения соответствующих модулей."
        }
        Text(detail, color = Muted)
        Surface(color = Panel, shape = RoundedCornerShape(14.dp)) { Text("Статус: в разработке · функции не заявляются готовыми до проверки", color = Cyan, modifier = Modifier.padding(14.dp)) }
    }
}

private fun menuIcon(item: String) = when (item) {
    "История чатов" -> Icons.Default.History
    "Память и знания" -> Icons.Default.Psychology
    "Журнал разработчика" -> Icons.Default.FactCheck
    "Интернет и источники" -> Icons.Default.Public
    "Создание программ / APK" -> Icons.Default.Code
    "Изображения" -> Icons.Default.Image
    "Перевод и OCR" -> Icons.Default.Translate
    "Документы" -> Icons.Default.FolderOpen
    "Игры и истории" -> Icons.Default.SportsEsports
    "Модель и ресурсы" -> Icons.Default.Memory
    "Настройки" -> Icons.Default.Settings
    else -> Icons.Default.Chat
}

@Composable private fun PvaLogo() { Box(Modifier.size(42.dp).background(Brush.linearGradient(listOf(Purple, Cyan)), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Text("PVA", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp) } }

@Composable private fun WelcomeCard() { Surface(color = Panel, shape = RoundedCornerShape(22.dp)) { Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("Привет! Я PVA.", fontSize = 22.sp, fontWeight = FontWeight.Bold); Text("Я могу поддержать простой диалог, искать сохранённые знания и переводить знакомые фразы офлайн. Полноценная языковая модель пока не подключена.", color = Color(0xFFD9E4F8)); Text("Функции будут включаться после реальной интеграции и проверки.", color = Cyan, fontSize = 12.sp) } } }

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f ГБ".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f МБ".format(bytes / (1024.0 * 1024.0))
    else -> "$bytes байт"
}
