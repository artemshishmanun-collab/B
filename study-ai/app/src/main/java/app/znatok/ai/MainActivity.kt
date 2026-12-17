package app.znatok.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.googlecode.tesseract.android.TessBaseAPI
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private val Bg = Color(0xFF101116)
private val Panel = Color(0xFF1B1D25)
private val Accent = Color(0xFFB8A5FF)
private val Muted = Color(0xFF9B9CAA)

class MainActivity : ComponentActivity() {
    private var engine: Engine? = null
    private var conversation: com.google.ai.edge.litertlm.Conversation? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ZnatokScreen(
            modelExists = { modelFile().exists() },
            downloadModel = { progress -> downloadModel(progress) },
            ask = { prompt -> askModel(prompt) },
            readImage = { bitmap -> recognize(bitmap) }
        ) }
    }

    private fun modelFile() = File(filesDir, "models/gemma3-1b-it-int4.litertlm")

    private suspend fun downloadModel(progress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val dir = File(filesDir, "models").apply { mkdirs() }
        val target = modelFile()
        val part = File(dir, "model.download")
        val url = URL("https://huggingface.co/litert-community/Gemma3-1B-IT/resolve/main/gemma3-1b-it-int4.litertlm")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 30000
            readTimeout = 60000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ZnatokAI-Android")
        }
        try {
            connection.connect()
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Сервер модели вернул HTTP ${connection.responseCode}. Для Gemma нужно принять условия лицензии на Hugging Face.")
            }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                part.outputStream().buffered().use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    var done = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        done += count
                        if (total > 0) progress(((done * 100) / total).toInt())
                    }
                }
            }
            if (part.length() < 100_000_000L) throw IllegalStateException("Файл модели получился слишком маленьким. Проверь доступ к модели.")
            if (!part.renameTo(target)) throw IllegalStateException("Не удалось сохранить модель.")
            progress(100)
        } finally { connection.disconnect() }
    }

    private suspend fun askModel(prompt: String): String = withContext(Dispatchers.IO) {
        val model = modelFile()
        if (!model.exists()) return@withContext "Сначала скачай модель в разделе настройки."
        if (engine == null) {
            val e = Engine(EngineConfig(modelPath = model.absolutePath, backend = Backend.CPU(), cacheDir = cacheDir.absolutePath))
            e.initialize()
            engine = e
            conversation = e.createConversation()
        }
        conversation!!.sendMessage(prompt).text
    }

    private suspend fun recognize(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val dataDir = File(filesDir, "tessdata").apply { mkdirs() }
        val rus = File(dataDir, "rus.traineddata")
        val eng = File(dataDir, "eng.traineddata")
        suspend fun fetch(file: File, lang: String) {
            if (file.exists() && file.length() > 100_000) return
            val url = URL("https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/$lang.traineddata")
            (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20000; readTimeout = 30000
                inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
                disconnect()
            }
        }
        fetch(rus, "rus"); fetch(eng, "eng")
        val api = TessBaseAPI()
        if (!api.init(filesDir.absolutePath, "rus+eng")) return@withContext "Не удалось запустить распознавание текста."
        api.setImage(bitmap)
        val text = api.getUTF8Text().orEmpty()
        api.end()
        text.trim()
    }

    override fun onDestroy() {
        conversation?.close()
        engine?.close()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZnatokScreen(
    modelExists: () -> Boolean,
    downloadModel: suspend ((Int) -> Unit) -> Unit,
    ask: suspend (String) -> String,
    readImage: suspend (Bitmap) -> String
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var subject by remember { mutableStateOf("Авто") }
    var input by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("Привет! Я Знаток AI. Сфотографируй задание или напиши его сюда.") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var hasModel by remember { mutableStateOf(modelExists()) }
    var showSettings by remember { mutableStateOf(!hasModel) }
    val subjects = listOf("Авто", "Математика", "Физика", "История")
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            busy = true; status = "Распознаю текст…"
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }
                if (bitmap != null) {
                    val text = readImage(bitmap)
                    input = text
                    status = if (text.isBlank()) "Текст не распознан. Попробуй другое фото." else "Текст распознан. Проверь его и нажми «Решить»."
                } else status = "Не удалось открыть изображение."
            } catch (e: Exception) { status = "Ошибка OCR: ${e.message}" }
            busy = false
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) scope.launch {
            busy = true; status = "Распознаю текст…"
            try {
                input = readImage(bitmap)
                status = if (input.isBlank()) "Не удалось распознать текст." else "Готово. Проверь распознанный текст."
            } catch (e: Exception) { status = "Ошибка OCR: ${e.message}" }
            busy = false
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Accent, onPrimary = Color(0xFF211A38), background = Bg,
        surface = Panel, onSurface = Color(0xFFF3F0FF), secondary = Accent
    )) {
        Scaffold(containerColor = Bg, topBar = {
            TopAppBar(
                title = { Column {
                    Text("Знаток AI", fontWeight = FontWeight.Bold, fontSize = 21.sp)
                    Text("ОФЛАЙН-РЕПЕТИТОР • 8–9 КЛАСС", fontSize = 10.sp, color = Muted, letterSpacing = 1.sp)
                } },
                actions = { TextButton(onClick = { showSettings = !showSettings }) { Text("Модель") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg, titleContentColor = Color.White)
            )
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (showSettings) {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Локальный интеллект", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(if (hasModel) "Модель установлена на телефоне. Можно работать без интернета." else "Для первого запуска скачай языковую модель (~584 МБ). После загрузки ответы будут работать офлайн.", color = Muted, fontSize = 13.sp)
                            if (!hasModel) {
                                Button(onClick = {
                                    scope.launch {
                                        busy = true; status = "Загружаю модель…"; progress = 0
                                        try { downloadModel { progress = it }; hasModel = true; status = "Модель готова. Интернет больше не нужен." }
                                        catch (e: Exception) { status = e.message ?: "Не удалось скачать модель." }
                                        busy = false
                                    }
                                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Загрузка $progress%" else "Скачать модель") }
                                if (busy) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                                Text("Модель Gemma распространяется по собственной лицензии Google. Перед загрузкой нужно принять её условия на Hugging Face.", color = Muted, fontSize = 11.sp)
                            } else {
                                Text("Gemma 3 1B • INT4 • локально", color = Accent, fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = { showSettings = false }) { Text("Перейти к заданиям") }
                            }
                        }
                    }
                }
                Text("ПРЕДМЕТ", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    subjects.forEach { item ->
                        FilterChip(selected = subject == item, onClick = { subject = item }, label = { Text(item) })
                    }
                }
                Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("ОТВЕТ РЕПЕТИТОРА", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Spacer(Modifier.weight(1f))
                            Text("●", color = if (hasModel) Color(0xFF78D6A0) else Color(0xFFFFC16B))
                            Text(if (hasModel) " локальная модель" else " модель не установлена", color = Muted, fontSize = 10.sp)
                        }
                        LazyColumn(Modifier.weight(1f)) {
                            item { Text(answer, color = Color(0xFFF1EFF8), fontSize = 15.sp, lineHeight = 23.sp) }
                        }
                        if (status.isNotBlank()) Text(status, color = Accent, fontSize = 12.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicTextField(value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp, max = 140.dp), textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp, lineHeight = 21.sp), decorationBox = { inner ->
                            Box { if (input.isEmpty()) Text("Напиши задачу или распознанный текст появится здесь…", color = Muted, fontSize = 14.sp); inner() }
                        })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { camera.launch(null) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Камера") }
                            OutlinedButton(onClick = { gallery.launch("image/*") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Фото") }
                            Button(onClick = {
                                if (input.isNotBlank()) scope.launch {
                                    busy = true; status = "Думаю…"
                                    val prompt = """Ты — школьный репетитор на русском языке для ученика 8–9 класса. Предмет: $subject. Решай внимательно и понятно. Для математики и физики показывай дано, формулы, подстановку, вычисления и ответ с единицами. Для истории объясняй причины, ход событий и последствия, проверяй даты. Не выдумывай неизвестные данные. Если условие распознано с ошибками, сначала укажи сомнительные места.
Задание: $input"""
                                    try { answer = ask(prompt); status = "Готово" }
                                    catch (e: Exception) { status = "Ошибка модели: ${e.message}" }
                                    busy = false
                                }
                            }, enabled = !busy && hasModel && input.isNotBlank(), modifier = Modifier.weight(1.2f)) { Text(if (busy) "…" else "Решить") }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

