package uz.moblive.plus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class LiveTranslateService : Service(), RecognitionListener, TextToSpeech.OnInitListener {
    companion object {
        const val ACTION_START = "uz.moblive.plus.START"
        const val ACTION_STOP = "uz.moblive.plus.STOP"
        private const val CHANNEL = "moblive_live"
        private const val NOTIFICATION_ID = 4102
    }

    private var recognizer: SpeechRecognizer? = null
    private var overlay: TextView? = null
    private var windowManager: WindowManager? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var listening = false
    private var lastSpoken = ""
    private val executor = Executors.newSingleThreadExecutor()
    private var sourceLanguage = "en-US"

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
        sourceLanguage = getSharedPreferences("moblive", MODE_PRIVATE).getString("source", "en-US") ?: "en-US"
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        if (!listening) startRecognition()
        return START_STICKY
    }

    private fun startRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showText("Bu qurilmada nutqni aniqlash xizmati topilmadi.")
            stopSelf()
            return
        }
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(this) }
            listening = true
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, sourceLanguage)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            }
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            showText("Tinglashni boshlashda xatolik: ${e.localizedMessage ?: "noma’lum"}")
            stopSelf()
        }
    }

    override fun onReadyForSpeech(params: android.os.Bundle?) { showText("Tinglanyapti…") }
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onError(error: Int) {
        if (listening) recognizer?.postDelayedRestart()
    }
    override fun onResults(results: android.os.Bundle?) {
        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!spoken.isNullOrBlank()) translate(spoken)
        if (listening) recognizer?.postDelayedRestart()
    }
    override fun onPartialResults(partialResults: android.os.Bundle?) {
        val spoken = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!spoken.isNullOrBlank()) showText("Eshitildi: $spoken")
    }
    override fun onEvent(eventType: Int, params: android.os.Bundle?) {}

    private fun SpeechRecognizer.postDelayedRestart() {
        android.os.Handler(mainLooper).postDelayed({
            if (listening) {
                try { startListening(recognitionIntent()) } catch (_: Exception) { }
            }
        }, 450)
    }

    private fun recognitionIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, sourceLanguage)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }

    private fun translate(text: String) {
        executor.execute {
            try {
                val q = URLEncoder.encode(text, "UTF-8")
                val pair = sourceLanguage.substringBefore('-') + "|uz"
                val url = URL("https://api.mymemory.translated.net/get?q=$q&langpair=$pair")
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 12000
                    requestMethod = "GET"
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val translated = JSONObject(body).optJSONObject("responseData")?.optString("translatedText").orEmpty()
                if (translated.isNotBlank() && translated != lastSpoken) {
                    lastSpoken = translated
                    android.os.Handler(mainLooper).post {
                        showText(translated)
                        if (ttsReady) tts?.speak(translated, TextToSpeech.QUEUE_FLUSH, null, "moblive_translation")
                    }
                } else {
                    android.os.Handler(mainLooper).post { showText("Tarjima topilmadi. Qayta urinib ko‘ring.") }
                }
            } catch (e: Exception) {
                android.os.Handler(mainLooper).post { showText("Tarjima uchun internet yoki server javobi mavjud emas.") }
            }
        }
    }

    private fun showText(text: String) {
        val view = overlay ?: createOverlay()
        view.text = text
    }

    private fun createOverlay(): TextView {
        val tv = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 17f
            setPadding(24, 16, 24, 16)
            setBackgroundColor(0xDD171827.toInt())
            text = "MOBLIVE+ ishga tushdi"
        }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 90
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            windowManager?.addView(tv, params)
            overlay = tv
        } catch (_: Exception) { }
        return tv
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.language = Locale("uz", "UZ")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "MOBLIVE+ live translation", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("MOBLIVE+ ishlayapti")
            .setContentText("Ovoz tinglanmoqda va tarjima qilinmoqda")
            .setOngoing(true)
            .build()

    override fun onDestroy() {
        listening = false
        try { recognizer?.stopListening(); recognizer?.destroy() } catch (_: Exception) { }
        recognizer = null
        overlay?.let { try { windowManager?.removeView(it) } catch (_: Exception) { } }
        overlay = null
        tts?.stop()
        tts?.shutdown()
        executor.shutdownNow()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}