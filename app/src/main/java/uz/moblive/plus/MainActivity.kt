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
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        micGranted = it
        if (it) askOverlayAndStart()
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshPermissions()
        sourceCode = getSharedPreferences("moblive", MODE_PRIVATE).getString("source", "en-US") ?: "en-US"
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Purple, background = Bg, surface = Panel)) {
                Home(
                    running = running,
                    micGranted = micGranted,
                    overlayGranted = overlayGranted,
                    sourceCode = sourceCode,
                    onSourceChange = {
                        sourceCode = it
                        getSharedPreferences("moblive", MODE_PRIVATE).edit().putString("source", it).apply()
                    },
                    onStart = { begin() },
                    onStop = { stopService(Intent(this, LiveTranslateService::class.java)); running = false },
                    onOverlay = { openOverlaySettings() }
                )
            }
        }
    }

    private fun refreshPermissions() {
        micGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        overlayGranted = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)
    }

    private fun begin() {
        if (!micGranted) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        askOverlayAndStart()
    }

    private fun askOverlayAndStart() {
        refreshPermissions()
        if (!overlayGranted) {
            openOverlaySettings()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val intent = Intent(this, LiveTranslateService::class.java).setAction(LiveTranslateService.ACTION_START)
        ContextCompat.startForegroundService(this, intent)
        running = true
    }

    private fun openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }
}

@Composable
private fun Home(
    running: Boolean,
    micGranted: Boolean,
    overlayGranted: Boolean,
    sourceCode: String,
    onSourceChange: (String) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOverlay: () -> Unit
) {
    val languages = listOf("English" to "en-US", "Русский" to "ru-RU", "Türkçe" to "tr-TR", "中文" to "zh-CN", "日本語" to "ja-JP", "한국어" to "ko-KR")
    var expanded by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize(), color = Bg) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Translate, null, tint = Purple, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("MOBLIVE+", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
                    Text("REAL-TIME SPEECH TRANSLATOR", color = Color.LightGray, fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
            }
            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Jonli tarjima", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Kirish tili", color = Color.LightGray, fontSize = 12.sp)
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(languages.firstOrNull { it.second == sourceCode }?.first ?: "English")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        languages.forEach { (name, code) ->
                            DropdownMenuItem(text = { Text(name) }, onClick = { onSourceChange(code); expanded = false })
                        }
                    }
                }
                Text("Tarjima: O‘zbekcha", color = Color.LightGray, fontSize = 13.sp)
                if (!running) {
                    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                        Icon(Icons.Default.Mic, null); Spacer(Modifier.width(8.dp)); Text("JONLI TARJIMANI BOSHLASH")
                    }
                } else {
                    Button(onClick = onStop, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB74358))) {
                        Text("TO‘XTATISH")
                    }
                }
                Text(if (running) "Tinglash faol. Boshqa ilovaga o‘tsangiz ham xizmat ishlaydi." else "Boshlash uchun mikrofon va ekran ustida ko‘rsatish ruxsatlari kerak.", color = Color.Gray, fontSize = 11.sp)
            }
            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RUXSATLAR", color = Purple, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                StatusRow("Mikrofon", micGranted)
                StatusRow("Suzuvchi subtitr", overlayGranted)
                if (!overlayGranted) OutlinedButton(onClick = onOverlay, modifier = Modifier.fillMaxWidth()) { Text("Ekran ustida ko‘rsatishga ruxsat berish") }
            }
            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Funksiyalar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Feature("Uzluksiz mikrofon tinglashi", "Faol")
                Feature("Onlayn tarjima", "Faol — tarmoq kerak")
                Feature("Suzuvchi subtitr", "Faol — ruxsat kerak")
                Feature("Tarjimani ovoz chiqarib o‘qish", "Faol")
                Feature("Boshqa ilova audiosini to‘g‘ridan-to‘g‘ri olish", "Android cheklovlari bor")
                Feature("To‘liq offline tarjima", "Hali qo‘shilmagan")
            }
            Text("MOBLIVE+  •  DEV 0.2.0", color = Color.Gray, modifier = Modifier.align(Alignment.CenterHorizontally), fontSize = 10.sp)
        }
    }
}

@Composable private fun StatusRow(label: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, fontSize = 13.sp)
        Text(if (ok) "Ruxsat berilgan" else "Ruxsat kerak", color = if (ok) Color(0xFF63D69A) else Color(0xFFFFB45C), fontSize = 12.sp)
    }
}
@Composable private fun Feature(name: String, state: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(state, color = Purple, fontSize = 10.sp)
    }
}