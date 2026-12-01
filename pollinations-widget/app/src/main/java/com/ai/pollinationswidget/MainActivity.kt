package com.ai.pollinationswidget

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

open class MainActivity : Activity() {
    private lateinit var conversationView: TextView
    private lateinit var conversationScroll: ScrollView
    private lateinit var messageInput: EditText
    private lateinit var statusView: TextView
    private lateinit var sendButton: Button
    private lateinit var roleButton: Button

    private var messages = JSONArray()
    private var latestAnswer = ""
    private var isSending = false
    private var textToSpeech: TextToSpeech? = null
    private var textToSpeechReady = false

    private val preferences by lazy {
        getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(if (this is WidgetChatActivity) R.layout.widget_chat_overlay else R.layout.activity_main)

        conversationView = findViewById(R.id.text_conversation)
        conversationScroll = findViewById(R.id.scroll_conversation)
        messageInput = findViewById(R.id.edit_message)
        statusView = findViewById(R.id.text_status)
        sendButton = findViewById(R.id.button_send)
        roleButton = findViewById(R.id.button_role)

        sendButton.setOnClickListener { sendMessage() }
        findViewById<Button>(R.id.button_mic).setOnClickListener { startSpeechInput() }
        findViewById<Button>(R.id.button_key).setOnClickListener { showApiKeyDialog() }
        findViewById<Button>(R.id.button_speak).setOnClickListener { speakLatestAnswer() }
        findViewById<Button>(R.id.button_clear).setOnClickListener { confirmClearHistory() }
        roleButton.setOnClickListener { cycleRole() }

        messageInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else false
        }

        loadHistory()
        renderConversation()
        updateRoleLabel()
        animateEntrance()
        initTextToSpeech()

