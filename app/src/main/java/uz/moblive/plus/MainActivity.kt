package uz.moblive.plus
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
private val Bg = Color(0xFF090A12)
private val Panel = Color(0xFF171827)
private val Purple = Color(0xFF9B6CFF)
class MainActivity : ComponentActivity() {
 private var micGranted by mutableStateOf(false)
 private var overlayGranted by mutableStateOf(false)
 private var running by mutableStateOf(false)
 private var sourceCode by mutableStateOf("en-US")
 private var speakEnabled by mutableStateOf(false)
 private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { micGranted=it; if(it) askOverlayAndStart() }
 private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState); refreshPermissions()
  val prefs=getSharedPreferences("moblive", MODE_PRIVATE)
  sourceCode=prefs.getString("source","en-US") ?: "en-US"
  speakEnabled=prefs.getBoolean("speak",false)
  setContent { MaterialTheme(colorScheme=darkColorScheme(primary=Purple,background=Bg,surface=Panel)) {
   Home(running,micGranted,overlayGranted,sourceCode,speakEnabled,
    { sourceCode=it; prefs.edit().putString("source",it).apply() },
    { speakEnabled=it; prefs.edit().putBoolean("speak",it).apply() },
    { begin() },
    { stopService(Intent(this,LiveTranslateService::class.java).setAction(LiveTranslateService.ACTION_STOP)); running=false },
    { openOverlaySettings() })
  } }
 }
 private fun refreshPermissions() {
  micGranted=ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
  overlayGranted=Build.VERSION.SDK_INT<23 || Settings.canDrawOverlays(this)
 }
 private fun begin() { if(!micGranted) micPermission.launch(Manifest.permission.RECORD_AUDIO) else askOverlayAndStart() }
 private fun askOverlayAndStart() {
  refreshPermissions(); if(!overlayGranted) { openOverlaySettings(); return }
  if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
  ContextCompat.startForegroundService(this,Intent(this,LiveTranslateService::class.java).setAction(LiveTranslateService.ACTION_START)); running=true
 }
 private fun openOverlaySettings() { if(Build.VERSION.SDK_INT>=23 && !Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName"))) }
 override fun onResume() { super.onResume(); refreshPermissions() }
}
@Composable private fun Home(running:Boolean,micGranted:Boolean,overlayGranted:Boolean,sourceCode:String,speakEnabled:Boolean,onSourceChange:(String)->Unit,onSpeakChange:(Boolean)->Unit,onStart:()->Unit,onStop:()->Unit,onOverlay:()->Unit) {
 val languages=listOf("English" to "en-US","Русский" to "ru-RU","Türkçe" to "tr-TR","中文 (Xitoy)" to "zh-CN","日本語 (Yapon)" to "ja-JP","한국어 (Koreys)" to "ko-KR","Español (Ispan)" to "es-ES","Français (Fransuz)" to "fr-FR","Deutsch (Nemis)" to "de-DE","العربية (Arab)" to "ar-SA","हिन्दी (Hind)" to "hi-IN")
 var expanded by remember { mutableStateOf(false) }
 Surface(Modifier.fillMaxSize(),color=Bg) {
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
   Row(verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Default.Translate,null,tint=Purple,modifier=Modifier.size(34.dp)); Spacer(Modifier.width(10.dp)); Column { Text("MOBLIVE+",color=Color.White,fontSize=26.sp,fontWeight=FontWeight.Black); Text("REAL-TIME SPEECH TRANSLATOR",color=Color.LightGray,fontSize=9.sp,letterSpacing=1.5.sp) } }
   Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(22.dp)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
    Text("Jonli tarjima",color=Color.White,fontSize=21.sp,fontWeight=FontWeight.Bold)
    Text("Qaysi tildagi nutqni tarjima qilamiz?",color=Color.LightGray,fontSize=12.sp)
    Box { OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()) { Text(languages.firstOrNull{it.second==sourceCode}?.first ?: "English") }
     DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) { languages.forEach { (name,code)-> DropdownMenuItem(text={Text(name)},onClick={onSourceChange(code);expanded=false}) } }
    }
    Text("Natija: O‘zbekcha",color=Color.LightGray,fontSize=13.sp)
    HorizontalDivider(color=Color(0xFF34364A))
    Row(verticalAlignment=Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Tarjimani ovoz chiqarib o‘qish",color=Color.White,fontSize=14.sp); Text("Video pauza bo‘lishining oldini olish uchun o‘chiq turadi",color=Color.Gray,fontSize=10.sp) }; Switch(checked=speakEnabled,onCheckedChange=onSpeakChange) }
    if(!running) Button(onClick=onStart,modifier=Modifier.fillMaxWidth().height(54.dp)) { Icon(Icons.Default.Mic,null); Spacer(Modifier.width(8.dp)); Text("JONLI TARJIMANI BOSHLASH") }
    else Button(onClick=onStop,modifier=Modifier.fillMaxWidth().height(54.dp),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFB74358))) { Text("TO‘XTATISH") }
    Text(if(running) "Tinglash faol. Subtitrlar ekran pastida ko‘rinadi." else "Boshlash uchun mikrofon va ekran ustida ko‘rsatish ruxsatlari kerak.",color=Color.Gray,fontSize=11.sp)
   }
   Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(18.dp)).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Text("RUXSATLAR",color=Purple,fontWeight=FontWeight.Bold,fontSize=11.sp); StatusRow("Mikrofon",micGranted); StatusRow("Suzuvchi subtitr",overlayGranted)
    if(!overlayGranted) OutlinedButton(onClick=onOverlay,modifier=Modifier.fillMaxWidth()) { Text("Ekran ustida ko‘rsatishga ruxsat berish") }
   }
   Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(18.dp)).padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
    Text("TILLAR",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp)
    Text("Ingliz, rus, turk, xitoy, yapon, koreys, ispan, fransuz, nemis, arab va hind.",color=Color.LightGray,fontSize=12.sp)
    Text("Nutqni tanish tillari telefondagi Google yoki boshqa Speech Recognition xizmatiga bog‘liq.",color=Color.Gray,fontSize=11.sp)
   }
   Text("MOBLIVE+ • DEV 0.3.0",color=Color.Gray,modifier=Modifier.align(Alignment.CenterHorizontally),fontSize=10.sp)
  }
 }
}
@Composable private fun StatusRow(label:String,ok:Boolean) { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text(label,color=Color.White,fontSize=13.sp); Text(if(ok)"Ruxsat berilgan" else "Ruxsat kerak",color=if(ok) Color(0xFF63D69A) else Color(0xFFFFB45C),fontSize=12.sp) } }
