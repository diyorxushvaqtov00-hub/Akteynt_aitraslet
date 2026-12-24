package uz.moblive.plus
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
class LiveTranslateService : Service(),RecognitionListener,TextToSpeech.OnInitListener {
 companion object { const val ACTION_START="uz.moblive.plus.START"; const val ACTION_STOP="uz.moblive.plus.STOP"; private const val CHANNEL="moblive_live"; private const val NOTIFICATION_ID=4102 }
 private var recognizer:SpeechRecognizer?=null
 private var overlay:LinearLayout?=null
 private var originalView:TextView?=null
 private var translatedView:TextView?=null
 private var windowManager:WindowManager?=null
 private var tts:TextToSpeech?=null
 private var ttsReady=false
 private var speakEnabled=false
 @Volatile private var listening=false
 @Volatile private var lastSource=""
 @Volatile private var lastTranslation=""
 private val executor=Executors.newSingleThreadExecutor()
 private val handler=Handler(Looper.getMainLooper())
 private var sourceLanguage="en-US"
 private var restartPending=false
 override fun onCreate() {
  super.onCreate(); val prefs=getSharedPreferences("moblive",MODE_PRIVATE)
  sourceLanguage=prefs.getString("source","en-US") ?: "en-US"; speakEnabled=prefs.getBoolean("speak",false)
  tts=TextToSpeech(this,this); createNotificationChannel()
 }
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
  if(intent?.action==ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
  startForeground(NOTIFICATION_ID,buildNotification()); if(!listening) startRecognition(); return START_STICKY
 }
 private fun startRecognition() {
  if(!SpeechRecognizer.isRecognitionAvailable(this)) { showStatus("Bu qurilmada nutqni aniqlash xizmati topilmadi."); stopSelf(); return }
  try { recognizer?.destroy(); recognizer=SpeechRecognizer.createSpeechRecognizer(this).also{it.setRecognitionListener(this)}; listening=true; recognizer?.startListening(recognitionIntent()) }
  catch(e:Exception) { showStatus("Tinglash xatosi: "+(e.localizedMessage ?: "qayta urinib ko‘ring")); scheduleRestart(1500,true) }
 }
 private fun recognitionIntent()=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
  putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
  putExtra(RecognizerIntent.EXTRA_LANGUAGE,sourceLanguage); putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,sourceLanguage)
  putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true); putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1); putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE,packageName)
 }
 override fun onReadyForSpeech(params:android.os.Bundle?){handler.post{showStatus("Tinglanyapti…")}}
 override fun onBeginningOfSpeech(){}
 override fun onRmsChanged(rmsdB:Float){}
 override fun onBufferReceived(buffer:ByteArray?){}
 override fun onEndOfSpeech(){}
 override fun onError(error:Int) {
  if(!listening)return
  val message=when(error) {
   SpeechRecognizer.ERROR_NETWORK -> "Nutqni tanish tarmoq xatosi."
   SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Internet sekin. Qayta ulanmoqda…"
   SpeechRecognizer.ERROR_NO_MATCH -> "Nutq aniqlanmadi. Qayta tinglanmoqda…"
   SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Ovoz kutilmoqda…"
   SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Nutq xizmati band. Qayta urinilmoqda…"
   SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon ruxsati yo‘q."
   else -> "Tinglash qayta boshlanmoqda…"
  }
  handler.post{showStatus(message)}
  scheduleRestart(if(error==SpeechRecognizer.ERROR_RECOGNIZER_BUSY)1600 else 900,error==SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
 }
 override fun onResults(results:android.os.Bundle?) {
  val spoken=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
  if(!spoken.isNullOrBlank() && spoken!=lastSource) { lastSource=spoken; handler.post{updateOriginal(spoken)}; translate(spoken) }
  scheduleRestart(650)
 }
 override fun onPartialResults(partialResults:android.os.Bundle?) {
  val spoken=partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
  if(!spoken.isNullOrBlank()) handler.post{updateOriginal(spoken)}
 }
 override fun onEvent(eventType:Int,params:android.os.Bundle?){}
 private fun scheduleRestart(delay:Long,recreate:Boolean=false) {
  if(!listening || restartPending)return
  restartPending=true
  handler.postDelayed({
   restartPending=false
   if(!listening)return@postDelayed
   try {
    if(recreate || recognizer==null) { recognizer?.destroy(); recognizer=SpeechRecognizer.createSpeechRecognizer(this).also{it.setRecognitionListener(this)} }
    recognizer?.startListening(recognitionIntent())
   } catch(_:Exception) { scheduleRestart(1800,true) }
  },delay)
 }
 private fun translate(text:String) {
  executor.execute {
   var connection:HttpURLConnection?=null
   try {
    val q=URLEncoder.encode(text,"UTF-8"); val pair=sourceLanguage.substringBefore('-')+"|uz"
    val url=URL("https://api.mymemory.translated.net/get?q=$q&langpair=$pair")
    connection=(url.openConnection() as HttpURLConnection).apply { connectTimeout=10000; readTimeout=10000; requestMethod="GET"; setRequestProperty("User-Agent","MobLivePlus/0.3") }
    val code=connection.responseCode; val stream=if(code in 200..299)connection.inputStream else connection.errorStream
    val body=stream?.bufferedReader()?.use{it.readText()}.orEmpty()
    val translated=JSONObject(body).optJSONObject("responseData")?.optString("translatedText").orEmpty()
    if(translated.isNotBlank() && translated!=lastTranslation) {
     lastTranslation=translated
     handler.post { updateTranslation(translated); if(speakEnabled && ttsReady) tts?.speak(translated,TextToSpeech.QUEUE_ADD,null,"moblive_"+System.currentTimeMillis()) }
    } else if(translated.isBlank()) handler.post{showStatus("Tarjima kelmadi. Internetni tekshiring.")}
   } catch(_:Exception) { handler.post{showStatus("Tarjima serveriga ulanib bo‘lmadi. Qayta uriniladi.")} }
   finally { connection?.disconnect() }
  }
 }
 private fun showStatus(text:String){ensureOverlay();originalView?.text=text}
 private fun updateOriginal(text:String){ensureOverlay();originalView?.text="ASL: "+text}
 private fun updateTranslation(text:String){ensureOverlay();translatedView?.text="O‘ZBEKCHA: "+text}
 private fun ensureOverlay() {
  if(overlay!=null)return
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(22,14,22,14);setBackgroundColor(0xE8171827.toInt())}
  val original=TextView(this).apply{setTextColor(0xFFCAC6D8.toInt());textSize=13f;text="Tinglash boshlanmoqda…"}
  val translated=TextView(this).apply{setTextColor(0xFFFFFFFF.toInt());textSize=17f;setPadding(0,7,0,0);text="O‘ZBEKCHA: "}
  root.addView(original);root.addView(translated)
  val type=if(Build.VERSION.SDK_INT>=26)WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
  val params=WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.WRAP_CONTENT,type,
   WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL;y=72}
  windowManager=getSystemService(WINDOW_SERVICE) as WindowManager
  try{windowManager?.addView(root,params);overlay=root;originalView=original;translatedView=translated}catch(_:Exception){overlay=null}
 }
 override fun onInit(status:Int) {
  if(status==TextToSpeech.SUCCESS) { ttsReady=true; val result=tts?.setLanguage(Locale("uz","UZ")); if(result==TextToSpeech.LANG_MISSING_DATA || result==TextToSpeech.LANG_NOT_SUPPORTED)speakEnabled=false }
 }
 private fun createNotificationChannel(){if(Build.VERSION.SDK_INT>=26){val channel=NotificationChannel(CHANNEL,"MOBLIVE+ live translation",NotificationManager.IMPORTANCE_LOW);(getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)}}
 private fun buildNotification():Notification=NotificationCompat.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("MOBLIVE+ ishlayapti").setContentText("Ovoz tinglanmoqda. Subtitrlar pastda.").setOngoing(true).build()
 override fun onDestroy() {
  listening=false;handler.removeCallbacksAndMessages(null)
  try{recognizer?.cancel();recognizer?.destroy()}catch(_:Exception){}
  recognizer=null;overlay?.let{try{windowManager?.removeView(it)}catch(_:Exception){}}
  overlay=null;originalView=null;translatedView=null;tts?.stop();tts?.shutdown();executor.shutdownNow();super.onDestroy()
 }
 override fun onBind(intent:Intent?):IBinder?=null
}