        if (intent.getBooleanExtra(EXTRA_START_VOICE, false)) {
            window.decorView.post { startSpeechInput() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_START_VOICE, false)) {
            window.decorView.post { startSpeechInput() }
        }
    }

    private fun animateEntrance() {
        val root = findViewById<View>(R.id.chat_root) ?: return
        root.alpha = 0f
        root.translationY = 18f
        root.animate().alpha(1f).translationY(0f)
            .setDuration(240).setInterpolator(android.view.animation.DecelerateInterpolator())
            .start()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                val languageResult = textToSpeech?.setLanguage(Locale("ru", "RU"))
                textToSpeechReady =
                    languageResult != TextToSpeech.LANG_MISSING_DATA &&
                    languageResult != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    private fun loadHistory() {
        messages = try {
            JSONArray(preferences.getString(KEY_HISTORY, "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        for (index in messages.length() - 1 downTo 0) {
            val item = messages.optJSONObject(index) ?: continue
            if (item.optString("role") == "assistant") {
                latestAnswer = item.optString("content")
                break
            }
        }
    }

    private fun saveHistory() {
        preferences.edit()
            .putString(KEY_HISTORY, messages.toString())
            .putString(KEY_LATEST_ANSWER, latestAnswer)
            .apply()
    }

    private fun renderConversation() {
        val transcript = StringBuilder()
        for (index in 0 until messages.length()) {
            val item = messages.optJSONObject(index) ?: continue
            val role = item.optString("role")
            val content = item.optString("content")
            when (role) {
                "user" -> transcript.append("●  Ты\n").append(content)
                "assistant" -> transcript.append("✦  ").append(ROLE_NAMES[getRoleIndex()]).append("\n").append(content)
                else -> continue
            }
            transcript.append("\n\n")
        }
        conversationView.text = if (transcript.isEmpty()) {
            "Привет! Я Pollinations. Выбери роль и напиши, чем помочь."
        } else transcript.toString().trim()

        conversationView.alpha = 0.72f
        conversationView.animate().alpha(1f).setDuration(180).start()
        conversationScroll.post { conversationScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendMessage() {
        if (isSending) return
        val question = messageInput.text.toString().trim()
        if (question.isEmpty()) return

        messages.put(JSONObject().put("role", "user").put("content", question))
        trimHistory()
        saveHistory()
        renderConversation()
        messageInput.setText("")
        isSending = true
        sendButton.isEnabled = false
        sendButton.text = "Отправляю…"
        sendButton.animate().scaleX(0.97f).scaleY(0.97f).setDuration(100).withEndAction {
            sendButton.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }.start()
        statusView.text = "✦  Думаю над ответом…"

        val requestBody = buildRequestBody()
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 25000
                    readTimeout = 60000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                    val apiKey = preferences.getString(KEY_API_KEY, "").orEmpty().trim()
                    if (apiKey.isNotEmpty()) setRequestProperty("Authorization", "Bearer $apiKey")
                }

                connection.outputStream.use { it.write(requestBody.toString().toByteArray(Charsets.UTF_8)) }
                val statusCode = connection.responseCode
                val responseText = if (statusCode in 200..299) {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } else {
                    connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                }

                if (statusCode !in 200..299) {
                    val serverMessage = try {
                        JSONObject(responseText).optJSONObject("error")?.optString("message").orEmpty()
                    } catch (_: Exception) { "" }
                    val message = when (statusCode) {
                        401, 403 -> "Pollinations требует авторизацию. Добавь свой API-ключ через кнопку «Ключ»."
                        402 -> "На балансе Pollinations недостаточно средств или лимита."
                        else -> if (serverMessage.isNotBlank()) "Ошибка API: $serverMessage" else "Сервер вернул HTTP $statusCode"
                    }
                    throw IllegalStateException(message)
                }

                val responseJson = JSONObject(responseText)
                val content = responseJson.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").opt("content")
                val answer = if (content is String) content else content?.toString().orEmpty()
                if (answer.isBlank()) throw IllegalStateException("Модель вернула пустой ответ. Попробуй ещё раз.")

                runOnUiThread {
                    messages.put(JSONObject().put("role", "assistant").put("content", answer))
                    trimHistory()
                    latestAnswer = answer
                    saveHistory()
                    renderConversation()
                    statusView.text = "●  На связи"
                    finishSending()
                    PollinationsWidgetProvider.updateAll(this, answer)
                    speakLatestAnswer()
                }
            } catch (error: Exception) {
                val errorMessage = error.message ?: "Не удалось подключиться к Pollinations."
                runOnUiThread {
                    statusView.text = errorMessage
                    finishSending()
                    Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun finishSending() {
        isSending = false
        sendButton.isEnabled = true
        sendButton.text = "Отправить"
    }

    private fun buildRequestBody(): JSONObject {
        val requestMessages = JSONArray()
        requestMessages.put(JSONObject().put("role", "system").put("content", rolePrompt()))
        val firstIndex = (messages.length() - 20).coerceAtLeast(0)
        for (index in firstIndex until messages.length()) {
            requestMessages.put(messages.getJSONObject(index))
        }
        return JSONObject().put("model", MODEL_ID).put("messages", requestMessages)
    }

    private fun rolePrompt(): String = when (getRoleIndex()) {
        1 -> "Ты опытный помощник-программист. Объясняй код понятными шагами, помогай находить ошибки и предлагай безопасные практичные решения. Не выдумывай результаты запуска."
        2 -> "Ты терпеливый учитель. Объясняй сложное простыми словами, используй короткие примеры и помогай человеку самому понять тему."
        3 -> "Ты дружелюбный собеседник. Поддерживай естественный, уважительный разговор, задавай уместные уточняющие вопросы и не притворяйся человеком."
        4 -> "Ты творческий помощник. Предлагай оригинальные идеи, сюжеты, названия и необычные подходы, сохраняя ясность."
        else -> "Ты полезный универсальный AI-помощник. Отвечай понятно, доброжелательно и по делу на языке пользователя."
    }

    private fun getRoleIndex(): Int =
        preferences.getInt(KEY_ROLE, 0).coerceIn(0, ROLE_NAMES.lastIndex)

    private fun updateRoleLabel() {
        roleButton.text = "Роль: " + ROLE_NAMES[getRoleIndex()] + "  ↻"
    }

    private fun cycleRole() {
        val next = (getRoleIndex() + 1) % ROLE_NAMES.size
        preferences.edit().putInt(KEY_ROLE, next).apply()
        updateRoleLabel()
        statusView.text = "Выбрана роль: " + ROLE_NAMES[next]
        PollinationsWidgetProvider.updateAll(this)
        roleButton.animate().rotationBy(12f).setDuration(100).withEndAction {
            roleButton.animate().rotation(0f).setDuration(120).start()
        }.start()
    }

    private fun trimHistory() {
        if (messages.length() <= 30) return
        val shortened = JSONArray()
        for (index in messages.length() - 24 until messages.length()) {
            shortened.put(messages.getJSONObject(index))
        }
        messages = shortened
    }

    private fun showApiKeyDialog() {
        val keyInput = EditText(this).apply {
            hint = "sk_…"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(preferences.getString(KEY_API_KEY, "").orEmpty())
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("Подключение Pollinations")
            .setMessage("Текущий API требует авторизацию для генерации текста. Вставь свой ключ Pollinations. Он хранится только на этом устройстве. Не вставляй чужие ключи.")
            .setView(keyInput)
            .setPositiveButton("Сохранить") { _, _ ->
                preferences.edit().putString(KEY_API_KEY, keyInput.text.toString().trim()).apply()
                Toast.makeText(this, "Ключ сохранён на устройстве", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Удалить") { _, _ ->
                preferences.edit().remove(KEY_API_KEY).apply()
                Toast.makeText(this, "Ключ удалён", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun startSpeechInput() {
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Говори, я слушаю")
        }
        try {
            startActivityForResult(speechIntent, REQUEST_SPEECH)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "На устройстве нет приложения для распознавания речи.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Uses the Android speech-recognition activity result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_SPEECH && resultCode == RESULT_OK) {
            val recognized = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (recognized.isNotBlank()) {
                messageInput.setText(recognized)
                sendMessage()
            }
        }
    }

    private fun speakLatestAnswer() {
        if (latestAnswer.isBlank()) {
            Toast.makeText(this, "Пока нечего озвучивать", Toast.LENGTH_SHORT).show()
            return
        }
        if (textToSpeechReady) {
            textToSpeech?.speak(latestAnswer, TextToSpeech.QUEUE_FLUSH, null, "pollinations-answer")
        } else {
            Toast.makeText(this, "Синтез речи ещё не готов. Проверь голосовые данные русского языка в настройках Android.", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmClearHistory() {
        AlertDialog.Builder(this)
            .setTitle("Очистить историю?")
            .setMessage("Все сообщения этого чата будут удалены с устройства.")
            .setPositiveButton("Очистить") { _, _ ->
                messages = JSONArray()
                latestAnswer = ""
                saveHistory()
                renderConversation()
                PollinationsWidgetProvider.updateAll(this, "")
                statusView.text = "История очищена"
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    override fun onDestroy() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }

    companion object {
        const val PREFERENCES_NAME = "pollinations_chat"
        const val KEY_API_KEY = "pollinations_api_key"
        const val KEY_HISTORY = "chat_history"
        const val KEY_LATEST_ANSWER = "latest_answer"
        const val KEY_ROLE = "chat_role"
        const val EXTRA_START_VOICE = "start_voice"

        val ROLE_NAMES = arrayOf("Помощник", "Программист", "Учитель", "Собеседник", "Креативщик")

        private const val REQUEST_SPEECH = 7401
        private const val API_URL = "https://gen.pollinations.ai/v1/chat/completions"
        private const val MODEL_ID = "openai/gpt-5.4-nano"
    }
}

class WidgetChatActivity : MainActivity()
