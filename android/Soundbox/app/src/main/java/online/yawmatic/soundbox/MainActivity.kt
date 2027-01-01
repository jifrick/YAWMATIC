package online.yawmatic.soundbox
import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
class MainActivity:ComponentActivity(){
 private lateinit var voice:Voice;private lateinit var store:Store
 private var refresh by mutableIntStateOf(0)
 override fun onResume(){super.onResume();refresh++}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);voice=Voice(this);store=Store(this);val prefs=getSharedPreferences("settings",0)
 setContent{MaterialTheme{var enabled by remember{mutableStateOf(prefs.getBoolean("enabled",true))};var lang by remember{mutableStateOf(prefs.getString("language","en")?:"en")};var volume by remember{mutableFloatStateOf(prefs.getFloat("volume",1f))};var selected by remember{mutableStateOf(prefs.getString("voice","")?:"")};var voices by remember{mutableStateOf(emptyList<String>())};var history by remember{mutableStateOf(emptyList<String>())};var confirm by remember{mutableStateOf(false)}
 LaunchedEffect(refresh){history=store.history()};val access=remember(refresh){Settings.Secure.getString(contentResolver,"enabled_notification_listeners")?.split(":")?.any{it.substringBefore('/')==packageName}==true}
 Surface(Modifier.fillMaxSize()){Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
 Text("YAWMATIC",style=MaterialTheme.typography.labelLarge);Text("Soundbox",style=MaterialTheme.typography.headlineLarge);Text("Private, on-device payment alerts")
 Card{Column(Modifier.padding(16.dp)){Text(if(access)"Notification access enabled" else "Notification access required");Text("Android grants access to notifications. Only supported payment messages are processed. Alerts are not proof of payment.");Button(onClick={startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Notification settings")}}}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Announcements");Switch(checked=enabled,onCheckedChange={enabled=it;prefs.edit().putBoolean("enabled",it).apply()})}
 Text("Language");Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("en" to "English","ml" to "Malayalam","hi" to "Hindi").forEach{(code,label)->FilterChip(selected=lang==code,onClick={lang=code;selected="";voices=emptyList();prefs.edit().putString("language",code).remove("voice").apply()},label={Text(label)})}}
 Text("Voice (offline only)");OutlinedButton(onClick={voices=voice.names(lang)}){Text("Find installed voices")};if(voices.isEmpty())Text("Install offline voice data in Android text-to-speech settings if unavailable.");voices.forEach{n->FilterChip(selected=selected==n,onClick={selected=n;prefs.edit().putString("voice",n).apply()},label={Text(n)})}
 Text("Announcement volume: ${(volume*100).toInt()}%");Slider(value=volume,onValueChange={volume=it;prefs.edit().putFloat("volume",it).apply()});Button(onClick={voice.speak(50000)}){Text("Test ₹500 announcement")}
 HorizontalDivider();Text("Detected payment history",style=MaterialTheme.typography.titleLarge);Row{TextButton(onClick={history=store.history()}){Text("Refresh")};TextButton(onClick={confirm=true}){Text("Clear history")}};if(history.isEmpty())Text("No detected payments yet.");history.forEach{Text(it);HorizontalDivider()}
 } };if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Clear local history?")},text={Text("This also clears duplicate detection records.")},confirmButton={TextButton(onClick={store.clear();history=emptyList();confirm=false}){Text("Clear")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
 }}}
 override fun onDestroy(){voice.close();store.close();super.onDestroy()}
}
