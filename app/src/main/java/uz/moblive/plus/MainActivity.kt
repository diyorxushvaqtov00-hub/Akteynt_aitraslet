package uz.moblive.plus

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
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

private val Background = Color(0xFF090A12)
private val Panel = Color(0xFF171827)
private val Accent = Color(0xFF9B6CFF)

class MainActivity : ComponentActivity() {
    private var permissionGranted by mutableStateOf(false)

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionGranted = granted
        }

    private val speechLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val text = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!text.isNullOrBlank()) recognizedText = text
        }

    private var recognizedText by mutableStateOf("Ovoz aniqlanganda matn shu yerda ko‘rinadi.")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        permissionGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    background = Background,
                    surface = Panel
                )
            ) {
                MobLiveHome(
                    recognizedText = recognizedText,
                    onListen = {
                        if (!permissionGranted) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            startSpeechRecognition()
                        }
                    }
                )
            }
        }
    }

    private fun startSpeechRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Tinglash uchun gapiring")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            recognizedText = "Bu qurilmada nutqni aniqlash xizmati mavjud emas."
        }
    }
}

@Composable
private fun MobLiveHome(
    recognizedText: String,
    onListen: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = Background) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Translate, null, tint = Accent, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("MOBLIVE+", fontSize = 25.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text("LIVE TRANSLATION AI", fontSize = 10.sp, color = Color.LightGray, letterSpacing = 2.sp)
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Panel, RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Jonli tarjima", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Manba: Inglizcha     →     Maqsad: O‘zbekcha", color = Color.LightGray, fontSize = 12.sp)
                Button(
                    onClick = onListen,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) {
                    Icon(Icons.Default.Mic, null)
                    Spacer(Modifier.width(8.dp))
                    Text("OVOZNI SINAB KO‘RISH", fontWeight = FontWeight.Bold)
                }
                Text("Hozircha sinov rejimi: Android nutqni aniqlash oynasi ochiladi.", color = Color.Gray, fontSize = 11.sp)
            }

            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Panel, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("ANIQLANGAN MATN", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(recognizedText, color = Color.White, fontSize = 16.sp)
                HorizontalDivider(color = Color.DarkGray)
                Text("TARJIMA", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Keyingi bosqichda tarjima dvigateli ulanadi.", color = Color.LightGray, fontSize = 14.sp)
            }

            Text("Modullar", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            ModuleRow("Mikrofon orqali tinglash", "Dastlabki sinov")
            ModuleRow("Ekran ustida subtitr", "Keyingi bosqich")
            ModuleRow("Video ovozini ushlash", "Keyingi bosqich")
            ModuleRow("Offline tarjima", "Keyingi bosqich")
            ModuleRow("Ovozli tarjima", "Keyingi bosqich")

            Text(
                "MOBLIVE+  •  0.1.0 DEV",
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
                color = Color.Gray,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun ModuleRow(title: String, status: String) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Panel, RoundedCornerShape(14.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White, fontSize = 13.sp)
        Text(status, color = Accent, fontSize = 10.sp)
    }
}
