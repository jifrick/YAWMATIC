package online.yawmatic.soundbox

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Fire = Color(0xFFFF5A1F)
private val Ink = Color(0xFF0F0F10)
private val Mist = Color(0xFFBFC2C7)
private val White = Color(0xFFF2F2F2)
private val Panel = Color(0xFF1D1D20)
private val palette = darkColorScheme(primary = Fire, onPrimary = Ink, background = Ink,
    surface = Ink, onSurface = White, onBackground = White, onSurfaceVariant = Mist,
    primaryContainer = Color(0xFF542816), secondaryContainer = Fire, onSecondaryContainer = Ink,
    outline = Color(0xFF626267), outlineVariant = Color(0xFF353539))

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private var refresh by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            androidx.activity.SystemBarStyle.dark(android.graphics.Color.BLACK))
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent { MaterialTheme(colorScheme = palette) { Soundbox() } }
    }

    override fun onResume() { super.onResume(); refresh++ }

    private fun granted(): Boolean {
        val component = ComponentName(this, PaymentListener::class.java)
        return if (Build.VERSION.SDK_INT >= 27)
            getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(component)
        else Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.split(':')?.any { ComponentName.unflattenFromString(it) == component } == true
    }

    private fun open(action: String) {
        runCatching { startActivity(Intent(action)) }.onFailure {
            Toast.makeText(this, "Find notification access or text-to-speech in Android Settings.", Toast.LENGTH_LONG).show()
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    @Composable
    private fun Soundbox() {
        val scope = rememberCoroutineScope()
        var feedback by remember(refresh) { mutableStateOf("") }
        val voice = remember(refresh) { Voice(applicationContext) { feedback = it } }
        DisposableEffect(voice) { onDispose { voice.close() } }
        val access = remember(refresh) { granted() }
        val connected by ServiceState.connected
        var enabled by remember { mutableStateOf(prefs.getBoolean("enabled", true)) }
        var lang by remember { mutableStateOf(prefs.getString("language","en") ?: "en") }
        var volume by remember { mutableFloatStateOf(prefs.getFloat("volume",1f)) }
        var chosen by remember { mutableStateOf(prefs.getString("voice","") ?: "") }
        var limit by remember { mutableIntStateOf(100) }
        var history by remember { mutableStateOf(emptyList<Store.Row>()) }
        var confirm by remember { mutableStateOf(false) }
        var showHistory by remember { mutableStateOf(false) }
        var choose by remember { mutableStateOf(false) }
        val voices = remember(voice, voice.ready, lang) { voice.names(lang) }
        val available = voices.isNotEmpty()
        LaunchedEffect(refresh, limit, ServiceState.change.intValue) {
            history = withContext(Dispatchers.IO) {
                runCatching { Store(applicationContext).use { it.history(limit + 1) } }.getOrDefault(emptyList())
            }
        }
        val status = when {
            !access -> "Set up your soundbox"
            !connected -> "Waiting for Android"
            !enabled || volume == 0f -> "Announcements off"
            !voice.ready -> "Checking voice…"
            !available -> "Offline voice needed"
            else -> "Listening for payments"
        }
        Surface(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize().systemBarsPadding(),
                contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.logo_y_only),null,Modifier.size(23.dp))
                        Spacer(Modifier.width(8.dp))
                        Image(painterResource(R.drawable.logo_dark_theme),"Yawmatic",Modifier.width(125.dp).height(19.dp))
                        Spacer(Modifier.weight(1f))
                        Text("SOUNDBOX",color = Mist,fontWeight = FontWeight.Bold,letterSpacing = 1.5.sp,fontSize = 11.sp)
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(false to "Soundbox",true to "History").forEach { (active,label) ->
                            FilterChip(selected = showHistory == active,onClick = { showHistory = active },
                                label = { Text(label, fontWeight = FontWeight.SemiBold) })
                        }
                    }
                }
                if (showHistory) {
                    item {
                        Heading("Payment history")
                        Note("Incoming alerts from all supported accounts on this phone. Check your bank for actual credits.")
                        if (history.isNotEmpty()) TextButton(onClick = { confirm = true }) { Text("Clear history") }
                        else Note("No payment alerts yet.")
                    }
                    items(history.take(limit)) { entry -> Entry(entry) }
                    if (history.size > limit) item {
                        OutlinedButton(onClick = { limit += 100 }) { Text("Show older alerts") }
                    }
                } else {
                    item {
                        Box(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(24.dp)).padding(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("●   " + status, color = Fire, fontWeight = FontWeight.Bold)
                                if (!access) {
                                    Heading("Hear each payment")
                                    Note("Android grants access to all notifications, including private messages. Soundbox checks supported payment apps and bank SMS alerts. It saves only amounts, source, time and duplicate checks on this phone.")
                                    Button(onClick = { open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
                                        modifier = Modifier.fillMaxWidth()) { Text("Allow notification access") }
                                } else {
                                    if (history.isEmpty()) Heading("No alerts yet") else {
                                        Text("Latest alert",color = Mist)
                                        Entry(history.first())
                                    }
                                    TextButton(onClick = { open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }) {
                                        Text("Manage access")
                                    }
                                }
                            }
                        }
                    }
                    item { Note("An alert is not proof of payment. Confirm the credit in your bank account.") }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Heading("Announcements")
                                Note("History stays on when muted.")
                            }
                            Switch(checked = enabled, onCheckedChange = {
                                enabled = it
                                prefs.edit().putBoolean("enabled",it).apply()
                            })
                        }
                    }
                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(16.dp))
                        Heading("Voice")
                        Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("en" to "English", "ml" to "മലയാളം", "hi" to "हिन्दी").forEach { (code,label) ->
                                FilterChip(selected = code == lang, onClick = {
                                    lang = code
                                    chosen = ""
                                    feedback = ""
                                    ServiceState.warning.value = ""
                                    prefs.edit().putString("language",code).remove("voice").apply()
                                },label = { Text(label) })
                            }
                        }
                        if (available) {
                            OutlinedButton(onClick = { choose = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (chosen in voices) chosen else "Automatic · " + voices.first())
                            }
                        } else {
                            Note(if (voice.ready) "No installed offline voice for this language." else "Looking for offline voices…")
                        }
                        TextButton(onClick = { open(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA) }) {
                            Text("Install voice data")
                        }
                        Text("Volume  " + (volume * 100).toInt() + "%")
                        Slider(value = volume,onValueChange = {
                            volume = it
                            prefs.edit().putFloat("volume",it).apply()
                        })
                        Button(onClick = {
                            ServiceState.warning.value = ""
                            voice.speak(50000L,true)
                        },modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),enabled = available) {
                            Text("Test voice · ₹500",fontWeight = FontWeight.Bold)
                        }
                        if (feedback.isNotBlank()) Text(feedback,color = Fire)
                        if (ServiceState.warning.value.isNotBlank()) Text(ServiceState.warning.value,color = Fire)
                        Spacer(Modifier.height(10.dp))
                        Note("Uses media volume and the current audio output. Disconnect headphones or Bluetooth to hear the phone speaker.")
                    }
                    item { Note("Google Pay  ·  PhonePe  ·  Paytm  ·  Bank SMS including UCO") }
                }
            }
        }
        if (choose) AlertDialog(onDismissRequest = { choose = false },title = { Text("Offline voice") },
            text = { LazyColumn { items(listOf("") + voices) { name ->
                TextButton(onClick = {
                    chosen = name
                    prefs.edit().putString("voice",name).apply()
                    choose = false
                }) { Text(name.ifEmpty { "Automatic" }) }
            } } },confirmButton = { TextButton(onClick = { choose = false }) { Text("Close") } })
        if (confirm) AlertDialog(onDismissRequest = { confirm = false },title = { Text("Clear history?") },
            text = { Text("This removes alerts and duplicate checks on this phone.") },
            confirmButton = { TextButton(onClick = {
                confirm = false
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { Store(applicationContext).use { it.clear() } } }
                        .onSuccess { ServiceState.change.intValue++ }
                        .onFailure { Toast.makeText(applicationContext,"Could not clear history",Toast.LENGTH_SHORT).show() }
                }
            }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
    }
}

@Composable private fun Note(message: String) {
    Text(message,color = Mist,fontSize = 14.sp,lineHeight = 21.sp)
}
@Composable private fun Heading(title: String) {
    Text(title,fontSize = 22.sp,fontWeight = FontWeight.Bold,letterSpacing = (-0.5).sp)
}
@Composable private fun Entry(entry: Store.Row) {
    Column(Modifier.fillMaxWidth(),verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Heading(entry.amount)
        if (entry.uncertain) Text("Possible repeat · voice skipped", color = Fire)
        Note(entry.source + "  ·  " + entry.whenText)
        HorizontalDivider()
    }
}
