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

class MainActivity : Activity() {

    private lateinit var conversationView: TextView
    private lateinit var conversationScroll: ScrollView
    private lateinit var messageInput: EditText
    private lateinit var statusView: TextView
    private lateinit var sendButton: Button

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
        setContentView(R.layout.activity_main)

        conversationView = findViewById(R.id.text_conversation)
        conversationScroll = findViewById(R.id.scroll_conversation)
        messageInput = findViewById(R.id.edit_message)
        statusView = findViewById(R.id.text_status)
        sendButton = findViewById(R.id.button_send)

        findViewById<Button>(R.id.button_send).setOnClickListener { sendMessage() }
        findViewById<Button>(R.id.button_mic).setOnClickListener { startSpeechInput() }
        findViewById<Button>(R.id.button_key).setOnClickListener { showApiKeyDialog() }
        findViewById<Button>(R.id.button_speak).setOnClickListener { speakLatestAnswer() }
        findViewById<Button>(R.id.button_clear).setOnClickListener { confirmClearHistory() }

        messageInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else {
                false
            }
        }

        loadHistory()
        renderConversation()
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
            if (role == "user") {
                transcript.append("Ты: ").append(content)
            } else if (role == "assistant") {
                transcript.append("Pollinations: ").append(content)
            } else {
                continue
            }
            transcript.append("\n\n")
        }

        conversationView.text = if (transcript.isEmpty()) {
            "Привет! Напиши сообщение или нажми «Микрофон», чтобы начать голосовой разговор."
        } else {
            transcript.toString().trim()
        }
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
        statusView.text = "Pollinations отвечает..."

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
                    if (apiKey.isNotEmpty()) {
                        setRequestProperty("Authorization", "Bearer " + apiKey)
                    }
                }

                connection.outputStream.use { output ->
                    output.write(requestBody.toString().toByteArray(Charsets.UTF_8))
                }

                val statusCode = connection.responseCode
                val responseText = if (statusCode in 200..299) {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } else {
                    connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                }

                if (statusCode !in 200..299) {
                    val serverMessage = try {
                        JSONObject(responseText).optJSONObject("error")
                            ?.optString("message").orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    val message = if (statusCode == 401 || statusCode == 403) {
                        "Проверь API-ключ Pollinations: нажми «Ключ» и сохрани свой ключ."
                    } else if (serverMessage.isNotBlank()) {
                        "Ошибка API: " + serverMessage
                    } else {
                        "Сервер вернул HTTP " + statusCode
                    }
                    throw IllegalStateException(message)
                }

                val responseJson = JSONObject(responseText)
                val content = responseJson
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .opt("content")
                val answer = if (content is String) content else content?.toString().orEmpty()
                if (answer.isBlank()) {
                    throw IllegalStateException("Модель вернула пустой ответ. Попробуй ещё раз.")
                }

                runOnUiThread {
                    messages.put(JSONObject().put("role", "assistant").put("content", answer))
                    trimHistory()
                    latestAnswer = answer
                    saveHistory()
                    renderConversation()
                    statusView.text = "Готов к разговору"
                    sendButton.isEnabled = true
                    isSending = false
                    PollinationsWidgetProvider.updateAll(this, answer)
                    speakLatestAnswer()
                }
            } catch (error: Exception) {
                val errorMessage = error.message ?: "Не удалось подключиться к Pollinations."
                runOnUiThread {
                    statusView.text = errorMessage
                    sendButton.isEnabled = true
                    isSending = false
                    Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun buildRequestBody(): JSONObject {
        val requestMessages = JSONArray()
        requestMessages.put(
            JSONObject()
                .put("role", "system")
                .put(
                    "content",
                    "Ты дружелюбный голосовой помощник. Отвечай понятно и естественно на языке пользователя. " +
                        "Не утверждай, что слышишь пользователя, если он отправил только текст."
                )
        )

        val firstIndex = (messages.length() - 20).coerceAtLeast(0)
        for (index in firstIndex until messages.length()) {
            requestMessages.put(messages.getJSONObject(index))
        }

        return JSONObject()
            .put("model", MODEL_ID)
            .put("messages", requestMessages)
    }

    private fun trimHistory() {
        if (messages.length() <= 30) return
        val shortened = JSONArray()
        val firstIndex = messages.length() - 24
        for (index in firstIndex until messages.length()) {
            shortened.put(messages.getJSONObject(index))
        }
        messages = shortened
    }

    private fun showApiKeyDialog() {
        val keyInput = EditText(this).apply {
            hint = "Вставь API-ключ Pollinations"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(preferences.getString(KEY_API_KEY, "").orEmpty())
            setSingleLine(true)
        }

        AlertDialog.Builder(this)
            .setTitle("API-ключ Pollinations")
            .setMessage("Ключ хранится только в закрытых настройках этого приложения на телефоне. Не отправляй его другим людям.")
            .setView(keyInput)
            .setPositiveButton("Сохранить") { _, _ ->
                preferences.edit().putString(KEY_API_KEY, keyInput.text.toString().trim()).apply()
                Toast.makeText(this, "Ключ сохранён на устройстве", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Удалить ключ") { _, _ ->
                preferences.edit().remove(KEY_API_KEY).apply()
                Toast.makeText(this, "Ключ удалён", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun startSpeechInput() {
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Говори, я слушаю")
        }

        try {
            startActivityForResult(speechIntent, REQUEST_SPEECH)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "На устройстве нет приложения для распознавания речи.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @Deprecated("Uses the Android speech-recognition activity result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_SPEECH && resultCode == RESULT_OK) {
            val recognized = data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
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
            textToSpeech?.speak(
                latestAnswer,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "pollinations-answer"
            )
        } else {
            Toast.makeText(
                this,
                "Синтез речи ещё не готов. Проверь голосовые данные русского языка в настройках Android.",
                Toast.LENGTH_LONG
            ).show()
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
        const val EXTRA_START_VOICE = "start_voice"

        private const val REQUEST_SPEECH = 7401
        private const val API_URL = "https://gen.pollinations.ai/v1/chat/completions"
        private const val MODEL_ID = "openai/gpt-5.4-nano"
    }
}
